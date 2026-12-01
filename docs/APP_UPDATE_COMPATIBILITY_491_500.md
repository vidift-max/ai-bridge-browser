# Missão 491–500 — Identidade, assinatura e atualização segura

**Data da auditoria:** 2026-12-01  
**Repositório:** `vidift-max/ai-bridge-browser`  
**PR:** #268 — OPEN, Draft, unmerged  
**Branch:** `feat/tablet-local-control-foundation`  
**HEAD verificado:** `3c1bf72ae001283c42ea13234e53637b4ac54a97`

## Decisão executiva

**BLOCKED — NÃO LIBERAR APK PARA INSTALAÇÃO OU ATUALIZAÇÃO.**

O código e os workflows foram auditados. A identidade declarada pelo módulo Android `app` é conhecida, mas ainda não há prova do package name, versionCode e certificado do AI Phone instalado no tablet. O workflow atual produz somente APKs de debug. Não existe configuração de assinatura release estável nem release publicado. As duas assinaturas debug comparadas na auditoria anterior são diferentes.

Nenhum APK foi instalado. Nenhuma chave foi criada, alterada ou exposta. Nenhum dado do tablet foi acessado ou modificado.

## Rodada 491 — Estado do repositório e CI

**PASS.**

- PR #268: OPEN, Draft, unmerged.
- Branch: `feat/tablet-local-control-foundation`.
- HEAD da branch e do PR: `3c1bf72ae001283c42ea13234e53637b4ac54a97`.
- Commit: `docs: record app update compatibility audit rounds 481-490`.
- Android Build #2694 — run `46547390995`, push: SUCCESS.
- Android Build #2695 — run `46547397614`, pull_request: SUCCESS.
- Remote Control Relay Validation #319 — run `46547397535`: SUCCESS.
- Cloudflare Worker Typecheck #248 — run `46547397523`: SUCCESS.

O job Android Build #2695 concluiu com sucesso os passos de setup JDK 17/Gradle 9.6.0, testes unitários `gradle :app:testDebugUnitTest :tablet-remote-control:testDebugUnitTest`, build dos dois APKs debug e upload dos artefatos. Isso comprova CI, não instalação nem atualização física.

## Rodada 492 — Identidade Android

**PASS para a configuração do repositório; BLOCKED para a identidade instalada.**

No arquivo `app/build.gradle.kts`:

- `applicationId = com.vidiftmax.aibridgebrowser`
- `namespace = com.vidiftmax.aibridgebrowser`
- `versionCode = 1`
- `versionName = 0.1.0`
- `minSdk = 29`
- `targetSdk = 35`
- `compileSdk = 37`
- Java source/target: 17.

No módulo independente `tablet-remote-control/build.gradle.kts`:

- `applicationId = com.vidiftmax.tabletremotecontrol`
- `namespace = com.vidiftmax.tabletremotecontrol`
- `versionCode = 1`
- `versionName = 0.1.0`
- `minSdk = 29`
- `targetSdk = 35`.

O Tablet Remote Control é um pacote separado e não pode ser usado como atualização do AI Phone/AI Bridge Browser.

O Manifest do módulo `app` declara o rótulo `AI Bridge Browser`, `allowBackup=false`, MainActivity como launcher e HomeActivity como atividade interna (`exported=false`). O package name efetivamente instalado no tablet permanece não verificado.

## Rodada 493 — Assinatura digital

**NO-GO para atualização.**

O workflow `.github/workflows/android-build.yml` executa `assembleDebug` para o módulo `app` e para `tablet-remote-control`. O arquivo `app/build.gradle.kts` não declara `signingConfig` de release nem configuração de keystore.

A auditoria anterior comparou dois APKs debug de execuções diferentes e encontrou fingerprints SHA-256 distintos:

- APK debug anterior: `A6:59:B2:1C:2A:1E:A0:D6:4C:B8:AA:5F:76:4C:4A:10:0B:E5:AB:D0:A1:23:E4:C3:B1:C5:58:BD:67:6B:5C:14`.
- APK debug seguinte: `62:3C:2F:4C:50:C7:D4:0F:B5:1B:39:75:AD:6E:27:2A:A7:B4:27:FF:A1:F3:5D:91:7B:21:EB:9D:60:83:35:8A`.

Esses certificados debug diferentes não formam uma identidade de assinatura estável para atualizações. O build verde atual continua sendo debug; não é prova de release assinado.

## Rodada 494 — Estratégia de release

**PASS para o desenho recomendado; BLOCKED para ativação.**

Estratégia segura recomendada:

1. Primeiro obter do App Manager os dados públicos da assinatura do aplicativo instalado.
2. Confirmar se o proprietário possui a chave privada correspondente, sem enviar a chave ao chat ou ao repositório.
3. Se a chave original estiver disponível, manter uma cópia de segurança offline sob controle do proprietário e configurar assinatura release em ambiente autorizado, sem versionar o keystore.
4. Injetar credenciais de assinatura somente em ambiente protegido e autorizado; nunca imprimir valores em logs.
5. Se a chave original não estiver disponível, não trocar assinatura nem prometer atualização in-place. Apresentar opções e riscos ao proprietário antes de qualquer ação.

Não gerar keystore, não alterar segredo de CI e não criar assinatura definitiva nesta missão.

## Rodada 495 — Compatibilidade de atualização

**NO-GO para liberar atualização; critérios documentados.**

Uma atualização in-place exige, no mínimo:

- Mesmo package/application ID instalado.
- Certificado de assinatura compatível com a instalação existente (ou uma rotação de chave explicitamente suportada e validada pelo Android, se aplicável).
- VersionCode aceito pelo Android como atualização.
- APK íntegro, proveniente de build/release verificável.
- Teste de atualização sobre uma instalação de origem compatível.

O módulo `app` ainda declara versionCode 1 e versionName 0.1.0. O package name e o certificado do AI Phone instalado não foram fornecidos. Portanto, não há base para aprovar um APK de atualização.

## Rodada 496 — Preservação de dados

**PASS parcial na auditoria estática; BLOCKED para garantia no dispositivo.**

Armazenamentos identificados no código:

- Browser tabs: SharedPreferences `ai_bridge_tabs_v1`.
- Configuração/integração AI Phone: `ai_phone_registry_config_v1`.
- Convites AI Phone: `ai_phone_invitation_v1`.
- Credencial do registro: `ai_phone_registry_secure_v1`, com AES/GCM e Android Keystore alias `ai_phone_registry_token_key_v1`.
- Evidência de sessão do Messenger: `bridge_session_evidence_v1`.
- WebView: dados associados ao armazenamento privado do pacote Android.

O Manifest do módulo `app` declara `android:allowBackup=false`. Não foi encontrada dependência Room/SQLite no Gradle do módulo nem uso de SQLiteOpenHelper nas fontes centrais verificadas nesta rodada.

Uma atualização in-place com package ID e assinatura compatíveis normalmente preserva o sandbox privado do aplicativo e permite o acesso à chave Android Keystore existente, mas isso não foi testado neste projeto/dispositivo. Desinstalação, mudança de package ID ou assinatura incompatível podem impedir atualização e causar perda/inacessibilidade de dados. Nenhuma dessas ações foi executada.

## Rodada 497 — Integração e launcher

**PASS na auditoria; nenhuma alteração recomendada sem confirmação do produto.**

- MainActivity implementa o navegador e não contém referência a HomeActivity.
- HomeActivity contém a tela AI-PHONE e um botão que abre MainActivity.
- O Manifest mantém HomeActivity como `exported=false` e declara MainActivity como launcher.
- Portanto, ao iniciar o pacote do módulo `app`, o Android abre diretamente o navegador; a tela HomeActivity não é a tela inicial atual.
- O módulo Tablet Remote Control possui Manifest e package ID próprios.

Isso é uma divergência de fluxo/experiência que merece decisão explícita do proprietário. Não foi alterado launcher, rótulo, package ID ou integração nesta missão.

## Rodada 498 — Testes automatizados

**PASS para a suíte CI existente; BLOCKED para teste de upgrade.**

O Android Build #2695 concluiu com sucesso os testes unitários de ambos os módulos e os builds debug. A árvore do projeto contém ampla suíte de testes unitários do módulo `app`, incluindo testes de estado do navegador, identidade AI Phone, configuração de registro e recuperação/checkpoint.

Não foi identificado teste automatizado de atualização in-place que compare certificados, instale uma versão anterior assinada e atualize para uma versão posterior assinada com a mesma chave. Também não há teste físico de preservação de dados ou Android Keystore após upgrade.

Não afirmar que os testes unitários provam compatibilidade de atualização.

## Rodada 499 — Auditoria final

**PASS.**

- A identidade de build do módulo `app` e do módulo Tablet Remote Control foi verificada separadamente.
- A configuração atual de workflow produz debug APKs, não release APKs.
- Não há configuração release signing nem GitHub Release publicado (consulta ao endpoint de releases retornou lista vazia).
- CI do HEAD de referência está verde nos quatro runs verificados.
- Não foi feita alteração de código de aplicação.
- Nenhuma chave, segredo, permissão, instalação, dado local, release, deploy ou merge foi alterado.

## Rodada 500 — Aprovação

**BLOCKED — atualização ainda não aprovada.**

### Evidência local necessária

No App Manager, abrir os detalhes do AI Phone instalado e fornecer somente:

1. Package Name / applicationId.
2. Version Code (ou versão instalada, caso seja o único campo exibido).
3. SHA-256 do certificado de assinatura.

Uma captura de tela dessas informações é suficiente. Não enviar senhas, tokens, keystore ou chave privada.

### Próxima missão recomendada

Após receber e comparar os três valores locais, planejar a primeira release assinada somente se houver caminho legítimo para manter a assinatura existente. Antes disso, continuar apenas com auditoria e testes que não alterem o dispositivo.

### Limites respeitados

Nenhum APK foi instalado; nenhum app foi desinstalado; nenhum dado foi limpo; nenhum identificador foi alterado; nenhuma chave foi criada/trocada; nenhum merge, deploy, reset ou force-push ocorreu; nenhum serviço pago foi ativado; nenhuma ação física no tablet foi alegada.


## Correção de contexto do produto — AI Phone integrado ao AI Bridge Browser

**Correção registrada após esclarecimento do proprietário.**

O AI Phone não deve ser tratado nesta auditoria como um aplicativo Android independente a ser localizado no App Manager. A experiência AI Phone agora está integrada ao aplicativo AI Bridge Browser, acessível pela tela **Configurações**. Portanto, a identidade Android que precisa ser comparada com o APK de atualização é a identidade do pacote instalado **AI Bridge Browser**, que contém a integração AI Phone.

Evidências verificadas no código da branch:

- `app/build.gradle.kts` define o pacote principal `com.vidiftmax.aibridgebrowser`.
- `AndroidManifest.xml` define o rótulo `AI Bridge Browser`, com `MainActivity` como launcher e `SettingsActivity` como tela interna.
- `MainActivity` abre `SettingsActivity` pelo menu "Configurações".
- `SettingsActivity` contém as seções de integração **AI PHONE** e **AI MESSENGER**, controles de habilitação, revalidação de identidade/conexão e configuração de credenciais.
- `AiPhoneCredentialVault` armazena o token cifrado AES/GCM em SharedPreferences, usando chave mantida no Android Keystore.
- `HomeActivity` permanece declarada como atividade interna e contém uma tela AI-PHONE anterior/alternativa, mas não é o launcher atual. A presença dessa classe não significa que exista um segundo pacote AI Phone instalado.
- `tablet-remote-control/build.gradle.kts` define o pacote separado `com.vidiftmax.tabletremotecontrol`. Esse aplicativo independente é o Tablet Remote Control e não é o AI Phone integrado.

### Correção da evidência local solicitada

A solicitação anterior para abrir no App Manager um aplicativo chamado "AI Phone" foi imprecisa e fica substituída por esta instrução:

No App Manager, abrir os detalhes do aplicativo **AI Bridge Browser** instalado e obter somente:

1. Package Name / applicationId.
2. Version Code ou versão instalada.
3. SHA-256 do certificado de assinatura.

O valor esperado no código-fonte para Package Name é `com.vidiftmax.aibridgebrowser`, mas ainda precisa ser confirmado contra o pacote realmente instalado. Não assumir que o instalado corresponde ao HEAD atual, pois o usuário ainda não instalou a atualização de APK anteriormente analisada.

Nenhuma alteração no código, pacote, launcher, assinatura ou instalação foi feita por esta correção. O resultado geral permanece **BLOCKED para atualização**, até comparar os dados públicos do AI Bridge Browser instalado com um release assinado e compatível.
