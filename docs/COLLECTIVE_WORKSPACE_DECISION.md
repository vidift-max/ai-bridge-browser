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
