# Blogger backup — auditoria e evidências

Este diretório reúne os relatórios e tabelas derivados do backup Blogger analisado em 15/12/2026.

## Conteúdo publicado neste diretório
- `AUDIT_SUMMARY.md` — resumo técnico, integridade, inventário e limitações.
- `COMPLEMENTARY_FINDINGS.md` — investigação de Vitanique, niltinhogato, página sem título e labels.
- `blogs.csv` — inventário dos nove blogs e contagens.
- `divergencias.csv` — achados e lacunas da auditoria.
- `nove-registros-rotulos.csv` — nove valores de labels acima de 80 caracteres.

## Limitação importante
O backup original `blogger-content-backup.zip` e os CSVs extensos de todos os artigos e páginas **ainda não foram carregados neste repositório**. A conexão GitHub disponível nesta execução permite criar arquivos de texto, mas não transferir os binários locais do ZIP nem arquivos grandes diretamente do ambiente de trabalho. Portanto, este diretório ainda não é uma cópia integral do backup.

## Resultado geral
- 9 blogs
- 174 artigos
- 41 páginas
- 18 arquivos JSONL + 1 manifest no ZIP original
- 173 artigos LIVE, 1 DRAFT, 0 SCHEDULED
- 0 erros de parsing JSONL
- 18/18 hashes internos conferem com o manifesto

O repositório é público; qualquer pessoa com o link pode ler os arquivos publicados aqui.
