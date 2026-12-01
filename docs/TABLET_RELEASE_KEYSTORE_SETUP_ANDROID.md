# Configuração segura da chave de lançamento pelo Android

Este procedimento é preparado para ser executado no próprio tablet, sem PC. **Não crie uma chave antes de verificar se o pacote `com.vidiftmax.tabletremotecontrol` já está instalado e qual certificado o assina.** Uma nova chave não consegue atualizar um aplicativo assinado por outro certificado.

## 1. Verificação obrigatória antes de gerar

No tablet, use um gerenciador de aplicativos que mostre os detalhes de assinatura para verificar:

- Package: `com.vidiftmax.tabletremotecontrol`
- VersionName e VersionCode
- SHA-256 do certificado de assinatura

Se esse pacote não estiver instalado, registre isso. Se estiver instalado, guarde o fingerprint. Não desinstale, não limpe dados e não tente instalar APK com certificado diferente.

Os APKs debug do CI são assinados com chaves temporárias de runner. Os certificados mudaram entre os artefatos #2723 e #9591; esses APKs debug não são uma identidade de atualização estável.

## 2. Gerar uma única chave, somente se for seguro prosseguir

Uma opção gratuita no Android é usar Termux e OpenJDK, sem enviar a chave a sites de terceiros:

1. Instale Termux de uma fonte oficial e abra o terminal.
2. Instale as ferramentas:
   `pkg update && pkg install openjdk-21 coreutils gnupg`
3. Crie uma pasta privada:
   `mkdir -p ~/tablet-release && cd ~/tablet-release`
4. Gere uma única chave JKS:
   `keytool -genkeypair -v -keystore tablet-remote-control-release.jks -storetype JKS -alias tabletremote -keyalg RSA -keysize 4096 -validity 10000 -dname "CN=Tablet Remote Control"`
5. Digite as senhas diretamente nos prompts do keytool. Não as inclua no comando, em arquivos de texto simples ou no ChatGPT.
6. Registre o fingerprint público:
   `keytool -list -v -keystore tablet-remote-control-release.jks -alias tabletremote`
7. Faça backup criptografado:
   `gpg -c --cipher-algo AES256 tablet-remote-control-release.jks`
8. Guarde o arquivo `.gpg` e a senha de backup em locais seguros, separados. Mantenha também uma cópia de recuperação controlada pelo proprietário.

Não gere outra chave em builds futuros. Perder o keystore significa perder a capacidade de atualizar o mesmo pacote com essa identidade.

## 3. Configurar GitHub Actions sem revelar segredos

No GitHub, abra o repositório `vidift-max/ai-bridge-browser` e navegue para:

**Settings → Secrets and variables → Actions**

Crie estes Repository Secrets:

- `TABLET_RELEASE_KEYSTORE_BASE64` — conteúdo Base64 do arquivo JKS original.
- `TABLET_RELEASE_STORE_PASSWORD` — senha do keystore.
- `TABLET_RELEASE_KEY_ALIAS` — `tabletremote`.
- `TABLET_RELEASE_KEY_PASSWORD` — senha da chave.

Para preparar Base64 no Termux:
`base64 -w 0 tablet-remote-control-release.jks`

Copie o resultado diretamente para o campo do secret no GitHub. Não cole o conteúdo aqui no chat, em issues, commits ou mensagens.

Crie também uma **Repository Variable** pública, não um secret:

- Nome: `TABLET_RELEASE_CERT_SHA256`
- Valor: fingerprint SHA-256 do certificado, normalizado para 64 caracteres hexadecimais, sem dois-pontos.

A variável pública permite ao workflow verificar que cada APK usa exatamente o certificado previamente conferido pelo proprietário.

## 4. Executar e interpretar o workflow

Somente depois de verificar a instalação existente, criar backup e configurar os valores, abra:

**Actions → Tablet Remote Control Release → Run workflow**

Resultados esperados:

- Sem os quatro secrets: somente auditoria release sem assinatura; não instalar.
- Com secrets e sem fingerprint público: APK assinado, mas marcado UNPINNED — somente inspeção, não instalar.
- Com secrets e fingerprint correspondente: artefato assinado com certificado fixado. Ainda é necessário comparar o certificado com o instalado, confirmar versionCode e realizar teste autorizado no tablet.
- Fingerprint divergente: workflow deve falhar e não disponibilizar um artefato como instalável.

O workflow não publica automaticamente uma release.

## 5. Limites de segurança

- Nunca envie keystore, Base64 ou senhas pelo chat.
- Nunca coloque keystore no Git.
- Nunca use serviços online para gerar ou converter chaves privadas.
- Não desative Play Protect nem force instalação.
- Não instale o APK se o certificado não corresponder ao instalado.
- Não conclua que uma assinatura válida garante aprovação do Play Protect.
