# Missão 481–490 — Identidade, assinatura e compatibilidade de atualização

**Data da auditoria:** 2026-12-01  
**Repositório:** `vidift-max/ai-bridge-browser`  
**PR:** #268 — OPEN, Draft, unmerged  
**Branch:** `feat/tablet-local-control-foundation`  
**HEAD auditado:** `b674c063c5e160b3e7e797e471a3fd57966278f3`  
**HEAD de referência recebido:** `9e10374b3d67c7a2b2f04846a2da5bfb36f100aa` (não é mais o HEAD atual)

## Decisão executiva

**BLOCKED — NÃO LIBERAR APK PARA INSTALAÇÃO.**

Não há evidência local do package ID, versionCode e certificado do AI Phone instalado no tablet. Além disso, os artefatos de CI examinados são debug builds assinados por certificados diferentes entre execuções. O projeto não contém configuração de assinatura release estável nem release publicado.

Nenhum APK foi instalado. Nenhum dado real foi alterado. Nenhuma chave foi criada ou modificada.

## Rodada 1 — Identidade do aplicativo

**PASS parcial / BLOCKED para o dispositivo físico.**

Evidências do módulo `app` no HEAD auditado:

- `app/build.gradle.kts`: `applicationId = com.vidiftmax.aibridgebrowser`.
- `app/src/main/AndroidManifest.xml`: rótulo `AI Bridge Browser`; `.MainActivity` é a atividade LAUNCHER; `.HomeActivity` permanece declarada como `exported=false`.
- `MainActivity` contém o navegador e não possui referência a `HomeActivity` no código examinado.
- `HomeActivity` contém a tela AI-PHONE e um botão para abrir o navegador.
- O histórico confirma que o mesmo applicationId já teve o rótulo `AI-PHONE` e `HomeActivity` como launcher (commit `42bc95405cf53223506df71d9db82b601b01fd69`). Depois, o rótulo foi alterado para `AI Bridge Browser` (commit `8df14607bf39f3bdfdf334f3cb64bf528248c685`) e o launcher foi alterado para `MainActivity` (commit `dabfa51d533951bbcfa1dda0a3bf3f023654b52b`).
- O módulo `tablet-remote-control` é um aplicativo distinto, com `applicationId = com.vidiftmax.tabletremotecontrol`.

Conclusão: há histórico de um pacote Android único contendo a tela AI-PHONE e o navegador, mas o launcher atual abre diretamente o navegador. Não foi possível comprovar qual pacote está instalado no tablet.

## Rodada 2 — Auditoria de APK e assinatura

**NO-GO para atualização.**

### APK atual do AI Bridge Browser

Workflow Android Build #2693, run `46543275545`, HEAD `b674c063c5e160b3e7e797e471a3fd57966278f3`.

- Artifact ID: `15437795726`
- ZIP SHA-256: `604a0f4ad63c2c7322d5cc7cb52cd865ee9f8e99f65784e386e84d94ec78180c`
- APK SHA-256: `cbc921d2e1aa8f56d227fbc09316490ac1822bf7042962b9552285c78c1dfa16`
- Package ID: `com.vidiftmax.aibridgebrowser`
- Version Code: `1`
- Version Name: `0.1.0`
- Min SDK: `29` (Android 10)
- Target SDK: `35`
- ABI encontrados no APK: `arm64-v8a`, `armeabi-v7a`, `x86`, `x86_64`
- Assinatura: certificado debug autoassinado, subject `CN=Android Debug, O=Android, C=US`
- Certificado SHA-256: `62:3C:2F:4C:50:C7:D4:0F:B5:1B:39:75:AD:6E:27:2A:A7:B4:27:FF:A1:F3:5D:91:7B:21:EB:9D:60:83:35:8A`

### APK anterior do AI Bridge Browser

- Artifact ID: `15431024383`
- ZIP SHA-256: `3b35b638f66091627e173a5bd96d7338d1b874cfad261a2860d378a465e5b094`
- APK SHA-256: `d80551f7c2d1d8dccb5e0706623ef1a73b5e74400ea82025f5d41cc9cb8ca10a`
- Package ID e versão declarados pela mesma configuração: `com.vidiftmax.aibridgebrowser`, Version Code `1`, Version Name `0.1.0`
- Certificado SHA-256: `A6:59:B2:1C:2A:1E:A0:D6:4C:B8:AA:5F:76:4C:4A:10:0B:E5:AB:D0:A1:23:E4:C3:B1:C5:58:BD:67:6B:5C:14`

Os fingerprints dos dois APKs debug são diferentes. Isso comprova que não há uma chave debug estável entre essas execuções do CI. O APK atual não pode ser tratado como atualização compatível com o APK anterior nem com o aplicativo instalado.

### Tablet Remote Control standalone

- Package ID: `com.vidiftmax.tabletremotecontrol`
- Version Code: `1`
- Version Name: `0.1.0`
- Min SDK: `29`
- Target SDK: `35`
- ABI filters declarados: `arm64-v8a`, `armeabi-v7a`

Esse pacote é independente e não deve ser usado para atualizar o AI Phone/AI Bridge Browser.

## Rodada 3 — Compatibilidade de pacote

**BLOCKED.**

O package ID do APK produzido pelo módulo `app` é conhecido. O package ID instalado no tablet não está documentado com valor verificável. Não presumir igualdade.

## Rodada 4 — Estratégia de assinatura

**NO-GO.**

- Workflow `.github/workflows/android-build.yml` executa `assembleDebug` para ambos os módulos.
- Não há `signingConfig` release no `app/build.gradle.kts`.
- Não há keystore de release configurado no projeto.
- A lista de GitHub Releases está vazia.
- Dois certificados debug de CI foram extraídos e comparados; são diferentes.

Estratégia recomendada: identificar primeiro o certificado do app instalado. Se a chave correspondente estiver disponível ao proprietário, mantê-la fora do repositório e configurar um fluxo release protegido, com segredos apenas em ambiente autorizado. Se a chave original não existir ou não estiver disponível, não trocar a assinatura nem prometer upgrade in-place; apresentar opções ao proprietário antes de qualquer decisão.

## Rodada 5 — Preservação de dados

**BLOCKED para garantia física; auditoria estática parcial concluída.**

Evidências no código:

- Browser SharedPreferences: `ai_bridge_tabs_v1`.
- Configuração do registro AI-PHONE: `ai_phone_registry_config_v1`.
- Preferências de convite AI-PHONE: `ai_phone_invitation_v1`.
- Credencial: preferências `ai_phone_registry_secure_v1`, ciphertext AES-GCM e IV.
- Alias Android Keystore: `ai_phone_registry_token_key_v1`.
- Manifest do módulo `app`: `android:allowBackup=false`.
- Não foi identificada dependência Room/SQLite no `app/build.gradle.kts` nem uso explícito de SQLiteOpenHelper na inspeção dos arquivos centrais.
- O navegador usa WebView; dados de WebView permanecem associados ao armazenamento privado do pacote.

Uma atualização Android in-place com o mesmo package ID e assinatura compatível normalmente preserva o diretório privado e o Keystore. Isso não foi testado neste projeto. Desinstalação, troca de package ID ou assinatura incompatível podem impedir a atualização e causar perda/inacessibilidade de dados; não executar essas ações.

## Rodada 6 — Arquitetura

**PASS parcial.**

- `app`: pacote `com.vidiftmax.aibridgebrowser`, com MainActivity de navegador e HomeActivity AI-PHONE no mesmo módulo.
- `tablet-remote-control`: pacote independente `com.vidiftmax.tabletremotecontrol`.
- O histórico documenta a mudança da tela inicial AI-PHONE para o navegador. A intenção atual de UX precisa ser confirmada antes de alterar launcher ou rótulo.
- Nenhuma alteração arquitetural foi feita nesta missão.

## Rodada 7 — Correções

**BLOCKED — nenhuma correção de identidade/assinatura segura pode ser aplicada sem evidência do pacote e certificado instalados.**

Não alterar applicationId, signing key, launcher, versionCode ou dados sem confirmar o alvo. Nenhum arquivo de aplicação foi modificado.

## Rodada 8 — Testes de atualização

**BLOCKED.**

- CI Android Build #2693: SUCCESS.
- CI executou `gradle :app:testDebugUnitTest :tablet-remote-control:testDebugUnitTest`, `:app:assembleDebug` e `:tablet-remote-control:assembleDebug`.
- Não existe teste de upgrade assinado sobre versão anterior, nem validação de certificado estável, nem teste físico.
- CI verde comprova testes unitários e build debug, não atualização in-place nem preservação de dados do usuário.

## Rodada 9 — Geração de APK

**NO-GO.**

O artefato debug foi inspecionado para auditoria, mas não é liberado como atualização. Não foi gerado APK release.

## Rodada 10 — Estado final

- PR #268: OPEN, Draft, unmerged.
- HEAD atual no momento da auditoria: `b674c063c5e160b3e7e797e471a3fd57966278f3`.
- O HEAD recebido originalmente (`9e10374...`) está desatualizado.
- Workflows no HEAD atual: Android Build #2693 SUCCESS; Cloudflare Worker Typecheck #247 SUCCESS; Remote Control Relay Validation #318 SUCCESS.
- Nenhum arquivo de aplicação foi alterado nesta missão; nenhum commit de correção foi criado.
- Nenhuma instalação, desinstalação, migração destrutiva, alteração de permissões, deploy ou merge ocorreu.
- Nenhum segredo ou chave foi criado, lido ou publicado.

## Única evidência local necessária para avançar

No App Manager, abrir os detalhes do **AI Phone instalado** e fornecer:

1. Package Name / applicationId.
2. Version Code (ou versão instalada, se for o único campo exibido).
3. SHA-256 do certificado de assinatura.

Pode enviar uma captura dessas telas, ocultando qualquer dado sensível. Não enviar senhas, tokens ou arquivos de keystore.

Com esses três valores será possível comparar a instalação real com os artefatos. Até lá, não instalar nenhum APK.
