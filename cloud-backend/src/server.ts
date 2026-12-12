import express, { NextFunction, Request, Response } from "express";
import cors from "cors";
import multer from "multer";
import AdmZip from "adm-zip";
import path from "path";
import crypto from "crypto";
import admin from "firebase-admin";
import { Storage } from "@google-cloud/storage";
import { CloudBuildClient } from "@google-cloud/cloudbuild";

const PORT = Number(process.env.PORT || 8080);
const GCP_PROJECT_ID = process.env.GCP_PROJECT_ID || "";
const GCS_BUCKET = process.env.GCS_BUCKET || "";
const PUBLIC_HOST_BASE_URL = (process.env.PUBLIC_HOST_BASE_URL || "").replace(/\/+$/, "");
const MAX_UPLOAD_BYTES = Number(process.env.MAX_UPLOAD_BYTES || 50 * 1024 * 1024);
const WEB_ALLOWED_ORIGINS = new Set(
  (process.env.WEB_ALLOWED_ORIGINS || "https://kennedyzs383-ship-it.github.io")
    .split(",")
    .map((origin) => origin.trim())
    .filter(Boolean)
);

if (!admin.apps.length) {
  admin.initializeApp();
}

const storage = new Storage();
const cloudBuild = new CloudBuildClient();

interface AuthedRequest extends Request {
  uid?: string;
}

interface DeploymentJob {
  deploymentId: string;
  uid: string;
  websiteId: string;
  versionNumber: number;
  status: "PREPARING" | "BUILDING" | "PUBLISHING" | "PUBLISHED" | "ERROR";
  publicUrl?: string;
  logSummary: string;
  errorMessage?: string;
}

const jobs = new Map<string, DeploymentJob>();

const upload = multer({
  storage: multer.memoryStorage(),
  limits: { fileSize: MAX_UPLOAD_BYTES, files: 1 },
});

const app = express();
app.use(express.json({ limit: "1mb" }));
app.use(
  cors({
    // Allow the deployed SiteForge web origin and explicitly configured custom origins.
    // Requests without an Origin header (Android/native clients and server-to-server calls)
    // continue to work; browser origins not on the allowlist receive no CORS permission.
    origin: (origin, callback) => {
      if (!origin || WEB_ALLOWED_ORIGINS.has(origin)) {
        callback(null, true);
        return;
      }
      callback(null, false);
    },
    methods: ["GET", "POST", "OPTIONS"],
    allowedHeaders: ["Authorization", "Content-Type"],
    maxAge: 86400,
  })
);

app.get("/health", (_req: Request, res: Response) => {
  res.json({
    ok: true,
    service: "siteforge-cloud-backend",
    gcsConfigured: Boolean(GCS_BUCKET),
    projectConfigured: Boolean(GCP_PROJECT_ID),
  });
});

async function requireFirebaseAuth(req: AuthedRequest, res: Response, next: NextFunction) {
  const authHeader = req.headers.authorization || "";
  if (!authHeader.startsWith("Bearer ")) {
    res.status(401).json({ error: "Missing Bearer Firebase ID token" });
    return;
  }
  const token = authHeader.slice("Bearer ".length).trim();
  try {
    const decoded = await admin.auth().verifyIdToken(token);
    req.uid = decoded.uid;
    next();
  } catch {
    res.status(401).json({ error: "Invalid or expired Firebase ID token" });
  }
}

function sanitizeId(raw: string): string {
  return raw.replace(/[^a-zA-Z0-9_-]/g, "").slice(0, 80);
}

app.post(
  "/api/websites/:websiteId/publish",
  requireFirebaseAuth,
  upload.single("bundle"),
  async (req: AuthedRequest, res: Response) => {
    const uid = req.uid!;
    const websiteId = sanitizeId(req.params.websiteId || "");
    const versionNumber = Number(req.body.versionNumber || 1);
    const detectedTech = String(req.body.detectedTech || "HTML_CSS_JS");
    const customDomain = req.body.customDomain ? String(req.body.customDomain).trim() : undefined;

    if (!websiteId || !req.file) {
      res.status(400).json({ error: "Website ID e ficheiro ZIP são obrigatórios." });
      return;
    }

    if (!GCS_BUCKET || !GCP_PROJECT_ID) {
      res.status(503).json({
        error: "Serviço sem GCS_BUCKET ou GCP_PROJECT_ID configurados nas variáveis de ambiente.",
      });
      return;
    }

    const deploymentId = `dep_${crypto.randomUUID().replace(/-/g, "").slice(0, 14)}`;
    const job: DeploymentJob = {
      deploymentId,
      uid,
      websiteId,
      versionNumber,
      status: "PREPARING",
      logSummary: "A validar ficheiros do arquivo ZIP em memória isolada...",
    };
    jobs.set(deploymentId, job);

    // Return immediate job tracking handle and execute isolated Cloud Build / GCS upload asynchronously
    res.status(202).json(job);

    void executeIsolatedPublish(job, req.file.buffer, detectedTech, customDomain);
  }
);

app.get("/api/deployments/:deploymentId", requireFirebaseAuth, (req: AuthedRequest, res: Response) => {
  const job = jobs.get(req.params.deploymentId);
  if (!job || job.uid !== req.uid) {
    res.status(404).json({ error: "Publicação não encontrada." });
    return;
  }
  res.json(job);
});

async function executeIsolatedPublish(
  job: DeploymentJob,
  zipBuffer: Buffer,
  detectedTech: string,
  customDomain?: string
) {
  const bucket = storage.bucket(GCS_BUCKET);
  const sourceObject = `sources/${job.uid}/${job.websiteId}/v${job.versionNumber}/source.zip`;
  const publishPrefix = `sites/${job.uid}/${job.websiteId}/v${job.versionNumber}`;

  try {
    // 1. Validate ZIP entries against Zip-Slip & blocked executables
    const zip = new AdmZip(zipBuffer);
    const entries = zip.getEntries();
    const blockedExts = new Set([".exe", ".dll", ".so", ".dex", ".jar", ".sh", ".bat"]);
    for (const entry of entries) {
      const normalized = path.posix.normalize(entry.entryName);
      if (normalized.startsWith("..") || path.posix.isAbsolute(normalized)) {
        throw new Error(`Zip-Slip bloqueado: ${entry.entryName}`);
      }
      const ext = path.posix.extname(normalized).toLowerCase();
      if (blockedExts.has(ext)) {
        throw new Error(`Ficheiro executável bloqueado: ${entry.entryName}`);
      }
    }

    // 2. Preserve original ZIP untouched in Google Cloud Storage
    await bucket.file(sourceObject).save(zipBuffer, { contentType: "application/zip" });

    const needsNodeBuild = ["REACT", "NEXTJS", "VITE", "TYPESCRIPT"].includes(detectedTech);

    if (needsNodeBuild) {
      job.status = "BUILDING";
      job.logSummary = "A executar construção isolada no Google Cloud Build (npm ci && npm run build)...";

      const [operation] = await cloudBuild.createBuild({
        projectId: GCP_PROJECT_ID,
        build: {
          source: {
            storageSource: {
              bucket: GCS_BUCKET,
              object: sourceObject,
            },
          },
          steps: [
            {
              name: "node:22-alpine",
              entrypoint: "sh",
              args: [
                "-c",
                "npm ci --ignore-scripts && npm run build && mkdir -p _out && (cp -r dist/* _out/ 2>/dev/null || cp -r out/* _out/ 2>/dev/null || cp -r build/* _out/ 2>/dev/null)",
              ],
            },
            {
              name: "gcr.io/google.com/cloudsdktool/cloud-sdk:alpine",
              entrypoint: "gcloud",
              args: [
                "storage",
                "cp",
                "-r",
                "_out/*",
                `gs://${GCS_BUCKET}/${publishPrefix}/`,
              ],
            },
          ],
        },
      });
      await operation.promise();
    } else {
      job.status = "PUBLISHING";
      job.logSummary = "A publicar ficheiros estáticos isolados para o Google Cloud Storage...";
      for (const entry of entries) {
        if (entry.isDirectory) continue;
        const cleanName = path.posix.normalize(entry.entryName).replace(/^\/+/, "");
        await bucket.file(`${publishPrefix}/${cleanName}`).save(entry.getData());
      }
    }

    const basePublic = PUBLIC_HOST_BASE_URL || `https://storage.googleapis.com/${GCS_BUCKET}`;
    job.status = "PUBLISHED";
    job.publicUrl = customDomain
      ? `https://${customDomain}`
      : `${basePublic}/${publishPrefix}/index.html`;
    job.logSummary = `Construção concluída e publicada em ${job.publicUrl}`;
  } catch (err) {
    job.status = "ERROR";
    job.errorMessage = err instanceof Error ? err.message : "Erro desconhecido na publicação Cloud.";
    job.logSummary = `Falha na publicação: ${job.errorMessage}`;
  }
}

app.listen(PORT, () => {
  console.log(`SiteForge Cloud Backend listening on port ${PORT}`);
});
