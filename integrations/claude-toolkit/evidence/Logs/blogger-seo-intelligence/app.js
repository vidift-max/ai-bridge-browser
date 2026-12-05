/* ============================================================
   Blogger SEO Intelligence — Protótipo
   JavaScript puro · dados 100% fictícios
   ============================================================ */
"use strict";

/* ---------------- Dados fictícios ---------------- */
const BLOG = { name: "STATESIDE MONEY" };

const CATEGORIES = ["Crédito", "Impostos", "Investimentos", "Orçamento", "Hipoteca", "Poupança", "Mercado"];
const STATUS_ART = ["Publicado", "Publicado", "Publicado", "Rascunho", "Agendado"];

const ARTICLE_TITLES = [
  "U.S. Consumer Credit Jumped in September: What Fed Data Says",
  "2027 Tax Brackets & Standard Deduction: What the IRS Changed",
  "U.S. Productivity Rose 3.6% in Q3: What It Means for Workers",
  "Why $118 Billion Is Moving Into U.S. Money Market Funds",
  "Credit Card Debt Hits $1.16 Trillion in Q3 2026",
  "Mortgage Rates Fall to 7.18% as Homebuyer Demand Stays Strong",
  "2026 Holiday Spending Forecast: 4.5% Growth, Only 1.1% Real",
  "401(k) Losses: What a 4.4% Fall Means for Retirement Savers",
  "Personal Borrowing Hits a New High: What the Latest Data Shows",
  "November Jobs Report: Where Hiring Grew and Where It Shrunk",
  "How to Build an Emergency Fund in 6 Months",
  "Emergency Fund Basics: How Much Do You Really Need?",
  "High-Yield Savings Accounts: Best Rates of December 2026",
  "Money Market Funds vs. Savings Accounts: Which Wins in 2026?",
  "CD Ladders Explained: A Beginner's Guide",
  "How to Improve Your Credit Score in 90 Days",
  "Credit Score Ranges: What Counts as Good in 2026?",
  "Free Credit Score Tools Compared: Which One Is Accurate?",
  "What Is a Good APR for a Credit Card Right Now?",
  "Balance Transfer Cards: How to Pay Off Debt Faster",
  "2027 Federal Tax Brackets Explained for Beginners",
  "Standard Deduction 2027: What Changed and Who Benefits",
  "Child Tax Credit 2027: Eligibility and Amounts",
  "How to File Taxes for Free in 2027",
  "Freelancer Tax Guide: Deductions You Should Not Miss",
  "30-Year vs. 15-Year Mortgage: The Real Cost Difference",
  "How to Get Pre-Approved for a Mortgage in 2026",
  "FHA vs. Conventional Loans: Which Fits Your Budget?",
  "First-Time Homebuyer Programs by State",
  "How Much House Can You Afford on $75,000 a Year?",
  "Index Funds for Beginners: Start With $100",
  "S&P 500 Outlook 2027: Analyst Predictions Summarized",
  "Dividend Investing Basics: Building Passive Income",
  "Roth IRA vs. Traditional IRA: The Complete Comparison",
  "How to Rebalance Your Portfolio in 2026",
  "50/30/20 Budget Rule: Does It Still Work?",
  "Zero-Based Budgeting: A Step-by-Step Guide",
  "Best Budgeting Apps of 2026 (Free and Paid)",
  "How to Cut Grocery Costs Without Coupons",
  "Weekly Budget Template: Download and Customize",
  "Holiday Budget Planner: Avoid January Debt",
  "Inflation and Your Savings: What 3% Really Means",
  "CPI Report November 2026: Key Takeaways",
  "How Tariffs Affect Consumer Prices in 2026",
  "Gas Prices Today: National Average and Trends",
  "Recession Indicators: What Economists Watch",
  "Side Hustles That Pay $1,000 a Month in 2026",
  "How to Start Freelancing With No Experience",
  "Passive Income Ideas That Actually Work",
  "Negotiating a Raise: Scripts That Work",
  "Student Loan Forgiveness Updates for 2026",
  "How to Pay Off $20,000 in Credit Card Debt",
  "Free Credit Report: How to Get Yours Every Week",
  "Debt Snowball vs. Debt Avalanche: Which Is Faster?"
];

function seededDate(i) {
  // Datas fictícias distribuídas entre set e dez/2026
  const base = new Date(2026, 8, 15); // 15/set/2026
  const d = new Date(base.getTime() + i * 2.3 * 86400000);
  return d.toLocaleDateString("pt-BR", { day: "2-digit", month: "short", year: "numeric" });
}

const POSTS = ARTICLE_TITLES.map((title, i) => ({
  id: i + 1,
  title,
  category: CATEGORIES[i % CATEGORIES.length],
  status: STATUS_ART[i % STATUS_ART.length],
  date: seededDate(i),
  views: 120 + ((i * 137) % 980),
  comments: (i * 7) % 5,
  words: 800 + ((i * 331) % 1400)
}));

const PAGES = [
  { id: 1, title: "About Stateside Money", type: "Institucional", status: "Publicado", date: "21 de out. de 2026", views: 1240 },
  { id: 2, title: "Privacy Policy", type: "Institucional", status: "Publicado", date: "21 de out. de 2026", views: 890 },
  { id: 3, title: "Terms of Use", type: "Institucional", status: "Publicado", date: "21 de out. de 2026", views: 610 },
  { id: 4, title: "Contact", type: "Institucional", status: "Publicado", date: "21 de out. de 2026", views: 432 },
  { id: 5, title: "Flight Finder: Compare Flights on Google, Skyscanner & Kayak (Free)", type: "Ferramenta", status: "Publicado", date: "21 de out. de 2026", views: 237 },
  { id: 6, title: "Currency Converter: Daily Exchange Rates for 30+ Currencies (Free)", type: "Ferramenta", status: "Publicado", date: "21 de out. de 2026", views: 186 },
  { id: 7, title: "Credit Score Estimator: Estimate Your Credit Score Range (Free)", type: "Ferramenta", status: "Publicado", date: "21 de out. de 2026", views: 280 },
  { id: 8, title: "Financial Literacy Quiz: Test Your Money Knowledge (Free)", type: "Ferramenta", status: "Publicado", date: "21 de out. de 2026", views: 283 },
  { id: 9, title: "Loan Calculator: Estimate Monthly Payments & Total Interest", type: "Ferramenta", status: "Publicado", date: "21 de out. de 2026", views: 351 },
  { id: 10, title: "Disclosure & Affiliate Disclaimer", type: "Conteúdo", status: "Rascunho", date: "30 de nov. de 2026", views: 0 }
];

const SEO_CLUSTERS = [
  {
    id: 1, severity: "alta", intent: "Comercial / comparativa",
    keywords: ["emergency fund", "emergency savings", "how much emergency fund"],
    posts: [
      { title: "How to Build an Emergency Fund in 6 Months", overlap: 87 },
      { title: "Emergency Fund Basics: How Much Do You Really Need?", overlap: 82 }
    ],
    recommendation: "Fundir os dois artigos em um guia definitivo ou diferenciar: um prático (como construir) e outro de referência (quanto guardar). Redirecionar o de menor tráfego após a fusão."
  },
  {
    id: 2, severity: "alta", intent: "Informacional",
    keywords: ["credit score", "improve credit score", "good credit score range"],
    posts: [
      { title: "How to Improve Your Credit Score in 90 Days", overlap: 91 },
      { title: "Credit Score Ranges: What Counts as Good in 2026?", overlap: 78 },
      { title: "Free Credit Score Tools Compared: Which One Is Accurate?", overlap: 64 }
    ],
    recommendation: "Alta sobreposição de intenção informacional. Sugerido: consolidar 'ranges' dentro do guia principal e manter a comparação de ferramentas com foco transacional (melhores apps)."
  },
  {
    id: 3, severity: "media", intent: "Informacional / notícia",
    keywords: ["2027 tax brackets", "standard deduction 2027", "child tax credit"],
    posts: [
      { title: "2027 Federal Tax Brackets Explained for Beginners", overlap: 74 },
      { title: "Standard Deduction 2027: What Changed and Who Benefits", overlap: 69 }
    ],
    recommendation: "Sobreposição moderada. Diferenciar com ângulos distintos: faixas (o que mudou) vs. dedução (quem beneficia). Adicionar links cruzados com âncoras distintas."
  },
  {
    id: 4, severity: "media", intent: "Comercial",
    keywords: ["high yield savings", "money market fund", "best savings rates"],
    posts: [
      { title: "High-Yield Savings Accounts: Best Rates of December 2026", overlap: 71 },
      { title: "Money Market Funds vs. Savings Accounts: Which Wins in 2026?", overlap: 66 },
      { title: "CD Ladders Explained: A Beginner's Guide", overlap: 41 }
    ],
    recommendation: "Intenções complementares mas palavras-chave compartilhadas. Manter os três, reforçando internal links e CTAs diferenciados (comparador vs. explicação vs. tutorial)."
  },
  {
    id: 5, severity: "baixa", intent: "Transacional",
    keywords: ["pay off credit card debt", "debt snowball", "balance transfer"],
    posts: [
      { title: "How to Pay Off $20,000 in Credit Card Debt", overlap: 58 },
      { title: "Debt Snowball vs. Debt Avalanche: Which Is Faster?", overlap: 52 }
    ],
    recommendation: "Baixa canibalização real — intenções complementares (estudo de caso vs. método). Apenas padronizar títulos H2 para evitar competição em snippets."
  }
];

const SEO_HISTORY = [
  { text: "Análise completa: 54 artigos, 5 clusters detectados", time: "04/12/2026" },
  { text: "Análise completa: 51 artigos, 4 clusters detectados", time: "27/11/2026" },
  { text: "Análise completa: 48 artigos, 6 clusters detectados", time: "20/11/2026" },
  { text: "Primeira análise de canibalização executada", time: "13/11/2026" }
];

const BACKUP_HISTORY = [
  { text: "backup-2026-11-30.xml · 2,1 MB · validado", time: "30/11/2026" },
  { text: "backup-2026-11-15.xml · 2,0 MB · validado", time: "15/11/2026" },
  { text: "backup-2026-11-01.xml · 1,9 MB · validado", time: "01/11/2026" }
];

const THEME_LAYOUT = [
  { section: "Barra lateral (superior)", gadgets: [{ name: "About the Author", on: true }, { name: "Search This Blog", on: true }] },
  { section: "Cabeçalho", gadgets: [{ name: "Header (STATESIDE MONEY)", on: true }] },
  { section: "Lista de páginas (superior)", gadgets: [{ name: "Páginas", on: false }] },
  { section: "Anúncios", gadgets: [{ name: "AdSense 1", on: false }, { name: "AdSense 2", on: false }] },
  { section: "Corpo da página", gadgets: [{ name: "Publicação em destaque", on: false }, { name: "Blog Posts", on: true }, { name: "Popular Guides", on: true }] },
  { section: "Barra lateral (inferior)", gadgets: [{ name: "Arquivo", on: false }, { name: "Labels", on: true }, { name: "Denunciar abuso", on: false }] },
  { section: "Rodapé", gadgets: [{ name: "Atribuição", on: true }] }
];

/* ---------------- Estado ---------------- */
const state = {
  view: "dashboard",
  posts: { search: "", category: "", status: "", sort: "date-desc", page: 1, perPage: 8 },
  pages: { search: "", type: "", status: "", sort: "date-desc", page: 1, perPage: 5 },
  navHistory: []
};

const $ = (sel) => document.querySelector(sel);
const $$ = (sel) => Array.from(document.querySelectorAll(sel));

/* ---------------- Utilitários ---------------- */
function toast(msg) {
  const t = $("#toast");
  t.textContent = msg;
  t.classList.add("show");
  clearTimeout(toast._timer);
  toast._timer = setTimeout(() => t.classList.remove("show"), 2800);
}

function openModal(title, html) {
  $("#modal-title").textContent = title;
  $("#modal-body").innerHTML = html;
  $("#modal-backdrop").hidden = false;
  $("#modal-close").focus();
}
function closeModal() { $("#modal-backdrop").hidden = true; }

const THUMB_COLORS = ["#ef6c00", "#00897b", "#5e35b1", "#3949ab", "#c62828", "#546e7a"];
function thumbStyle(i) { return `background:${THUMB_COLORS[i % THUMB_COLORS.length]}`; }

/* ---------------- Navegação ---------------- */
const VIEW_IDS = ["dashboard", "posts", "pages", "theme", "settings-domain", "settings-adsense", "settings-seo", "settings-backup"];

function showView(view, pushHistory = true) {
  if (!VIEW_IDS.includes(view)) view = "dashboard";
  state.view = view;
  VIEW_IDS.forEach(id => { $("#view-" + id).hidden = id !== view; });

  // Destaque no menu
  $$(".nav-item").forEach(b => b.classList.toggle("active", b.dataset.view === view || (view.startsWith("settings") && b.dataset.view === "settings")));
  $$(".sub-item").forEach(b => b.classList.toggle("active", b.dataset.view === view));
  const settingsOpen = view.startsWith("settings");
  $("#sub-settings").hidden = !settingsOpen;

  if (pushHistory) state.navHistory.push(view);
  if (window.innerWidth <= 860) closeSidebar();
  window.scrollTo({ top: 0, behavior: "smooth" });
}

function openSidebar() {
  $("#sidebar").classList.add("open");
  $("#overlay").hidden = false;
  $("#btn-menu").setAttribute("aria-expanded", "true");
}
function closeSidebar() {
  $("#sidebar").classList.remove("open");
  $("#overlay").hidden = true;
  $("#btn-menu").setAttribute("aria-expanded", "false");
}

/* ---------------- Visão geral ---------------- */
function renderDashboard() {
  $("#dash-blog-title").textContent = BLOG.name;
  const pub = POSTS.filter(p => p.status === "Publicado").length;
  const draft = POSTS.filter(p => p.status === "Rascunho").length;
  const sched = POSTS.filter(p => p.status === "Agendado").length;
  const totalViews = POSTS.reduce((s, p) => s + p.views, 0);

  $("#dash-stats").innerHTML = [
    ["Artigos publicados", pub], ["Rascunhos", draft], ["Agendados", sched],
    ["Páginas", PAGES.length], ["Visualizações (mês)", "8.670"], ["Total de views", totalViews.toLocaleString("pt-BR")]
  ].map(([l, v]) => `<div class="card stat-card"><div class="stat-value">${v}</div><div class="stat-label">${l}</div></div>`).join("");

  $("#dash-activity").innerHTML = [
    ["Artigo publicado: " + POSTS[0].title, "hoje"],
    ["Análise SEO executada: 5 clusters encontrados", "hoje"],
    ["Rascunho atualizado: " + POSTS[3].title, "ontem"],
    ["Página atualizada: Privacy Policy", "2 dias"],
    ["Backup validado: backup-2026-11-30.xml", "4 dias"]
  ].map(([t, time]) => `<li><span>${t}</span><span class="time-tag">${time}</span></li>`).join("");

  $("#dash-alerts").innerHTML = [
    "2 pares de artigos competem por 'emergency fund'",
    "Sobreposição alta em 'credit score' (3 artigos)",
    "1 artigo agendado para publicação em breve",
    "Página 'Disclosure' ainda em rascunho"
  ].map(t => `<li><span>${t}</span></li>`).join("");

  $("#dash-analysis").innerHTML = `
    <p class="muted">Última análise: <strong>hoje, 19:42</strong> · Cobertura: 54/54 artigos · Duração simulada: 3,2 s</p>
    <div class="progress-track"><div class="progress-fill" style="width:86%"></div></div>
    <p class="muted small">Saúde editorial geral: <strong>86%</strong> · 5 clusters de canibalização sob monitoramento</p>`;
}

/* ---------------- Artigos ---------------- */
function filteredPosts() {
  const s = state.posts;
  let list = POSTS.filter(p =>
    (!s.search || p.title.toLowerCase().includes(s.search.toLowerCase())) &&
    (!s.category || p.category === s.category) &&
    (!s.status || p.status === s.status)
  );
  const byDateDesc = (a, b) => b.id - a.id;
  switch (s.sort) {
    case "date-asc": list = [...list].sort((a, b) => a.id - b.id); break;
    case "title": list = [...list].sort((a, b) => a.title.localeCompare(b.title)); break;
    case "views": list = [...list].sort((a, b) => b.views - a.views); break;
    default: list = [...list].sort(byDateDesc);
  }
  return list;
}

function renderPosts() {
  const list = filteredPosts();
  const s = state.posts;
  const totalPages = Math.max(1, Math.ceil(list.length / s.perPage));
  if (s.page > totalPages) s.page = totalPages;
  const slice = list.slice((s.page - 1) * s.perPage, s.page * s.perPage);

  $("#posts-count").textContent = `${list.length} de ${POSTS.length}`;

  const box = $("#posts-list");
  if (!slice.length) {
    box.innerHTML = `<div class="empty-state"><p>😕 Nenhum artigo encontrado.</p><p class="muted">Ajuste a pesquisa ou os filtros.</p></div>`;
  } else {
    box.innerHTML = slice.map(p => `
      <article class="item-card" tabindex="0" role="button" data-id="${p.id}" aria-label="Ver detalhes de ${p.title}">
        <div class="item-thumb" style="${thumbStyle(p.id)}" aria-hidden="true">${p.title.charAt(0)}</div>
        <div class="item-main">
          <div class="item-title">${p.title}</div>
          <div class="item-meta">
            <span class="status-pill status-${p.status}">${p.status}</span>
            <span>${p.date}</span>
            <span class="chip">${p.category}</span>
          </div>
        </div>
        <div class="item-side">
          <div class="views">${p.views}</div>
          <div>👁 views</div>
        </div>
      </article>`).join("");
  }
  renderPagination("#posts-pagination", s.page, totalPages, (pg) => { s.page = pg; renderPosts(); });
}

/* ---------------- Páginas ---------------- */
function filteredPages() {
  const s = state.pages;
  let list = PAGES.filter(p =>
    (!s.search || p.title.toLowerCase().includes(s.search.toLowerCase())) &&
    (!s.type || p.type === s.type) &&
    (!s.status || p.status === s.status)
  );
  if (s.sort === "title") list = [...list].sort((a, b) => a.title.localeCompare(b.title));
  return list;
}

function renderPages() {
  const list = filteredPages();
  const s = state.pages;
  const totalPages = Math.max(1, Math.ceil(list.length / s.perPage));
  if (s.page > totalPages) s.page = totalPages;
  const slice = list.slice((s.page - 1) * s.perPage, s.page * s.perPage);

  $("#pages-count").textContent = `${list.length} de ${PAGES.length}`;
  const box = $("#pages-list");
  if (!slice.length) {
    box.innerHTML = `<div class="empty-state"><p>😕 Nenhuma página encontrada.</p></div>`;
  } else {
    box.innerHTML = slice.map(p => `
      <article class="item-card" tabindex="0" role="button" data-id="${p.id}" aria-label="Ver detalhes de ${p.title}">
        <div class="item-thumb" style="${thumbStyle(p.id + 2)}" aria-hidden="true">${p.title.charAt(0)}</div>
        <div class="item-main">
          <div class="item-title">${p.title}</div>
          <div class="item-meta">
            <span class="status-pill status-${p.status}">${p.status}</span>
            <span>${p.date}</span>
            <span class="chip">${p.type}</span>
          </div>
        </div>
        <div class="item-side">
          <div class="views">${p.views}</div>
          <div>👁 views</div>
        </div>
      </article>`).join("");
  }
  renderPagination("#pages-pagination", s.page, totalPages, (pg) => { s.page = pg; renderPages(); });
}

/* ---------------- Paginação ---------------- */
function renderPagination(sel, current, total, onGo) {
  const nav = $(sel);
  if (total <= 1) { nav.innerHTML = ""; return; }
  let html = `<button ${current === 1 ? "disabled" : ""} data-pg="${current - 1}" aria-label="Página anterior">‹</button>`;
  for (let i = 1; i <= total; i++) {
    html += `<button class="${i === current ? "current" : ""}" data-pg="${i}" aria-label="Página ${i}" ${i === current ? 'aria-current="page"' : ""}>${i}</button>`;
  }
  html += `<button ${current === total ? "disabled" : ""} data-pg="${current + 1}" aria-label="Próxima página">›</button>`;
  nav.innerHTML = html;
  nav.querySelectorAll("button:not(:disabled)").forEach(b =>
    b.addEventListener("click", () => onGo(Number(b.dataset.pg)))
  );
}

/* ---------------- Modal de detalhes ---------------- */
function showPostDetail(id) {
  const p = POSTS.find(x => x.id === id);
  if (!p) return;
  openModal("Detalhes do artigo", `
    <div class="detail-row"><span>Título</span><strong>${p.title}</strong></div>
    <div class="detail-row"><span>Categoria</span><strong>${p.category}</strong></div>
    <div class="detail-row"><span>Situação</span><strong class="status-pill status-${p.status}">${p.status}</strong></div>
    <div class="detail-row"><span>Data</span><strong>${p.date}</strong></div>
    <div class="detail-row"><span>Visualizações</span><strong>${p.views}</strong></div>
    <div class="detail-row"><span>Comentários</span><strong>${p.comments}</strong></div>
    <div class="detail-row"><span>Extensão</span><strong>${p.words} palavras</strong></div>
    <p class="muted small" style="margin-top:14px">Ações de edição são ilustrativas neste protótipo.</p>
    <div class="shortcut-row">
      <button class="btn-outline" data-demo="Edição não disponível no protótipo.">Editar</button>
      <button class="btn-outline" data-demo="Visualização pública não disponível no protótipo.">Visualizar</button>
      <button class="btn-outline" data-demo="Nenhuma alteração real é feita.">Excluir</button>
    </div>`);
}
function showPageDetail(id) {
  const p = PAGES.find(x => x.id === id);
  if (!p) return;
  openModal("Detalhes da página", `
    <div class="detail-row"><span>Título</span><strong>${p.title}</strong></div>
    <div class="detail-row"><span>Tipo</span><strong>${p.type}</strong></div>
    <div class="detail-row"><span>Situação</span><strong class="status-pill status-${p.status}">${p.status}</strong></div>
    <div class="detail-row"><span>Última atualização</span><strong>${p.date}</strong></div>
    <div class="detail-row"><span>Visualizações</span><strong>${p.views}</strong></div>
    <p class="muted small" style="margin-top:14px">Ações ilustrativas — dados fictícios.</p>
    <div class="shortcut-row">
      <button class="btn-outline" data-demo="Edição não disponível no protótipo.">Editar</button>
      <button class="btn-outline" data-demo="Visualização pública não disponível no protótipo.">Visualizar</button>
    </div>`);
}

/* ---------------- Tema ---------------- */
function renderTheme() {
  $("#theme-layout").innerHTML = THEME_LAYOUT.map(sec => `
    <div class="layout-section">
      <h3>${sec.section}</h3>
      ${sec.gadgets.map(g => `<span class="gadget-chip ${g.on ? "" : "off"}">${g.on ? "👁" : "🚫"} ${g.name}</span>`).join("")}
    </div>`).join("");
  const all = THEME_LAYOUT.flatMap(s => s.gadgets);
  $("#theme-gadgets").innerHTML = all.map(g =>
    `<span class="gadget-chip ${g.on ? "" : "off"}">${g.on ? "👁" : "🚫"} ${g.name}</span>`).join("");
}

/* ---------------- SEO ---------------- */
function renderSEO() {
  const sevCount = { alta: 0, media: 0, baixa: 0 };
  SEO_CLUSTERS.forEach(c => sevCount[c.severity]++);
  $("#seo-stats").innerHTML = [
    ["Clusters detectados", SEO_CLUSTERS.length],
    ["Risco alto", sevCount.alta],
    ["Risco médio", sevCount.media],
    ["Risco baixo", sevCount.baixa],
    ["Artigos analisados", POSTS.length]
  ].map(([l, v]) => `<div class="card stat-card"><div class="stat-value">${v}</div><div class="stat-label">${l}</div></div>`).join("");

  $("#seo-clusters").innerHTML = SEO_CLUSTERS.map(c => `
    <div class="card cluster-card severity-${c.severity}">
      <h2>Cluster #${c.id} · Risco ${c.severity.toUpperCase()} <span class="chip">Intenção: ${c.intent}</span></h2>
      <div class="cluster-keywords">${c.keywords.map(k => `<span class="chip kw-chip">${k}</span>`).join("")}</div>
      <ul class="cluster-posts">
        ${c.posts.map(p => `<li><span>${p.title}</span><span class="chip">sobreposição ${p.overlap}%</span></li>`).join("")}
      </ul>
      <div class="recommend-box"><strong>Recomendação:</strong> ${c.recommendation}</div>
      <div class="shortcut-row">
        <button class="btn-outline" data-demo="Plano de diferenciação gerado (demonstração).">Gerar plano de diferenciação</button>
        <button class="btn-outline" data-demo="Exportação indisponível no protótipo.">Exportar diagnóstico</button>
      </div>
    </div>`).join("");

  $("#seo-history").innerHTML = SEO_HISTORY.map(h =>
    `<li><span>${h.text}</span><span class="time-tag">${h.time}</span></li>`).join("");
}

/* ---------------- Backup ---------------- */
function setBackupStep(step) {
  $$("#backup-steps li").forEach(li => {
    const n = Number(li.dataset.step);
    li.classList.toggle("done", n < step);
    li.classList.toggle("active", n === step);
  });
}
function resetBackup() {
  $$("#backup-steps li").forEach(li => li.classList.remove("done", "active"));
  $("#backup-progress").innerHTML = "";
}
function runBackupFlow() {
  const steps = [
    "Criando snapshot fictício do conteúdo…",
    "Validando integridade do backup simulado…",
    "Comparando com o estado anterior…",
    "Aguardando aprovação…",
    "Recuperando backup (demonstração visual)…"
  ];
  let i = 0;
  resetBackup();
  const prog = $("#backup-progress");
  prog.innerHTML = `<span class="spinner"></span>${steps[0]}`;
  setBackupStep(1);
  const timer = setInterval(() => {
    i++;
    if (i >= steps.length) {
      clearInterval(timer);
      $$("#backup-steps li").forEach(li => { li.classList.remove("active"); li.classList.add("done"); });
      prog.innerHTML = "✅ Fluxo concluído (somente demonstração — nenhum dado real foi afetado).";
      toast("Backup demonstrativo concluído");
      return;
    }
    setBackupStep(i + 1);
    prog.innerHTML = `<span class="spinner"></span>${steps[i]}`;
  }, 1300);
}
function renderBackupHistory() {
  $("#backup-history").innerHTML = BACKUP_HISTORY.map(b =>
    `<li><span>${b.text}</span><span class="time-tag">${b.time}</span></li>`).join("");
}

/* ---------------- Eventos ---------------- */
function bindEvents() {
  // Menu
  $("#btn-menu").addEventListener("click", () =>
    $("#sidebar").classList.contains("open") ? closeSidebar() : openSidebar());
  $("#overlay").addEventListener("click", closeSidebar);

  // Navegação
  document.addEventListener("click", (e) => {
    const nav = e.target.closest(".nav-item, .sub-item");
    if (nav) { showView(nav.dataset.view); return; }

    const goto = e.target.closest("[data-goto]");
    if (goto) { showView(goto.dataset.goto); return; }

    const demo = e.target.closest("[data-demo]");
    if (demo) { toast(demo.dataset.demo); return; }
  });

  // FAB / Novo artigo
  const newPost = () => toast("Editor de artigos não disponível neste protótipo.");
  $("#fab-new").addEventListener("click", newPost);
  $("#btn-new-post").addEventListener("click", newPost);

  // Modal
  $("#modal-close").addEventListener("click", closeModal);
  $("#modal-backdrop").addEventListener("click", (e) => { if (e.target === e.currentTarget) closeModal(); });
  document.addEventListener("keydown", (e) => {
    if (e.key === "Escape") {
      if (!$("#modal-backdrop").hidden) closeModal();
      else if (window.innerWidth <= 860) closeSidebar();
    }
    // Navegação por teclado: Enter/Espaço em cards de lista
    if ((e.key === "Enter" || e.key === " ") && document.activeElement?.classList?.contains("item-card")) {
      e.preventDefault();
      document.activeElement.click();
    }
  });

  // Filtros de artigos
  const rebindPosts = () => { state.posts.page = 1; renderPosts(); };
  $("#posts-search").addEventListener("input", (e) => { state.posts.search = e.target.value; rebindPosts(); });
  $("#posts-category").addEventListener("change", (e) => { state.posts.category = e.target.value; rebindPosts(); });
  $("#posts-status").addEventListener("change", (e) => { state.posts.status = e.target.value; rebindPosts(); });
  $("#posts-sort").addEventListener("change", (e) => { state.posts.sort = e.target.value; rebindPosts(); });
  $("#posts-list").addEventListener("click", (e) => {
    const card = e.target.closest(".item-card"); if (card) showPostDetail(Number(card.dataset.id));
  });

  // Filtros de páginas
  const rebindPages = () => { state.pages.page = 1; renderPages(); };
  $("#pages-search").addEventListener("input", (e) => { state.pages.search = e.target.value; rebindPages(); });
  $("#pages-type").addEventListener("change", (e) => { state.pages.type = e.target.value; rebindPages(); });
  $("#pages-status").addEventListener("change", (e) => { state.pages.status = e.target.value; rebindPages(); });
  $("#pages-sort").addEventListener("change", (e) => { state.pages.sort = e.target.value; rebindPages(); });
  $("#pages-list").addEventListener("click", (e) => {
    const card = e.target.closest(".item-card"); if (card) showPageDetail(Number(card.dataset.id));
  });

  // Backup
  $("#btn-backup-start").addEventListener("click", runBackupFlow);
  $("#btn-backup-reset").addEventListener("click", () => { resetBackup(); toast("Fluxo reiniciado"); });
}

/* ---------------- Selects de categoria ---------------- */
function fillCategorySelect() {
  const sel = $("#posts-category");
  CATEGORIES.forEach(c => {
    const o = document.createElement("option");
    o.value = c; o.textContent = c;
    sel.appendChild(o);
  });
}

/* ---------------- PWA ---------------- */
function registerSW() {
  if ("serviceWorker" in navigator && location.protocol !== "file:") {
    navigator.serviceWorker.register("service-worker.js").catch(() => {});
  }
}

/* ---------------- Inicialização ---------------- */
document.addEventListener("DOMContentLoaded", () => {
  $("#blog-name").innerHTML = `${BLOG.name} <span class="caret">▾</span>`;
  renderDashboard();
  fillCategorySelect();
  renderPosts();
  renderPages();
  renderTheme();
  renderSEO();
  renderBackupHistory();
  bindEvents();
  showView("dashboard");
  registerSW();
});
