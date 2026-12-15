# Relatório complementar — Auditoria Blogger SEO Intelligence

**Escopo:** investigação somente leitura das três pendências e conferência dos nove registros de rótulos com valores acima de 80 caracteres identificados na auditoria principal.

## 1. Vitanique — zero artigos e zero páginas

- Blog: **Vitanique**
- Blogger Blog ID: `5569254329081002661`
- URL: https://vitaniquehub.blogspot.com/
- Arquivos no ZIP: `blogs/03-5569254329081002661/articles.jsonl` e `blogs/03-5569254329081002661/pages.jsonl`.
- Evidência direta: ambos têm **0 bytes**, zero linhas/objetos JSONL e SHA-256 `e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855` (hash de conteúdo vazio).
- `manifest.json`: `complete: true`, `articles: 0`, `pages: 0`.

**Conclusão:** o ZIP prova que a exportação não contém artigos nem páginas de Vitanique. Não prova a causa. O pacote não contém logs de chamadas, respostas HTTP, paginação, permissões, filtros ou erros da API para distinguir entre blog realmente vazio, acesso sem visibilidade de conteúdo ou omissão/falha na coleta. `complete: true` é apenas o estado declarado pelo exportador, não evidência independente de completude da API.

## 2. niltinhogato — zero artigos e uma página

- Blog: **niltinhogato**
- Blogger Blog ID: `1052525132568749811`
- URL: https://niltinhogato.blogspot.com/
- Arquivos: `blogs/09-1052525132568749811/articles.jsonl` (0 bytes; zero registros) e `blogs/09-1052525132568749811/pages.jsonl` (959 bytes; um registro).
- `manifest.json`: `complete: true`, `articles: 0`, `pages: 1`.
- Única página: **NOVINHAS**, ID `289055467160576574`, URL https://niltinhogato.blogspot.com/p/blog-page.html.
- Publicada em `2015-10-12T08:27:00-07:00`; atualizada em `2015-10-12T08:27:56-07:00`.
- O campo `content` contém somente um `META http-equiv="refresh"`, redirecionando para um permalink do Facebook.

**Conclusão:** o snapshot representa niltinhogato como sem posts e com uma única página antiga que funciona como redirecionamento. Isso explica os números presentes no ZIP, mas não demonstra se posts nunca existiram, foram removidos ou não foram retornados na coleta. Não há histórico de exclusões nem logs de API no pacote.

## 3. Página sem título

- Blog: **Bate-papo AXE👳**
- Blogger Blog ID: `4477222360229936579`
- Page ID: `8045753571144163003`
- URL: https://batepapoaxe.blogspot.com/p/bate-papo-axe-app-espiritual-afro.html
- Arquivo: `blogs/04-4477222360229936579/pages.jsonl`.
- Campo `title`: `null`; `published` e `updated`: `2026-07-09T17:24:31-07:00`.

A página sem título não pertence a Vitanique nem a niltinhogato. A página de niltinhogato tem o título `NOVINHAS`.

## 4. Conferência dos nove registros de rótulos

Critério reproduzido: um valor individual de `labels` com **mais de 80 caracteres**. O ZIP contém exatamente nove ocorrências que atendem a esse critério. Em cada caso, foi comparado `record.blog.id` com o ID presente no nome da pasta que contém o JSONL.

- Registros de artigos e páginas examinados: **215**.
- Atribuições de rótulos em arrays `labels`: **1258**.
- Registros com `labels: null`: **57**.
- Ocorrências de rótulos acima de 80 caracteres: **9**.
- Divergências entre `record.blog.id` e o ID da pasta: **0**.

| Blog | Blog ID | Tipo / ID do registro | Tamanho do valor | Valor (↵ representa quebra de linha) |
|---|---|---|---:|---|
| STATESIDE MONEY | `6363285585441237974` | blogger#post / `8602361086515028006` | 116 | Block lifted its 2026 gross profit outlook as Cash App grew 27%. See what the $764M DOJ agreement in principle means |
| STATESIDE MONEY | `6363285585441237974` | blogger#post / `8447328399342942880` | 91 | Social Security Benefits Increase 3.6% in 2027: Payment Dates and What Retirees Should Know |
| Nitrion review | `5568498778781777731` | blogger#post / `4643537323814532315` | 191 | Audifort ↵ Audifort Review ↵ Audifort 2026 ↵ Audifort Supplement ↵ Audifort Ingredients ↵ Audifort Benefits ↵ Audifort Does It Work ↵ Hearing Support Supplement ↵ Dietary Supplement Review ↵ Health Supplements |
| Nitrion review | `5568498778781777731` | blogger#post / `8120808086778404553` | 171 | ProDentim ↵ ProDentim Review ↵ Oral Probiotic ↵ Dental Health ↵ Healthy Gums ↵ Fresh Breath ↵ Oral Microbiome ↵ Teeth Support ↵ Probiotic Supplement ↵ Dental Supplement ↵ Gum Health ↵ Oral Care |
| Brain Health Today | `1739619239928603194` | blogger#post / `9154081445655567795` | 194 | ProDentim ↵ ProDentim Review ↵ Oral Health ↵ Oral Probiotics ↵ Healthy Teeth ↵ Healthy Gums ↵ Fresh Breath ↵ Dental Care ↵ Teeth Support ↵ Gum Health ↵ Oral Microbiome ↵ Teeth Whitening ↵ USA ↵ Florida ↵ Dietary Supplement |
| Brain Health Today | `1739619239928603194` | blogger#post / `8542863654680601039` | 171 | ProDentim ↵ ProDentim Review ↵ Oral Probiotic ↵ Dental Health ↵ Healthy Gums ↵ Fresh Breath ↵ Oral Microbiome ↵ Teeth Support ↵ Probiotic Supplement ↵ Dental Supplement ↵ Gum Health ↵ Oral Care |
| Brain Health Today | `1739619239928603194` | blogger#post / `4019686380144009043` | 182 | Crystal Vision ↵ Crystal Vision Review ↵ Eye Health ↵ Vision Support ↵ Vision Supplement ↵ Natural Supplements ↵ Eye Care ↵ Healthy Vision ↵ Macular Health ↵ Supplement Review ↵ ClickBank ↵ Product Review |
| Brain Health Today | `1739619239928603194` | blogger#post / `7051858414935743902` | 191 | Audifort ↵ Audifort Review ↵ Audifort 2026 ↵ Audifort Supplement ↵ Audifort Ingredients ↵ Audifort Benefits ↵ Audifort Does It Work ↵ Hearing Support Supplement ↵ Dietary Supplement Review ↵ Health Supplements |
| Brain Health Today | `1739619239928603194` | blogger#post / `3064062284828532440` | 166 | citrusburn ↵ citrusburn review ↵ citrusburn supplement ↵ metabolism support ↵ natural supplement ↵ weight management ↵ energy support ↵ health supplements ↵ dietary supplement review |

### Resultado

**Os nove registros estão associados ao blog correto no ZIP.** Em todos os nove casos, o `blog.id` do objeto coincide com o ID do blog no caminho `blogs/NN-<blog_id>/`. A mesma validação foi executada em todos os 215 registros exportados (174 artigos + 41 páginas): **zero divergências de associação**.

Isso valida a associação estrutural, não a qualidade semântica dos rótulos. Os valores longos são strings únicas; em vários casos contêm uma sequência de termos separados por quebras de linha, em vez de elementos individuais do array `labels`.

**Anomalia adicional fora dos nove:** foi encontrado um valor curto com quebra de linha (`bad credit ↵ bad`, 14 caracteres), no artigo ID `6602425620014742327` do blog Smart Travel Finance. Ele não entra no grupo de nove porque não ultrapassa 80 caracteres, mas merece revisão de normalização.

## 5. Parecer final

1. **Vitanique:** zero artigos e zero páginas estão comprovados no snapshot; a causa raiz não é determinável com os dados contidos no ZIP.
2. **niltinhogato:** zero posts e uma página NOVINHAS com redirecionamento ao Facebook estão comprovados; a razão histórica para a ausência de posts não é demonstrada.
3. **Página sem título:** Bate-papo AXE👳, ID `8045753571144163003`, URL informada na seção 3.
4. **Rótulos:** os nove registros acima de 80 caracteres estão associados corretamente aos blogs; não foi detectada troca de blog. Há, porém, valores de rótulo concatenados em strings e uma anomalia curta adicional.

**Somente leitura:** nenhum arquivo de origem, blog, API, banco de dados ou serviço foi alterado.

**Fonte primária:** `blogger-content-backup.zip`, em especial `manifest.json` e os JSONL citados acima.
