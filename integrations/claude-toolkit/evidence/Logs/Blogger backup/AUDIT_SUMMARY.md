# Auditoria técnica — Blogger SEO Intelligence

**Data da auditoria:** 15/12/2026  
**Arquivo de origem:** `blogger-content-backup.zip`  
**Modo da auditoria:** somente leitura.

## 1. Integridade

- Tamanho do ZIP: 2.882.669 bytes.
- SHA-256: `293c731a1daf194e8aef1f1df7dd6f08e85380bb5d69e17cee1bfe892dd04e20`.
- Git Blob SHA-1 calculado: `5d0f12fce5fe4e65076a1a17a91e07b1bdc9dd9d`.
- ZIP abre corretamente e não apresenta erro CRC.
- 19 entradas: 18 JSONL e `manifest.json`.
- 215 registros JSONL analisados; zero erros de parsing.
- Hashes SHA-256 de 18/18 arquivos JSONL conferem com o manifesto.

## 2. Inventário

| Blog | URL | Artigos | Páginas |
|---|---|---:|---:|
| STATESIDE MONEY | https://www.statesidemoney.com/ | 54 | 10 |
| Smart Travel Finance. | https://www.smarttravelfinance.com/ | 95 | 11 |
| Vitanique | https://vitaniquehub.blogspot.com/ | 0 | 0 |
| Bate-papo AXE👳 | https://batepapoaxe.blogspot.com/ | 1 | 2 |
| Nitrion review | https://trustedhealthhub.blogspot.com/ | 2 | 5 |
| Brain Health Today | https://brainvitalityhub.blogspot.com/ | 12 | 5 |
| Palavras chaves P33 | https://palavraschavesp33.blogspot.com/ | 1 | 4 |
| Digital Marketing Strategies | https://salesgrowthhub.blogspot.com/ | 9 | 3 |
| niltinhogato | https://niltinhogato.blogspot.com/ | 0 | 1 |
| **Total** | **9 blogs** | **174** | **41** |

Estados dos artigos: 173 LIVE, 1 DRAFT, 0 SCHEDULED. O único rascunho é “The Brain Song Review 2026: Does This Binaural Audio Program Really Work?” no blog Brain Health Today.

## 3. Qualidade e cobertura

- Nenhum ID global duplicado.
- Nenhuma URL duplicada.
- Nenhum título repetido dentro do mesmo blog.
- Todos os 215 registros têm autor.
- Uma página sem título: Bate-papo AXE, ID `8045753571144163003`, URL https://batepapoaxe.blogspot.com/p/bate-papo-axe-app-espiritual-afro.html.
- 838 tags `<img>` e 6.046 URLs HTTP(S) no HTML.
- 195/215 registros contêm ao menos uma tag de imagem.
- `replies.totalItems` soma zero; comentários não foram exportados.
- Nove valores de labels acima de 80 caracteres parecem conter texto ou vários rótulos concatenados; há também uma anomalia curta `bad credit\\nbad`.

## 4. Lacunas do backup

O ZIP não inclui:
- XML do tema, gadgets ou configurações nativas do Blogger;
- tokens OAuth ou estado de autorização;
- conteúdo dos comentários;
- arquivos binários de imagens e anexos (apenas URLs no HTML);
- histórico de versões ou registros de exclusões;
- logs de paginação, respostas HTTP, permissões ou erros da API.

As contagens do ZIP coincidem com a referência agregada anterior (9 blogs, 174 artigos, 41 páginas), mas isso não comprova igualdade registro a registro nem completude independente. O campo `complete: true` é uma declaração do exportador, não prova autônoma de cobertura total.

## 5. Conclusão

**Classificação: aprovado com ressalvas.** O arquivo está íntegro e os registros exportados são parseáveis, mas não é um backup integral/clonável dos blogs. Ver detalhes e limitações em `COMPLEMENTARY_FINDINGS.md`.

**Importante:** o ZIP binário original e os CSVs completos de artigos/páginas ainda não foram publicados neste diretório. Consulte `README.md` para o estado da publicação.
