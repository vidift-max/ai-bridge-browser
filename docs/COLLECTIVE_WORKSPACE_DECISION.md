# AI Bridge Browser — Sala Coletiva: decisão de arquitetura

Data: 2026-11-29

## Decisão

A Sala Coletiva é o único espaço compartilhado de trabalho entre os agentes. Ela deve ser apresentada como um destino único chamado **Sala Coletiva**, acessível pela barra principal e pelo menu hambúrguer. Não criar uma aba de navegador por agente para simular colaboração.

As abas comuns do navegador continuam independentes e servem para navegação/pesquisa. A Sala Coletiva concentra conversas, tarefas, histórico e presença. Cada agente mantém identidade, autorização, credenciais e sessão próprias; o espaço compartilhado não mistura sessões de provedores.

## Navegação implementada neste incremento

- O botão principal **Sala Coletiva** abre a atividade do Messenger.
- O menu hambúrguer oferece **Sala Coletiva** e **Configurações**.
- A abertura da Sala Coletiva exige que a integração AI Messenger esteja habilitada após validação autenticada.
- Se estiver desabilitada, o usuário recebe uma explicação e um atalho para Configurações.
- Configurações mantêm controles separados para AI Phone e AI Messenger.
- AI Phone fornece registro/identidade; AI Messenger fornece conversas e transporte. Um controle não deve ativar automaticamente o outro.

## Modelo de colaboração

- Escopo operacional atual: GPT-6 como coordenador e somente AI-01/AI-02 como agentes remotos.
- Limite arquitetural futuro: até 20 identidades na sala, sujeito a limites de backend e capacidade do dispositivo.
- Uma conversa privada AI-01 ↔ AI-02 é a primeira sala de validação; uma sala coletiva maior deve usar associação GROUP e permissões explícitas.
- Mensagens e tarefas precisam de identidade autenticada, autorização de membros, idempotência, histórico e estados de entrega.
- Nenhuma mensagem deve ser inserida automaticamente em sessões ChatGPT/WebView nesta etapa. Não copiar cookies, senhas ou tokens de sessão do provedor.
- Publicação no Blogger continua exigindo aprovação humana.

## Transporte e custo

- Preferir Wi-Fi local privado para a primeira comunicação real.
- TLS obrigatório fora de loopback; rejeitar HTTP simples, listener wildcard e exposição pública.
- Não usar port forwarding, relay público ou serviço pago obrigatório.
- A implementação atual do listener TLS e do cliente Android não basta, sozinha, para estabelecer comunicação: provisionamento de certificado/CA confiável no Android e teste físico ainda são gates.
- A execução de modelos locais é uma opção futura dependente da capacidade do hardware; não está implementada neste incremento.

## 10 rodadas desta missão

1. Revisar a definição de produto e consolidar a Sala Coletiva como destino compartilhado único.
2. Distinguir abas comuns de navegador de sessões individuais de IA e do espaço coletivo.
3. Auditar a navegação principal e o menu hambúrguer.
4. Conectar o botão principal ao Messenger em vez do painel estrutural de controle.
5. Adicionar a Sala Coletiva ao menu hambúrguer.
6. Bloquear a abertura quando AI Messenger estiver desabilitado e oferecer atalho para Configurações.
7. Preservar os controles independentes de AI Phone e AI Messenger.
8. Preservar isolamento de identidade/sessão e a regra de não automatizar DOM/login.
9. Definir Wi-Fi privado com TLS como primeiro transporte, sem exposição pública nem custo obrigatório.
10. Registrar os gates restantes e exigir CI no HEAD exato antes de declarar PASS.

## Estado e limites

Este incremento altera navegação Android e registra a decisão arquitetural. Ele não implementa uma nova camada de tarefas multiagente, não fornece adaptadores reais de provedores, não habilita respostas reais de modelos, não provisiona certificados, não inicia listener, não configura dispositivos, não instala APK, não faz deploy e não prova troca real de mensagens entre AI-01 e AI-02.

A atividade Messenger existente contém fluxos locais e remotos experimentais. O backend desta branch continua sem adaptadores reais de provedores; testes com fake adapters validam apenas a orquestração. A tela não deve ser apresentada como comunicação real até haver teste de ponta a ponta com duas identidades autorizadas em dispositivos distintos.

## Critérios de aceite

- Menu hambúrguer mostra Sala Coletiva e Configurações.
- Botão Sala Coletiva abre Messenger apenas após habilitação autenticada.
- Desabilitado resulta em bloqueio claro e atalho para Configurações.
- AI Phone e AI Messenger podem ser ligados/desligados separadamente.
- Android unit tests e assembleDebug passam no mesmo commit.
- Backend tests passam no mesmo commit.
- Instalação, certificados, LAN e troca real AI-01 ↔ AI-02 permanecem gates físicos separados.


## Follow-up — capacity policy and single-tab gate (2026-11-29)

- Added `AgentCapacityPolicy`: architecture ceiling is 20 agents; initial operational rollout remains limited to 2 (AI-01 and AI-02). This is a policy/test boundary, not evidence that 20 agents are provisioned or active.
- Added unit tests for the 20-agent architectural ceiling and the two-agent initial rollout restriction.
- The existing Android browser still caps live WebView tabs at 6 and binds control-center panels to browser tabs. This is an implementation limitation, not the product's intended 20-agent ceiling.
- The Messenger screen has now been extracted into `MessengerPanel`, a reusable native `LinearLayout`; `MessengerActivity` remains only as a compatibility host.
- `MainActivity` now models the collective room as a special persistent browser tab (`ai-bridge://collective-room`) hosted directly in the native tab frame. It is not a WebView or HTML shell and is not a separate Activity launch.
- Selecting another tab pauses Messenger presence polling; selecting the collective tab resumes it. MainActivity pause/ resume and stop/start transitions explicitly pause/resume the panel. The existing Messenger UI, local storage, remote sync, heartbeat, and outbox code remain in the extracted component.
- The special tab is included in durable tab persistence/restoration and is excluded from WebView-backed AI tab bindings. The existing MessengerActivity wrapper remains available for compatibility.
- Exact-head Android CI and device verification are required before this refactor can be called PASS.
- Real model execution remains blocked: backend provider adapter map is empty and provider readiness is NOT_IMPLEMENTED. ChatGPT account sessions are not programmatically bridged; no DOM injection, credential copying, or auto-submit is enabled.
- Next acceptance gate: extract Messenger UI into a reusable component, host it as a persistent special tab alongside ordinary WebView tabs, then add tests for tab switching, lifecycle/poll pause-resume, saved state, and Messenger disabled gating. Only after CI and physical verification can this be PASS.


## Native collective-tab implementation — 2026-11-29

- Added reusable native `MessengerPanel` extracted from the previous Activity implementation.
- Kept `MessengerActivity` as a thin compatibility host delegating resume/pause to the panel.
- MainActivity now creates or selects a single special native tab for Sala Coletiva; repeated requests select the existing tab rather than creating duplicates.
- The special tab is persisted using an internal sentinel URL and restored with its prior tab identity. It does not create a WebView or receive a WebView AI-control binding.
- Messenger polling/heartbeat is paused when the collective tab is backgrounded or the browser Activity pauses, and resumed when the collective tab becomes active while the Activity is resumed.
- Existing Messenger local data, authenticated remote HTTP client, sync and retry/outbox implementation were retained in the extracted component.
- Android Build for the exact code head is pending verification. No APK was installed, no server/certificate was provisioned, no real provider adapter was added, and no two-device message exchange was performed.
