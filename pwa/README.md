# Crônicas de Valdris — Versão Web Mobile-First (PWA)

Esta pasta `/pwa/` contém a versão Web mobile-first instalável como PWA de **Crônicas de Valdris**, 100% independente de build (HTML + CSS + ES Modules puros) e mantendo paridade completa com o aplicativo Android nativo.

## Arquitetura Separada
1. **Dados dos Livros (`/pwa/data/`)**: JSONs oficiais do Livro I (400 seções) e do Prólogo do Livro II (10 seções) em PT-BR, EN e ES.
2. **Motor & Regras (`/pwa/engine/`)**:
   - `mutation.js`: Crônica Mutável com Código da Aventura (`XXXX-XXXX`), remapeamento bijetor `§2..§399`, embaralhamento de escolhas e variação de inimigos comuns.
   - `rules.js`: Regras clássicas de combate, Sorte (`4/1` e `1/3`), provisões, poções, selo Herança do Herói (`12+ Energia`, `Relíquia da Luz + Grimório + 7 itens`, `6+ inimigos` e `24+ seções`) e Simulador de Balanceamento (1.000 partidas).
   - `storage.js`: Modo Convidado 100% offline (`localStorage`), resolução automática de conflitos mantendo o save com mais progresso e suporte opcional a login Google + Firestore.
3. **Idiomas & Glossário (`/pwa/i18n/strings.js`)**: Traduções PT-BR / EN / ES + Glossário Oficial de itens.
4. **Interface (`/pwa/index.html`, `/pwa/styles.css`, `/pwa/app.js`)**: Layout mobile-first centralizado (`660px`), botões `>= 48px`, área segura para notch do iPhone (`env(safe-area-inset-*)`), barra inferior fixa (`Ficha` / `Diário` / `Pausa`), tela de splash e aviso discreto de instalação para Android e iPhone.

## Publicação Imediata (HTTPS)
Basta publicar o conteúdo da pasta `/pwa/` em qualquer hospedagem estática HTTPS:
- **Netlify / Vercel / Cloudflare Pages**: apontar o diretório de saída para `pwa`.
- **GitHub Pages**: publicar a pasta `pwa/`.
- **Firebase Hosting**: definir `"public": "pwa"` no `firebase.json` e executar `firebase deploy --only hosting`.

## Login Google na Nuvem (Opcional)
O jogo funciona 100% offline em Modo Convidado sem nenhuma configuração. Para habilitar a sincronização opcional na nuvem com Google/Firebase na versão Web, defina `window.VALDRIS_FIREBASE_CONFIG` com as credenciais do seu App Web do Firebase antes de carregar `app.js`.
