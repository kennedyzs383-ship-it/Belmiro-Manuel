# SiteForge Web

Versão de navegador do SiteForge, mantida em paralelo com a aplicação Android em `app/`.

## O que esta versão já permite
- Interface responsiva para computador e telemóvel.
- Importar um ficheiro HTML, uma pasta de website ou um ZIP com `index.html`.
- Pré-visualizar o HTML localmente no navegador.
- Guardar a lista de projetos no armazenamento local do navegador.
- Configurar e testar manualmente um endpoint HTTPS de saúde.

## Limitações importantes
- Os projetos e os seus ficheiros não são enviados para um servidor nem sincronizados entre dispositivos.
- O registo de projetos guarda metadados e o HTML de entrada no armazenamento local do navegador; para voltar a pré-visualizar projetos com recursos externos, pode ser necessário importar os ficheiros novamente.
- A publicação real de websites, autenticação Firebase, sincronização Firestore, gestão de domínios/DNS e histórico de deployments ainda precisam de integração web segura com o backend Cloud Run e Firebase.
- React, Next.js e Vite precisam de build estático antes de serem visualizados como site.
- A pré-visualização é local e não cria um URL público para o website carregado.

## Publicação desta interface
O workflow `.github/workflows/deploy-siteforge-web.yml` publica o conteúdo de `web/` no GitHub Pages quando o workflow está ativo e o Pages está configurado para GitHub Actions no repositório.
