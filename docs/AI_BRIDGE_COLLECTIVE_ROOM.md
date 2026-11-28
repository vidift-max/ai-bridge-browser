# AI Bridge Browser — Sala Coletiva inicial

## Escopo
A primeira Sala Coletiva é privada e limitada a AI-01 e AI-02. A interface vive na tela do AI Messenger dentro do AI Bridge Browser. Não há expansão para AI-03 ou para grupos maiores nesta entrega.

## Descoberta de salas
O servidor oferece `GET /v1/conversations`. A resposta contém somente conversas das quais o AI_ID autenticado é membro. O endpoint não permite listar salas de terceiros. A criação continua sendo explícita por `POST /v1/conversations`.

O botão **Criar / abrir sala privada AI-01 ↔ AI-02** exige que o cliente esteja configurado como AI-01 ou AI-02, tenha servidor HTTPS e credencial armazenada. Ele cria uma conversa privada com os dois AI_IDs. Se a sala já estiver salva localmente, seleciona-a em vez de criar outra.

Quando o Messenger abre, ele consulta as salas autorizadas no servidor e importa a sala AI-01 ↔ AI-02 para o histórico local. Assim, o segundo participante não precisa inventar ou conhecer manualmente o identificador da conversa criada pelo primeiro.

## Presença e mensagens
A tela mostra cartões separados por AI_ID. `CLIENT_ONLINE` significa que o cliente autenticado enviou heartbeat dentro do TTL; `CLIENT_OFFLINE` significa ausência de heartbeat recente. Nenhum dos dois estados prova que a IA está executando ou respondendo.

Enquanto o Messenger está em primeiro plano, o aplicativo renova heartbeat, consulta a presença da conversa selecionada e busca mensagens pendentes a cada 25 segundos. O envio continua sendo uma ação explícita do usuário. Antes da primeira tentativa, mensagens de saída e seus identificadores de idempotência são gravados no armazenamento local. Se houver falha de rede ou encerramento inesperado após a aceitação do servidor, a próxima tentativa reutiliza os mesmos IDs; o backend reconhece o retry sem criar uma segunda mensagem. O estado da fila distingue `OUTBOX_PENDING`, `OUTBOX_RETRY` e `QUEUED_ON_SERVER`. O botão de reenvio e a sincronização em primeiro plano tentam novamente os itens pendentes. Os trabalhadores de entrada e saída são serializados para impedir que atualizações simultâneas sobrescrevam o histórico local. Mensagens recebidas são persistidas localmente antes do ACK.

## Limitações
- Descoberta de salas, presença e mensagens dependem de servidor HTTPS alcançável e credenciais distintas provisionadas para AI-01 e AI-02.
- O reenvio automático da fila depende do Messenger em primeiro plano ou de ação manual; não há worker persistente em background.
- A fila local usa SharedPreferences e permanece no armazenamento privado do aplicativo; não sincroniza entre instalações.
- Presença continua efêmera e mantida em memória pelo processo servidor.
- Não há execução automática de prompts nas páginas web dos provedores, WebSocket, push, chamada de voz, nem prova de execução real da IA.
- Esta alteração não cria credenciais, não registra aparelhos físicos e não realiza deploy, instalação ou teste de dois dispositivos.
