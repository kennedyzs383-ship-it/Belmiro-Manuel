# SiteForge Cloud Infrastructure Setup Guide

O diretório `/cloud-backend` contém o servidor backend real preparado para correr no **Google Cloud Run**, construir projetos no **Google Cloud Build** e armazenar cada website de forma isolada no **Google Cloud Storage**.

## 1. Pré-requisitos no Google Cloud
1. Cria ou seleciona o teu projeto Google Cloud (`GCP_PROJECT_ID`).
2. Ativa as APIs necessárias:
   ```bash
   gcloud services enable run.googleapis.com cloudbuild.googleapis.com storage.googleapis.com dns.googleapis.com
   ```
3. Cria um bucket Cloud Storage dedicado aos websites:
   ```bash
   gcloud storage buckets create gs://TEU_BUCKET_SITEFORGE --location=europe-west1 --uniform-bucket-level-access
   ```
4. (Opcional) Configura um Google Cloud HTTPS Load Balancer + Cloud CDN + Managed SSL Certificate apontado para o bucket ou para o serviço Cloud Run para servir os teus domínios personalizados com HTTPS automático.

## 2. Variáveis de Ambiente (Nunca colocar segredos no código)
Configura no Cloud Run:
- `GCP_PROJECT_ID`: ID do teu projeto Google Cloud
- `GCS_BUCKET`: Nome do bucket Cloud Storage
- `PUBLIC_HOST_BASE_URL`: URL base HTTPS do teu Load Balancer / CDN (opcional; fallback para Cloud Storage)
- `MAX_UPLOAD_BYTES`: Limite de upload em bytes (ex: `52428800` para 50 MB)
- `WEB_ALLOWED_ORIGINS`: lista separada por vírgulas das origens web autorizadas por CORS. Por padrão, permite apenas `https://kennedyzs383-ship-it.github.io`. Acrescenta a origem do teu domínio personalizado quando o configurares; não uses `*` em produção.

## 3. Deploy no Google Cloud Run
```bash
cd cloud-backend
gcloud builds submit --tag gcr.io/$GCP_PROJECT_ID/siteforge-api
gcloud run deploy siteforge-api \
  --image gcr.io/$GCP_PROJECT_ID/siteforge-api \
  --platform managed \
  --region europe-west1 \
  --allow-unauthenticated \
  --set-env-vars GCP_PROJECT_ID=$GCP_PROJECT_ID,GCS_BUCKET=TEU_BUCKET_SITEFORGE
```
*(Nota: Todas as rotas `/api/*` exigem um Firebase Auth ID Token válido no cabeçalho `Authorization: Bearer <token>`.)*

## 4. Ligar na Aplicação Android
1. Abre **Definições** na aplicação **SiteForge**.
2. Cola o URL HTTPS devolvido pelo Cloud Run (ex: `https://siteforge-api-xxxx-ew.a.run.app`).
3. Preenche o ID do Projeto GCP e nome do Bucket GCS e clica em **Testar Ligação** -> **Guardar Definições**.
