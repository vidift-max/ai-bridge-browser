# Blogger SEO Intelligence — Protótipo Visual

Protótipo funcional, independente e **sem conexão com o Blogger real**, construído em
HTML5 + CSS3 + JavaScript puro, inspirado na interface do Google Blogger.

## Como executar

### Opção 1 — avaliação rápida no tablet
Abra o arquivo `standalone.html` no Chrome do tablet Android. Ele contém tudo embutido
(CSS + JS inline) e funciona sem servidor.

### Opção 2 — projeto completo (recomendado)
Sirva a pasta por HTTP local ou hospede-a. Exemplos:

```bash
# Python
cd blogger-seo-intelligence
python3 -m http.server 8080
# abra http://localhost:8080
```

```bash
# Node
npx serve blogger-seo-intelligence
```

### Instalação como PWA
Para instalar como app (modo standalone) é necessário servir por **HTTPS**
(ou `localhost`). O `file://` permite usar a interface, mas **não** permite o
registro do service worker nem a instalação efetiva como PWA. Os ícones PNG
(192/512) já estão incluídos em `icons/`.

## Estrutura

| Arquivo | Função |
|---|---|
| `index.html` | Estrutura da aplicação |
| `styles.css` | Estilos organizados por componentes |
| `app.js` | Dados fictícios + toda a lógica de interação |
| `manifest.json` | Metadados PWA |
| `service-worker.js` | Cache offline (requer HTTPS) |
| `offline.html` | Fallback offline |
| `icons/` | Ícone SVG + PNG 192/512 |
| `standalone.html` | Versão autônoma para avaliação rápida |

## Funcionalidades implementadas

- Menu lateral hambúrguer (com overlay e tecla Esc).
- Navegação entre as 5 áreas: Visão geral, Artigos, Páginas, Tema, Configurações.
- Configurações com 4 sub-áreas: Domínio, AdSense, SEO e canibalização, Backup.
- Painel Visão geral: indicadores, atividade recente, alertas, estado da análise.
- Artigos: **54 artigos fictícios**, pesquisa, filtro por categoria/situação,
  ordenação (data, título, views), paginação funcional, modal de detalhes.
- Páginas: **10 páginas fictícias**, pesquisa, filtro por tipo/situação,
  ordenação, paginação, modal de detalhes.
- Tema: prévia visual, organização de layout com gadgets (ligados/desligados),
  nota de limitações de integração.
- SEO e canibalização: 5 clusters fictícios com palavras-chave compartilhadas,
  intenção de busca, % de sobreposição, recomendações e histórico de análises.
- Backup e recuperação: fluxo visual em 5 etapas (criar → validar → revisar →
  aprovar → recuperar) com indicadores de progresso.
- Toasts de confirmação, estados vazios, indicadores de carregamento.
- Navegação por teclado (Tab, Enter/Espaço em cards, Esc para fechar).
- PWA: manifest, service worker, fallback offline, ícones.

## Funcionalidades apenas demonstrativas

- Todos os diagnósticos de canibalização (dados fictícios identificados como demonstração).
- Fluxo de backup (nenhum arquivo real é criado ou restaurado).
- Ações Editar/Visualizar/Excluir e botões "Gerar plano"/"Exportar".
- Configurações de Domínio e AdSense (somente leitura ilustrativa).
- Personalização de tema e edição de HTML.

## Limitações conhecidas

- Nenhuma persistência: o estado reinicia ao recarregar a página.
- O service worker não é registrado via `file://` (limitação do navegador).
- Sem gráficos de estatísticas detalhados (mantido escopo do briefing).
- Não há testes automatizados — protótipo destinado à validação visual.

## Segurança

Sem credenciais, sem tokens, sem requisições externas, sem scripts de terceiros,
sem acesso ao Blogger real. Todos os dados são fictícios e identificados como tal.
