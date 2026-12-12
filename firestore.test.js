const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_owner_123";
const BOB_UID = "bob_attacker_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

function validWebsitePayload(uid, now) {
  return {
    userId: uid,
    name: "Portfolio Gemini",
    slug: "portfolio-gemini",
    detectedTech: "VITE",
    detectedTechLabel: "Vite + React",
    entryPoint: "index.html",
    packageName: "portfolio-gemini",
    dependenciesCount: 4,
    dependenciesSummary: ["react", "react-dom", "vite"],
    storageBytes: 245760,
    fileCount: 18,
    currentVersionNumber: 1,
    publishStatus: "DRAFT",
    localSandboxPath: "siteforge_vault/" + uid + "/site_1/v1/workspace",
    hasRunnableStaticBundle: true,
    createdAt: now,
    updatedAt: now,
  };
}

test("Unauthenticated users cannot read or write any user collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("websites").get());
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("websites")
      .doc("site_1")
      .set(validWebsitePayload(ALICE_UID, new Date(Date.now() - 1000)))
  );
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("domains").get());
});

test("Cross-user isolation: Bob cannot read, create, update, or delete Alice websites or domains", async () => {
  const past = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx
      .firestore()
      .collection("users")
      .doc(ALICE_UID)
      .collection("websites")
      .doc("site_1")
      .set(validWebsitePayload(ALICE_UID, past));
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("websites").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("websites").doc("site_1").get());
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("websites")
      .doc("site_1")
      .update({ name: "Hijacked", updatedAt: new Date(Date.now() - 1000) })
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("websites")
      .doc("site_2")
      .set(validWebsitePayload(BOB_UID, past))
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("websites").doc("site_1").delete()
  );
});

test("Owner website CRUD, version creation, and shadow-field rejection", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const siteRef = aliceDb.collection("users").doc(ALICE_UID).collection("websites").doc("site_1");

  await assertSucceeds(siteRef.set(validWebsitePayload(ALICE_UID, created)));
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("websites").get()
  );

  // Reject ghost field
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("websites")
      .doc("site_ghost")
      .set({ ...validWebsitePayload(ALICE_UID, created), isAdminOverride: true })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("websites")
      .doc("site_future")
      .set(validWebsitePayload(ALICE_UID, new Date(Date.now() + 60000)))
  );

  // Allowed partial update: publish status
  await assertSucceeds(
    siteRef.update({
      publishStatus: "PUBLISHED",
      publicUrl: "https://portfolio-gemini.run.app",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject immutable slug mutation
  await assertFails(
    siteRef.update({
      slug: "hacked-slug",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Version subcollection create (requires existing parent website)
  const versionRef = siteRef.collection("versions").doc("v1");
  await assertSucceeds(
    versionRef.set({
      userId: ALICE_UID,
      websiteId: "site_1",
      versionNumber: 1,
      sourceFileName: "portfolio.zip",
      sourceKind: "ZIP",
      detectedTechLabel: "Vite + React",
      entryPoint: "index.html",
      storageBytes: 245760,
      fileCount: 18,
      sha256Checksum: "a".repeat(64),
      buildStatus: "READY",
      releaseNotes: "Versao inicial",
      preservedOriginalPath: "siteforge_vault/alice/site_1/v1/original/portfolio.zip",
      extractedPath: "siteforge_vault/alice/site_1/v1/workspace",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Orphan version fails when parent website does not exist
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("websites")
      .doc("missing_site")
      .collection("versions")
      .doc("v1")
      .set({
        userId: ALICE_UID,
        websiteId: "missing_site",
        versionNumber: 1,
        sourceFileName: "orphan.zip",
        sourceKind: "ZIP",
        detectedTechLabel: "HTML",
        entryPoint: "index.html",
        storageBytes: 100,
        fileCount: 1,
        sha256Checksum: "b".repeat(64),
        buildStatus: "READY",
        releaseNotes: "",
        preservedOriginalPath: "orig",
        extractedPath: "ext",
        createdAt: created,
        updatedAt: created,
      })
  );
});

test("Custom domains, deployments terminal locking, audit logs immutability, and cloud settings", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("websites")
      .doc("site_1")
      .set(validWebsitePayload(ALICE_UID, created))
  );

  // Domain create + verify update
  const domRef = aliceDb.collection("users").doc(ALICE_UID).collection("domains").doc("dom_1");
  await assertSucceeds(
    domRef.set({
      userId: ALICE_UID,
      domainName: "meudominio.pt",
      verificationToken: "siteforge-verify=abc123456789",
      cnameTarget: "ghs.googlehosted.com",
      ownershipVerified: false,
      dnsConnected: false,
      sslActive: false,
      sslStatus: "PENDING",
      lastCheckSummary: "Aguardando configuracao DNS",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    domRef.update({
      ownershipVerified: true,
      dnsConnected: true,
      sslActive: true,
      sslStatus: "ACTIVE",
      lastCheckedAt: new Date(Date.now() - 1000),
      lastCheckSummary: "TXT, CNAME e TLS verificados",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Deployment create + terminal lock
  const depRef = aliceDb.collection("users").doc(ALICE_UID).collection("deployments").doc("dep_1");
  await assertSucceeds(
    depRef.set({
      userId: ALICE_UID,
      websiteId: "site_1",
      websiteName: "Portfolio Gemini",
      versionNumber: 1,
      status: "PREPARING",
      logSummary: "A preparar ambiente de construcao...",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    depRef.update({
      status: "PUBLISHED",
      publicUrl: "https://portfolio.example.run.app",
      logSummary: "Publicado com sucesso",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Terminal state locking: cannot mutate after PUBLISHED
  await assertFails(
    depRef.update({
      status: "BUILDING",
      logSummary: "Retry",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Audit log is append-only (no update)
  const logRef = aliceDb.collection("users").doc(ALICE_UID).collection("audit_logs").doc("log_1");
  await assertSucceeds(
    logRef.set({
      userId: ALICE_UID,
      action: "UPLOAD_ZIP",
      targetName: "Portfolio Gemini",
      details: "18 ficheiros validados",
      severity: "SUCCESS",
      createdAt: created,
    })
  );
  await assertFails(logRef.update({ severity: "ERROR" }));

  // Cloud infra settings
  const settingsRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("settings")
    .doc("cloud_infra");
  await assertSucceeds(
    settingsRef.set({
      userId: ALICE_UID,
      cloudRunEndpointUrl: "https://siteforge-api.run.app",
      gcpProjectId: "my-gcp-project",
      gcsBucketName: "my-sites-bucket",
      defaultCnameTarget: "ghs.googlehosted.com",
      maxUploadSizeMb: 50,
      createdAt: created,
      updatedAt: created,
    })
  );
});
