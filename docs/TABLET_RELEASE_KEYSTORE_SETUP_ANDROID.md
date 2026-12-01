# Configuração segura da chave de lançamento pelo Android

Este procedimento é preparado para ser executado no próprio tablet, sem PC.

## Estado confirmado do proprietário

O proprietário confirmou que o pacote `com.vidiftmax.tabletremotecontrol` **ainda não está instalado** no tablet. Portanto, não há certificado de instalação anterior desse pacote a preservar para a primeira instalação.

Isso não altera a regra de compatibilidade do AI Bridge Browser: seu package, dados e certificado existentes devem permanecer intactos. O Tablet Remote Control é um pacote separado.

## 1. Criar a primeira identidade de lançamento

Antes de gerar a chave, confirme novamente no próprio tablet que o pacote `com.vidiftmax.tabletremotecontrol` continua ausente. Não é necessário procurar um certificado anterior para esse pacote enquanto ele não estiver instalado.

Use Termux e OpenJDK localmente, sem enviar a chave a sites de terceiros:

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

## 2. Configurar GitHub Actions sem revelar segredos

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

## 3. Executar e interpretar o workflow

Somente depois de criar e verificar o backup e configurar os valores, abra:

**Actions → Tablet Remote Control Release → Run workflow**

Resultados esperados:

- Sem os quatro secrets: somente auditoria release sem assinatura; não instalar.
- Com secrets e sem fingerprint público: APK assinado, mas marcado UNPINNED — somente inspeção, não instalar.
- Com secrets e fingerprint correspondente: artefato assinado com certificado fixado. Ainda é necessário confirmar package, versionCode e realizar teste autorizado no tablet.
- Fingerprint divergente: workflow deve falhar e não disponibilizar um artefato como instalável.

O workflow não publica automaticamente uma release.

## 4. Verificação depois da primeira instalação

Depois da primeira instalação autorizada, registre o package, versionName, versionCode e fingerprint do certificado instalado. Em qualquer atualização futura, compare o fingerprint do APK novo com o certificado instalado antes de tentar atualizar.

Nunca desinstale nem limpe dados para contornar incompatibilidade de assinatura.

## 5. Limites de segurança

- Nunca envie keystore, Base64 ou senhas pelo chat.
- Nunca coloque keystore no Git.
- Nunca use serviços online para gerar ou converter chaves privadas.
- Não desative Play Protect nem force instalação.
- Não instale o APK se o certificado não corresponder à identidade fixada pelo proprietário.
- Uma assinatura válida não garante aprovação do Play Protect.
