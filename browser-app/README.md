# SiteForge Web independente

Versão Web separada em `browser-app/`; a aplicação Android original em `app/` não foi alterada.

Inclui dashboard, criação de projeto, importação de ficheiros e ZIP, pré-visualização HTML isolada, biblioteca local, registo local de domínios, histórico e ligação ao endpoint de publicação existente.

Limitações: ainda não inclui Firebase Web/Google Sign-In, sincronização com Firestore, verificação DNS/SSL nem consulta automática do estado do deployment. Os dados ficam no navegador. Publicação exige endpoint ativo, CORS e Firebase ID token válido. O ZIP é lido com JSZip via CDN.