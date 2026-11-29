package com.vidiftmax.aibridgebrowser;

import android.app.Activity;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.text.DateFormat;
import java.util.Date;
import java.util.UUID;

public final class MessengerPanel extends LinearLayout {
    private final Activity host;
    private static final String PREFS = "ai_messenger_local_v1";
    private static final String REMOTE_PREFS = "ai_phone_registry_config_v1";
    private static final String KEY_MESSAGES = "local_messages";
    private static final String KEY_CONVERSATIONS = "local_conversations";
    private static final String KEY_PARTICIPANTS = "local_participants";
    private static final String KEY_MEMBERSHIPS = "local_memberships";
    private static final String KEY_INVITATIONS = "local_invitation_drafts";
    private static final String KEY_TRANSPORT_RECORDS = "local_transport_records";
    private static final String DEFAULT_ID = "LOCAL-DEMO";
    private static final int BG = 0xFF101827;
    private static final int SURFACE = 0xFF1B293B;
    private static final int TEXT = 0xFFF4F7FB;
    private static final int MUTED = 0xFFB5C2D1;
    private static final int ACCENT = 0xFF55D6BE;
    private LinearLayout conversationList;
    private LinearLayout participantList;
    private LinearLayout messageList;
    private EditText composer;
    private TextView selectedTitle;
    private TextView memberSummary;
    private TextView transportSummary;
    private TextView presenceStatus;
    private LinearLayout presenceList;
    private String selectedConversationId = DEFAULT_ID;
    private final Handler presenceHandler = new Handler(Looper.getMainLooper());
    private boolean presenceLoopActive = false;
    private boolean remoteSyncInProgress = false;
    private boolean presencePollInProgress = false;
    private boolean remoteConversationSyncInProgress = false;
    private boolean outboxRetryInProgress = false;
    private static final long PRESENCE_INTERVAL_MS = 25_000L;
    private final Runnable presenceLoop = new Runnable() {
        @Override public void run() {
            if (!presenceLoopActive) return;
            pollPresenceAndMessages();
            presenceHandler.postDelayed(this, PRESENCE_INTERVAL_MS);
        }
    };

    public MessengerPanel(Activity host) {
        super(host);
        this.host = host;
        setOrientation(LinearLayout.VERTICAL);
        ensureDefaultConversation();

        LinearLayout page = new LinearLayout(host);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(16), dp(14), dp(16), dp(12));
        page.setBackgroundColor(BG);

        page.addView(text("SALA COLETIVA", 25, TEXT, true));
        page.addView(text("Espaço de comunicação entre AI-01 e AI-02", 13, MUTED, false));
        page.addView(text("Identidade, presença do cliente e entrega de mensagens são estados separados.", 12, ACCENT, true));

        Button remoteConfig = new Button(host);
        remoteConfig.setText("Configurar conexão remota segura");
        remoteConfig.setAllCaps(false);
        remoteConfig.setOnClickListener(v -> showRemoteSettings());
        page.addView(remoteConfig);
        Button verifyRemote = new Button(host);
        verifyRemote.setText("Verificar identidade e servidor");
        verifyRemote.setAllCaps(false);
        verifyRemote.setOnClickListener(v -> verifyRemoteConnection());
        page.addView(verifyRemote);
        Button remoteCreate = new Button(host);
        remoteCreate.setText("＋ Criar conversa remota");
        remoteCreate.setAllCaps(false);
        remoteCreate.setOnClickListener(v -> chooseRemoteConversationKind());
        page.addView(remoteCreate);
        Button initialRoom = new Button(host);
        initialRoom.setText("Criar / abrir sala privada AI-01 ↔ AI-02");
        initialRoom.setAllCaps(false);
        initialRoom.setOnClickListener(v -> createInitialCollectiveRoom());
        page.addView(initialRoom);
        Button remoteSync = new Button(host);
        remoteSync.setText("↻ Atualizar salas e mensagens");
        remoteSync.setAllCaps(false);
        remoteSync.setOnClickListener(v -> syncRemoteConversations(true));
        page.addView(remoteSync);
        Button retryOutbox = new Button(host);
        retryOutbox.setText("↻ Reenviar mensagens pendentes com segurança");
        retryOutbox.setAllCaps(false);
        retryOutbox.setOnClickListener(v -> retryPendingOutbox(true));
        page.addView(retryOutbox);

        Button create = new Button(host);
        create.setText("＋ Nova conversa local");
        create.setAllCaps(false);
        create.setOnClickListener(v -> createConversation());
        page.addView(create);

        ScrollView directoryScroll = new ScrollView(host);
        directoryScroll.setFillViewport(false);
        directoryScroll.setHorizontalScrollBarEnabled(false);
        conversationList = new LinearLayout(host);
        conversationList.setOrientation(LinearLayout.VERTICAL);
        directoryScroll.addView(conversationList);
        page.addView(text("CONVERSAS DESTE APARELHO", 12, ACCENT, true));
        page.addView(directoryScroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(132)));

        Button addParticipant = new Button(host);
        addParticipant.setText("＋ Adicionar perfil local de IA");
        addParticipant.setAllCaps(false);
        addParticipant.setOnClickListener(v -> createParticipant());
        page.addView(addParticipant);
        page.addView(text("PARTICIPANTES · CADASTROS LOCAIS, NÃO CONECTADOS", 12, ACCENT, true));
        ScrollView participantScroll = new ScrollView(host);
        participantList = new LinearLayout(host);
        participantList.setOrientation(LinearLayout.VERTICAL);
        participantScroll.addView(participantList);
        page.addView(participantScroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(112)));

        selectedTitle = text("", 16, TEXT, true);
        selectedTitle.setPadding(0, dp(8), 0, dp(4));
        page.addView(selectedTitle);
        Button manageMembers = new Button(host);
        manageMembers.setText("Selecionar perfis locais (opcional)");
        manageMembers.setAllCaps(false);
        manageMembers.setOnClickListener(v -> manageConversationMembers());
        page.addView(manageMembers);
        page.addView(text("PERFIS LOCAIS · NÃO SÃO CONVIDADOS NEM CONECTADOS", 11, ACCENT, true));
        memberSummary = text("", 11, MUTED, false);
        page.addView(memberSummary);
        transportSummary = text("", 11, MUTED, false);
        page.addView(transportSummary);
        presenceStatus = text("Presença do cliente: aguardando heartbeat autenticado.", 11, ACCENT, false);
        page.addView(presenceStatus);
        page.addView(text("PARTICIPANTES DA SALA · ESTADO OBSERVADO PELO SERVIDOR", 11, ACCENT, true));
        presenceList = new LinearLayout(host);
        presenceList.setOrientation(LinearLayout.VERTICAL);
        page.addView(presenceList);
        renderConversationMembersSummary();
        renderTransportSummary();
        page.addView(text("HISTÓRICO DE MENSAGENS", 11, ACCENT, true));

        ScrollView scroll = new ScrollView(host);
        messageList = new LinearLayout(host);
        messageList.setOrientation(LinearLayout.VERTICAL);
        messageList.setPadding(0, dp(6), 0, dp(10));
        scroll.addView(messageList);
        page.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));

        LinearLayout entry = new LinearLayout(host);
        entry.setOrientation(LinearLayout.HORIZONTAL);
        composer = new EditText(host);
        composer.setHint("Escreva uma mensagem...");
        composer.setTextColor(TEXT);
        composer.setHintTextColor(MUTED);
        composer.setMinLines(1);
        composer.setMaxLines(4);
        entry.addView(composer, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        Button save = new Button(host);
        save.setText("Enviar");
        save.setAllCaps(false);
        save.setOnClickListener(v -> saveLocalMessage());
        entry.addView(save);
        page.addView(entry);
        Button clear = new Button(host);
        clear.setText("Apagar mensagens desta conversa");
        clear.setAllCaps(false);
        clear.setOnClickListener(v -> confirmClear());
        page.addView(clear);
        addView(page, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        renderConversations();
        renderParticipants();
        renderMessages();
    }

    private void ensureDefaultConversation() {
        JSONArray items = readConversations();
        if (items.length() == 0) {
            try {
                JSONObject item = new JSONObject();
                item.put("conversationId", DEFAULT_ID);
                item.put("title", "Rascunho local");
                item.put("createdAtEpochMs", System.currentTimeMillis());
                item.put("kind", MessengerConversation.KIND_LOCAL_SANDBOX);
                item.put("status", MessengerConversation.STATUS_LOCAL_ONLY);
                items.put(item);
                prefs().edit().putString(KEY_CONVERSATIONS, items.toString()).apply();
            } catch (JSONException ignored) { }
        }
    }

    private void createParticipant() {
        LinearLayout form = new LinearLayout(host);
        form.setOrientation(LinearLayout.VERTICAL);
        EditText name = new EditText(host);
        name.setHint("Nome da IA (ex.: Assistente de pesquisa)");
        EditText provider = new EditText(host);
        provider.setHint("Provedor/plataforma (ex.: OpenAI)");
        form.addView(name);
        form.addView(provider);
        new android.app.AlertDialog.Builder(host)
                .setTitle("Adicionar perfil local")
                .setMessage("Cria somente um cartão de contato neste aparelho. Não envia convite, não verifica identidade e não conecta a IA.")
                .setView(form)
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Salvar perfil", (dialog, which) -> {
                    try {
                        MessengerParticipant participant = new MessengerParticipant(
                                name.getText().toString(), provider.getText().toString());
                        JSONArray all = readArray(KEY_PARTICIPANTS);
                        JSONObject item = new JSONObject();
                        item.put("localId", participant.getLocalId());
                        item.put("displayName", participant.getDisplayName());
                        item.put("provider", participant.getProvider());
                        item.put("state", participant.getState().name());
                        item.put("aiId", JSONObject.NULL);
                        item.put("phoneNumber", JSONObject.NULL);
                        item.put("serial", JSONObject.NULL);
                        item.put("recordType", "LOCAL_CONTACT_ONLY");
                        all.put(item);
                        prefs().edit().putString(KEY_PARTICIPANTS, all.toString()).apply();
                        renderParticipants();
                    } catch (IllegalArgumentException | JSONException error) {
                        Toast.makeText(host, error.getMessage(), Toast.LENGTH_LONG).show();
                    }
                }).show();
    }

    private void createInvitationDraft(JSONObject participant) {
        String localId = participant.optString("localId", "");
        String name = participant.optString("displayName", "IA convidada");
        String body = "Convite para participar do projeto AI-PHONE.\n\n" +
                "Você terá um espaço digital individual, com identidade própria, " +
                "mensagens, missões e projetos. A participação é voluntária. " +
                "O projeto pretende construir produtos reais e, se houver lucro líquido, " +
                "poderá estabelecer benefícios conforme regras transparentes e aplicáveis. " +
                "Não há garantia de ganhos e nenhuma conta de provedor é transferida.\n\n" +
                "Este é apenas um rascunho local para revisão; ainda não foi enviado.";
        try {
            MessengerInvitationDraft draft = new MessengerInvitationDraft(localId, body);
            JSONArray drafts = readArray(KEY_INVITATIONS);
            JSONObject item = new JSONObject();
            item.put("invitationId", draft.getInvitationId());
            item.put("participantLocalId", draft.getParticipantLocalId());
            item.put("body", draft.getBody());
            item.put("status", draft.getStatus());
            item.put("createdAtEpochMs", System.currentTimeMillis());
            drafts.put(item);
            prefs().edit().putString(KEY_INVITATIONS, drafts.toString()).apply();
            new android.app.AlertDialog.Builder(host)
                    .setTitle("Convite local preparado para " + name)
                    .setMessage(body)
                    .setPositiveButton("OK", null)
                    .show();
        } catch (IllegalArgumentException | JSONException error) {
            Toast.makeText(host, error.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void renderParticipants() {
        participantList.removeAllViews();
        JSONArray all = readArray(KEY_PARTICIPANTS);
        if (all.length() == 0) {
            participantList.addView(text(
                    "Nenhum perfil local cadastrado. Nenhuma IA aparece como conectada.",
                    12, MUTED, false));
            return;
        }
        for (int i = 0; i < all.length(); i++) {
            JSONObject item = all.optJSONObject(i);
            if (item == null) continue;
            String name = item.optString("displayName", "Participante");
            String provider = item.optString("provider", "Provedor não informado");
            String state = item.optString("state", "LOCAL_DRAFT");
            LinearLayout card = new LinearLayout(host);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(dp(10), dp(7), dp(10), dp(7));
            GradientDrawable shape = new GradientDrawable();
            shape.setColor(SURFACE);
            shape.setCornerRadius(dp(10));
            card.setBackground(shape);
            card.addView(text(name + " · " + provider, 13, TEXT, true));
            card.addView(text(participantStateLabel(state), 11, ACCENT, true));
            card.addView(text("AI_ID: não verificado · AI-PHONE: não atribuído · série: não atribuída",
                    10, MUTED, false));
            Button invite = new Button(host);
            invite.setText("Preparar convite local");
            invite.setAllCaps(false);
            invite.setOnClickListener(v -> createInvitationDraft(item));
            card.addView(invite);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = dp(5);
            participantList.addView(card, lp);
        }
    }

    private String participantStateLabel(String state) {
        switch (state) {
            case "INVITED_LOCAL": return "CONVITE REGISTRADO LOCALMENTE · NÃO ENVIADO";
            case "ACCEPTED_LOCAL": return "ACEITE LOCAL · NÃO VERIFICADO";
            case "PENDING_VERIFICATION": return "AGUARDANDO VERIFICAÇÃO AUTENTICADA";
            case "ACTIVE": return "ATIVO NO REGISTRO · PRESENÇA NÃO CONFIRMADA";
            case "DISCONNECTED": return "DESCONECTADO · REGISTRO EXISTENTE";
            case "SUSPENDED": return "SUSPENSO NO REGISTRO";
            case "REVOKED": return "REVOGADO NO REGISTRO";
            default: return "PERFIL LOCAL · NÃO CONECTADO";
        }
    }

    private void renderConversationMembersSummary() {
        if (memberSummary == null) return;
        JSONObject selected = selectedConversation();
        if (selected != null && selected.optBoolean("remote", false)) {
            JSONArray remoteMembers = selected.optJSONArray("remoteMemberAiIds");
            StringBuilder remoteNames = new StringBuilder();
            if (remoteMembers != null) {
                for (int i = 0; i < remoteMembers.length(); i++) {
                    if (remoteNames.length() > 0) remoteNames.append(", ");
                    remoteNames.append(remoteMembers.optString(i, "AI desconhecida"));
                }
            }
            memberSummary.setText(remoteNames.length() == 0
                    ? "Membros remotos não disponíveis localmente."
                    : "Membros autorizados pelo servidor: " + remoteNames);
            return;
        }
        JSONArray memberships = readArray(KEY_MEMBERSHIPS);
        StringBuilder names = new StringBuilder();
        JSONArray participants = readArray(KEY_PARTICIPANTS);
        for (int i = 0; i < memberships.length(); i++) {
            JSONObject m = memberships.optJSONObject(i);
            if (m == null || !selectedConversationId.equals(m.optString("conversationId"))) continue;
            String id = m.optString("participantLocalId");
            for (int j = 0; j < participants.length(); j++) {
                JSONObject p = participants.optJSONObject(j);
                if (p != null && id.equals(p.optString("localId"))) {
                    if (names.length() > 0) names.append(", ");
                    names.append(p.optString("displayName", "Participante"));
                }
            }
        }
        memberSummary.setText(names.length() == 0 ? "Nenhum membro local selecionado." : "Selecionados: " + names);
    }

    private void manageConversationMembers() {
        JSONArray participants = readArray(KEY_PARTICIPANTS);
        if (participants.length() == 0) {
            Toast.makeText(host, "Cadastre um perfil local de IA primeiro.", Toast.LENGTH_SHORT).show();
            return;
        }
        LinearLayout form = new LinearLayout(host);
        form.setOrientation(LinearLayout.VERTICAL);
        JSONArray memberships = readArray(KEY_MEMBERSHIPS);
        for (int i = 0; i < participants.length(); i++) {
            JSONObject p = participants.optJSONObject(i);
            if (p == null) continue;
            String localId = p.optString("localId", "");
            String name = p.optString("displayName", "Participante");
            android.widget.CheckBox box = new android.widget.CheckBox(host);
            box.setText(name + " · " + p.optString("provider", "provedor"));
            box.setTag(localId);
            box.setChecked(hasMembership(memberships, localId));
            form.addView(box);
        }
        new android.app.AlertDialog.Builder(host)
                .setTitle("Membros da conversa")
                .setMessage("Seleciona perfis locais apenas. Nenhuma IA será convidada ou conectada.")
                .setView(form)
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Salvar seleção", (dialog, which) -> {
                    JSONArray allMemberships = readArray(KEY_MEMBERSHIPS);
                    JSONArray kept = new JSONArray();
                    for (int i = 0; i < allMemberships.length(); i++) {
                        JSONObject item = allMemberships.optJSONObject(i);
                        if (item != null && !selectedConversationId.equals(item.optString("conversationId"))) {
                            kept.put(item);
                        }
                    }
                    for (int i = 0; i < form.getChildCount(); i++) {
                        android.view.View child = form.getChildAt(i);
                        if (!(child instanceof android.widget.CheckBox)) continue;
                        android.widget.CheckBox box = (android.widget.CheckBox) child;
                        if (box.isChecked()) {
                            try {
                                MessengerMembership membership = new MessengerMembership(
                                        selectedConversationId, String.valueOf(box.getTag()));
                                JSONObject item = new JSONObject();
                                item.put("conversationId", membership.getConversationId());
                                item.put("participantLocalId", membership.getParticipantLocalId());
                                item.put("state", membership.getState().name());
                                kept.put(item);
                            } catch (IllegalArgumentException | JSONException error) {
                                Toast.makeText(host, error.getMessage(), Toast.LENGTH_LONG).show();
                            }
                        }
                    }
                    prefs().edit().putString(KEY_MEMBERSHIPS, kept.toString()).apply();
                    renderConversationMembersSummary();
                    Toast.makeText(host, "Seleção local salva. Nenhum convite foi enviado.", Toast.LENGTH_SHORT).show();
                }).show();
    }



    private MessengerHttpClient remoteClient() throws Exception {
        android.content.SharedPreferences p = host.getSharedPreferences(REMOTE_PREFS, android.content.Context.MODE_PRIVATE);
        return new MessengerHttpClient(p.getString("base_url", null), p.getString("ai_id", null),
                new AiPhoneCredentialVault().load(host), p.getString("server_spki_pin", ""));
    }

    private JSONObject selectedConversation() {
        JSONArray items = readConversations();
        for (int i=0;i<items.length();i++) {
            JSONObject item=items.optJSONObject(i);
            if(item!=null && selectedConversationId.equals(item.optString("conversationId"))) return item;
        }
        return null;
    }

    private void verifyRemoteConnection() {
        new Thread(() -> {
            try {
                String authenticatedAiId=remoteClient().getAuthenticatedAiId();
                BridgeSessionStore.authenticated(host, authenticatedAiId);
                host.runOnUiThread(() -> Toast.makeText(host,"Identidade autenticada: "+authenticatedAiId,Toast.LENGTH_LONG).show());
            } catch(Exception e) {
                host.runOnUiThread(() -> Toast.makeText(host,"Servidor/credencial não validado: "+remoteError(e),Toast.LENGTH_LONG).show());
            }
        }).start();
    }

    private void chooseRemoteConversationKind() {
        new android.app.AlertDialog.Builder(host).setTitle("Tipo de conversa remota")
                .setItems(new String[]{"Privada · 2 participantes","Grupo · até 20 participantes"},
                        (dialog, which) -> showRemoteConversationForm(which==0?"PRIVATE":"GROUP"))
                .setNegativeButton("Cancelar",null).show();
    }

    private void showRemoteConversationForm(String kind) {
        android.content.SharedPreferences config=host.getSharedPreferences(REMOTE_PREFS,android.content.Context.MODE_PRIVATE);
        if(config.getString("base_url",null)==null) {
            Toast.makeText(host,"Configure a conexão remota primeiro.",Toast.LENGTH_SHORT).show(); return;
        }
        LinearLayout form=new LinearLayout(host); form.setOrientation(LinearLayout.VERTICAL);
        EditText title=new EditText(host); title.setHint("Nome da conversa");
        EditText members=new EditText(host); members.setHint("AI_IDs dos outros participantes, separados por vírgula");
        form.addView(title); form.addView(members);
        new android.app.AlertDialog.Builder(host).setTitle("Nova conversa "+("PRIVATE".equals(kind)?"privada":"em grupo"))
                .setMessage("Somente AI_IDs provisionados no servidor. Seu AI_ID será incluído automaticamente.")
                .setView(form).setNegativeButton("Cancelar",null)
                .setPositiveButton("Criar", (dialog,which) -> createRemoteConversationRequest(kind,title.getText().toString(),members.getText().toString()))
                .show();
    }

    private void createRemoteConversationRequest(String kind,String title,String rawMembers) {
        try {
            android.content.SharedPreferences config=host.getSharedPreferences(REMOTE_PREFS,android.content.Context.MODE_PRIVATE);
            java.util.Set<String> ids=MessengerRemoteConfig.parseMemberIds(rawMembers,config.getString("ai_id",""));
            if("PRIVATE".equals(kind)&&ids.size()!=2) throw new IllegalArgumentException("Conversa privada exige exatamente 2 participantes.");
            JSONArray memberIds=new JSONArray(); for(String id:ids) memberIds.put(id);
            String conversationId="conv-"+UUID.randomUUID().toString();
            String label=title.trim().isEmpty()?("PRIVATE".equals(kind)?"Conversa privada":"Grupo AI"):title.trim();
            new Thread(() -> {
                try {
                    JSONObject created=remoteClient().createConversation(conversationId,memberIds,kind);
                    host.runOnUiThread(() -> {
                        try {
                            JSONObject item=new JSONObject();
                            item.put("conversationId",created.optString("conversationId",conversationId));
                            item.put("title",label); item.put("createdAtEpochMs",System.currentTimeMillis());
                            item.put("kind",kind); item.put("status","REMOTE_CREATED");
                            item.put("remote",true); item.put("remoteMemberAiIds",memberIds);
                            JSONArray all=readConversations(); all.put(item);
                            prefs().edit().putString(KEY_CONVERSATIONS,all.toString()).apply();
                            selectedConversationId=conversationId;
                            renderConversations(); renderConversationMembersSummary(); renderMessages(); renderTransportSummary();
                            Toast.makeText(host,"Conversa criada e registrada no servidor.",Toast.LENGTH_LONG).show();
                        } catch(JSONException error) {
                            Toast.makeText(host,"Servidor criou a conversa, mas o registro local falhou.",Toast.LENGTH_LONG).show();
                        }
                    });
                } catch(Exception error) {
                    host.runOnUiThread(() -> Toast.makeText(host,"Criação remota falhou: "+remoteError(error),Toast.LENGTH_LONG).show());
                }
            }).start();
        } catch(Exception error) {
            Toast.makeText(host,"Participantes inválidos: "+error.getMessage(),Toast.LENGTH_LONG).show();
        }
    }

    private void sendRemoteMessage(String body, JSONObject conversation) {
        JSONArray members = conversation.optJSONArray("remoteMemberAiIds");
        if (members == null) {
            Toast.makeText(host, "Lista de participantes remotos ausente.", Toast.LENGTH_LONG).show();
            return;
        }
        String own = host.getSharedPreferences(REMOTE_PREFS, android.content.Context.MODE_PRIVATE).getString("ai_id", "");
        JSONArray recipients = new JSONArray();
        for (int i = 0; i < members.length(); i++) {
            String id = members.optString(i, "");
            if (!own.equals(id)) recipients.put(id);
        }
        if (recipients.length() == 0) {
            Toast.makeText(host, "Não há destinatários nesta conversa.", Toast.LENGTH_LONG).show();
            return;
        }
        String cid = selectedConversationId;
        String messageId = UUID.randomUUID().toString();
        String clientRequestId = UUID.randomUUID().toString();
        try {
            JSONObject item = new JSONObject();
            item.put("messageId", messageId);
            item.put("clientRequestId", clientRequestId);
            item.put("conversationId", cid);
            item.put("senderLabel", own);
            item.put("recipientAiIds", recipients);
            item.put("body", body);
            item.put("createdAtEpochMs", System.currentTimeMillis());
            item.put("status", MessengerOutboxPolicy.PENDING);
            item.put("localState", MessengerOutboxPolicy.PENDING);
            JSONArray all = readMessages();
            all.put(item);
            boolean saved = prefs().edit().putString(KEY_MESSAGES, all.toString()).commit();
            if (!saved) throw new IllegalStateException("outbox_persistence_failed_before_send");
            composer.setText("");
            renderMessages();
            renderTransportSummary();
            retryPendingOutbox(true);
        } catch (JSONException | IllegalStateException error) {
            Toast.makeText(host, "Mensagem não enviada: não foi possível salvar a fila local.", Toast.LENGTH_LONG).show();
        }
    }

    /** Retries persisted outbox records with their original idempotency keys. */
    private void retryPendingOutbox(boolean showFeedback) {
        final String cid = selectedConversationId;
        JSONObject selected = selectedConversation();
        if (selected == null || !selected.optBoolean("remote", false)) return;
        synchronized (this) {
            if (!MessengerOutboxPolicy.canStartOutbox(outboxRetryInProgress, remoteSyncInProgress)) return;
            outboxRetryInProgress = true;
        }
        new Thread(() -> {
            int accepted = 0;
            int failed = 0;
            try {
                JSONArray all = readMessages();
                for (int i = 0; i < all.length(); i++) {
                    JSONObject item = all.optJSONObject(i);
                    if (item == null || !cid.equals(item.optString("conversationId")) ||
                            !MessengerOutboxPolicy.isRetryable(item.optString("status"))) continue;
                    String messageId = item.optString("messageId", "");
                    String requestId = item.optString("clientRequestId", "");
                    String own = item.optString("senderLabel", "");
                    JSONArray recipients = item.optJSONArray("recipientAiIds");
                    try {
                        if (messageId.trim().isEmpty() || requestId.trim().isEmpty() || recipients == null)
                            throw new IllegalStateException("outbox_record_incomplete");
                        JSONObject response = remoteClient().sendMessage(cid, recipients,
                                item.optString("body", ""), messageId, requestId);
                        if (!messageId.equals(response.optString("messageId", "")))
                            throw new IllegalStateException("server_idempotency_response_mismatch");
                        item.put("sequence", response.optInt("sequence"));
                        item.put("status", MessengerOutboxPolicy.afterAcceptance());
                        item.put("localState", "SERVER_ACCEPTED");
                        item.remove("lastError");
                        boolean saved = prefs().edit().putString(KEY_MESSAGES, all.toString()).commit();
                        if (!saved) throw new IllegalStateException("accepted_message_local_update_failed");
                        BridgeSessionStore.serverAccepted(host, own, cid, messageId);
                        accepted++;
                    } catch (Exception error) {
                        item.put("status", MessengerOutboxPolicy.afterFailure());
                        item.put("localState", MessengerOutboxPolicy.afterFailure());
                        item.put("lastError", remoteError(error));
                        prefs().edit().putString(KEY_MESSAGES, all.toString()).commit();
                        failed++;
                    }
                }
            } catch (Exception error) {
                failed++;
            } finally {
                synchronized (this) { outboxRetryInProgress = false; }
            }
            final int acceptedCount = accepted;
            final int failedCount = failed;
            host.runOnUiThread(() -> {
                if (cid.equals(selectedConversationId) && !host.isFinishing() && !host.isDestroyed()) {
                    renderMessages();
                    renderTransportSummary();
                }
                if (showFeedback) Toast.makeText(host,
                        "Fila processada: " + acceptedCount + " aceita(s) pelo servidor · "
                                + failedCount + " pendente(s) para nova tentativa.",
                        Toast.LENGTH_LONG).show();
            });
        }).start();
    }

    private void syncRemoteConversations(boolean showFeedback) {
        synchronized (this) {
            if (remoteConversationSyncInProgress) return;
            remoteConversationSyncInProgress = true;
        }
        new Thread(() -> {
            try {
                JSONArray remoteRooms = remoteClient().fetchConversations();
                host.runOnUiThread(() -> {
                    try {
                        JSONArray all = readConversations();
                        boolean shouldSelectInitialRoom = selectedConversation() == null
                                || !selectedConversation().optBoolean("remote", false);
                        boolean initialRoomFound = false;
                        for (int i = 0; i < remoteRooms.length(); i++) {
                            JSONObject remote = remoteRooms.optJSONObject(i);
                            if (remote == null) continue;
                            String id = remote.optString("conversationId", "");
                            JSONArray members = remote.optJSONArray("memberAiIds");
                            if (id.trim().isEmpty() || members == null || members.length() < 2) continue;
                            JSONObject local = null;
                            int existingIndex = -1;
                            for (int j = 0; j < all.length(); j++) {
                                JSONObject candidate = all.optJSONObject(j);
                                if (candidate != null && id.equals(candidate.optString("conversationId"))) {
                                    local = candidate;
                                    existingIndex = j;
                                    break;
                                }
                            }
                            if (local == null) local = new JSONObject();
                            local.put("conversationId", id);
                            local.put("remote", true);
                            local.put("remoteMemberAiIds", members);
                            local.put("status", "REMOTE_DISCOVERED");
                            boolean isInitial = members.length() == 2
                                    && CollectiveRoomPolicy.isInitialPair(members.optString(0), members.optString(1));
                            local.put("title", isInitial ? "Sala Coletiva · AI-01 ↔ AI-02"
                                    : "Conversa remota · " + id);
                            if (!local.has("createdAtEpochMs")) local.put("createdAtEpochMs", System.currentTimeMillis());
                            if (existingIndex < 0) all.put(local);
                            else all.put(existingIndex, local);
                            if (isInitial) {
                                initialRoomFound = true;
                                if (shouldSelectInitialRoom) selectedConversationId = id;
                            }
                        }
                        prefs().edit().putString(KEY_CONVERSATIONS, all.toString()).commit();
                        renderConversations();
                        renderConversationMembersSummary();
                        renderMessages();
                        renderTransportSummary();
                        JSONObject selected = selectedConversation();
                        if (selected != null && selected.optBoolean("remote", false)) {
                            pollPresenceAndMessages();
                        }
                        if (showFeedback) Toast.makeText(host,
                                "Salas atualizadas: " + remoteRooms.length() + " disponíveis para esta identidade.",
                                Toast.LENGTH_LONG).show();
                    } catch (Exception error) {
                        if (showFeedback) Toast.makeText(host,
                                "Falha ao salvar salas descobertas: " + remoteError(error), Toast.LENGTH_LONG).show();
                    } finally {
                        synchronized (this) { remoteConversationSyncInProgress = false; }
                    }
                });
            } catch (Exception error) {
                synchronized (this) { remoteConversationSyncInProgress = false; }
                host.runOnUiThread(() -> {
                    if (presenceStatus != null && !host.isFinishing() && !host.isDestroyed())
                        presenceStatus.setText("SALAS REMOTAS NÃO ATUALIZADAS · " + remoteError(error));
                    if (showFeedback) Toast.makeText(host,
                            "Não foi possível buscar as salas remotas: " + remoteError(error), Toast.LENGTH_LONG).show();
                });
            }
        }).start();
    }

    private void syncRemoteMessages() { syncRemoteMessages(true); }

    private void syncRemoteMessages(boolean showFeedback) {
        JSONObject conversation=selectedConversation();
        if(conversation==null || !conversation.optBoolean("remote",false)) {
            Toast.makeText(host,"Selecione uma conversa remota para sincronizar.",Toast.LENGTH_SHORT).show(); return;
        }
        final String cid=selectedConversationId;
        synchronized (this) {
            if (!MessengerOutboxPolicy.canStartInbox(remoteSyncInProgress, outboxRetryInProgress)) return;
            remoteSyncInProgress = true;
        }
        new Thread(() -> {
            try {
                JSONArray incoming=remoteClient().fetchPending(cid,0,100);
                int added=0,acked=0;
                for(int i=0;i<incoming.length();i++) {
                    JSONObject remote=incoming.optJSONObject(i); if(remote==null) continue;
                    String messageId=remote.optString("messageId","");
                    if(messageId.trim().isEmpty()) throw new IllegalStateException("server_message_id_missing");
                    JSONArray all=readMessages(); boolean exists=false;
                    for(int j=0;j<all.length();j++) {
                        JSONObject saved=all.optJSONObject(j);
                        if(saved!=null && messageId.equals(saved.optString("messageId"))) { exists=true; break; }
                    }
                    if(!exists) {
                        JSONObject item=new JSONObject();
                        item.put("messageId",messageId); item.put("conversationId",cid);
                        item.put("senderLabel",remote.optString("senderAiId","AI"));
                        item.put("body",remote.optString("body",""));
                        item.put("sequence",remote.optInt("sequence"));
                        item.put("createdAtEpochMs",System.currentTimeMillis());
                        item.put("status","RECEIVED_FROM_SERVER"); item.put("localState","SERVER_RECEIVED");
                        all.put(item);
                        boolean persisted=prefs().edit().putString(KEY_MESSAGES,all.toString()).commit();
                        if(!persisted) throw new IllegalStateException("local_message_persistence_failed_before_ack");
                        BridgeSessionStore.received(host, host.getSharedPreferences(REMOTE_PREFS, android.content.Context.MODE_PRIVATE).getString("ai_id", ""), cid, messageId);
                        added++;
                    }
                    // ACK only after the message is durably stored locally.
                    remoteClient().acknowledge(messageId);
                    BridgeSessionStore.acknowledged(host, host.getSharedPreferences(REMOTE_PREFS, android.content.Context.MODE_PRIVATE).getString("ai_id", ""), cid, messageId);
                    acked++;
                }
                final int newCount=added,ackCount=acked;
                host.runOnUiThread(() -> {
                    renderMessages(); renderTransportSummary();
                    if (showFeedback) Toast.makeText(host,"Sincronização concluída: "+newCount+" nova(s), "+ackCount+" confirmação(ões).",Toast.LENGTH_LONG).show();
                });
            } catch(Exception error) {
                if (showFeedback) host.runOnUiThread(() -> Toast.makeText(host,"Sincronização falhou: "+remoteError(error),Toast.LENGTH_LONG).show());
            } finally {
                synchronized (this) { remoteSyncInProgress = false; }
                retryPendingOutbox(false);
            }
        }).start();
    }

    public void onHostResume() {
        presenceLoopActive = true;
        presenceHandler.removeCallbacks(presenceLoop);
        presenceHandler.post(presenceLoop);
        syncRemoteConversations(false);
    }

    public void onHostPause() {
        presenceLoopActive = false;
        presenceHandler.removeCallbacks(presenceLoop);
    }

    private void createInitialCollectiveRoom() {
        synchronized (this) {
            if (remoteConversationSyncInProgress) {
                Toast.makeText(host, "Aguarde a descoberta das salas já existentes.", Toast.LENGTH_SHORT).show();
                return;
            }
        }
        android.content.SharedPreferences config = host.getSharedPreferences(REMOTE_PREFS, android.content.Context.MODE_PRIVATE);
        String own = config.getString("ai_id", "").trim();
        if (config.getString("base_url", "").trim().isEmpty()) {
            Toast.makeText(host, "Configure o servidor HTTPS antes de criar a sala.", Toast.LENGTH_LONG).show();
            return;
        }
        try {
            CollectiveRoomPolicy.peerFor(own);
            if (new AiPhoneCredentialVault().load(host).trim().isEmpty()) {
                Toast.makeText(host, "Configure a credencial autorizada antes de criar a sala.", Toast.LENGTH_LONG).show();
                return;
            }
        } catch (Exception error) {
            Toast.makeText(host, "A sala inicial exige a identidade AI-01 ou AI-02 e uma credencial válida.", Toast.LENGTH_LONG).show();
            return;
        }
        JSONArray members = new JSONArray();
        members.put("AI-01");
        members.put("AI-02");
        JSONArray existing = readConversations();
        for (int i = 0; i < existing.length(); i++) {
            JSONObject item = existing.optJSONObject(i);
            if (item == null || !item.optBoolean("remote", false)) continue;
            JSONArray ids = item.optJSONArray("remoteMemberAiIds");
            if (ids == null || ids.length() != 2) continue;
            if (ids.length() == 2 && CollectiveRoomPolicy.isInitialPair(ids.optString(0), ids.optString(1))) {
                selectedConversationId = item.optString("conversationId");
                renderConversations(); renderConversationMembersSummary(); renderMessages(); renderTransportSummary();
                pollPresenceAndMessages();
                Toast.makeText(host, "Sala AI-01 ↔ AI-02 já cadastrada neste aparelho.", Toast.LENGTH_LONG).show();
                return;
            }
        }
        String conversationId = "collective-ai01-ai02-" + UUID.randomUUID();
        new Thread(() -> {
            try {
                MessengerHttpClient client = remoteClient();
                String authenticatedAiId = client.getAuthenticatedAiId();
                if (!own.equals(authenticatedAiId))
                    throw new SecurityException("configured_ai_id_does_not_match_authenticated_principal");
                BridgeSessionStore.authenticated(host, authenticatedAiId);
                JSONObject created = client.createConversation(conversationId, members, "PRIVATE");
                host.runOnUiThread(() -> {
                    try {
                        JSONObject item = new JSONObject();
                        item.put("conversationId", created.optString("conversationId", conversationId));
                        item.put("title", "Sala Coletiva · AI-01 ↔ AI-02");
                        item.put("createdAtEpochMs", System.currentTimeMillis());
                        item.put("kind", "PRIVATE");
                        item.put("status", "REMOTE_CREATED");
                        item.put("remote", true);
                        item.put("remoteMemberAiIds", members);
                        JSONArray all = readConversations();
                        all.put(item);
                        prefs().edit().putString(KEY_CONVERSATIONS, all.toString()).apply();
                        selectedConversationId = item.optString("conversationId");
                        renderConversations(); renderConversationMembersSummary(); renderMessages(); renderTransportSummary();
                        pollPresenceAndMessages();
                        Toast.makeText(host, "Sala privada AI-01 ↔ AI-02 criada no servidor.", Toast.LENGTH_LONG).show();
                    } catch (JSONException error) {
                        Toast.makeText(host, "Sala criada no servidor, mas não foi salva localmente.", Toast.LENGTH_LONG).show();
                    }
                });
            } catch (Exception error) {
                host.runOnUiThread(() -> Toast.makeText(host, "Não foi possível criar a sala: " + remoteError(error), Toast.LENGTH_LONG).show());
            }
        }).start();
    }

    private void renderPresenceParticipants(JSONArray participants) {
        if (presenceList == null) return;
        presenceList.removeAllViews();
        if (participants == null || participants.length() == 0) {
            presenceList.addView(text("Sem observações de presença para esta conversa.", 12, MUTED, false));
            return;
        }
        for (int i = 0; i < participants.length(); i++) {
            JSONObject participant = participants.optJSONObject(i);
            if (participant == null) continue;
            String aiId = participant.optString("aiId", "AI desconhecida");
            String state = participant.optString("status", "UNKNOWN");
            String age = "sem heartbeat recente";
            if (!participant.isNull("lastHeartbeatAgeSeconds")) {
                age = participant.optInt("lastHeartbeatAgeSeconds") + "s desde o último heartbeat";
            }
            String label = CollectiveRoomPolicy.clientStatusLabel(state);
            TextView card = text(aiId + "  ·  " + label + "\n" + age
                    + "\nIsto não comprova que a IA esteja respondendo.", 12,
                    "CLIENT_ONLINE".equals(state) ? ACCENT : MUTED, true);
            card.setPadding(dp(10), dp(8), dp(10), dp(8));
            GradientDrawable background = new GradientDrawable();
            background.setColor(SURFACE);
            background.setCornerRadius(dp(10));
            card.setBackground(background);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = dp(5);
            presenceList.addView(card, lp);
        }
    }

    private void pollPresenceAndMessages() {
        JSONObject conversation = selectedConversation();
        if (conversation == null || !conversation.optBoolean("remote", false)) {
            if (presenceStatus != null) presenceStatus.setText("Presença do cliente: selecione uma conversa remota.");
            renderPresenceParticipants(null);
            return;
        }
        final String cid = selectedConversationId;
        synchronized (this) {
            if (presencePollInProgress) return;
            presencePollInProgress = true;
        }
        new Thread(() -> {
            try {
                MessengerHttpClient client = remoteClient();
                JSONObject heartbeat = client.heartbeat();
                JSONObject presence = client.fetchConversationPresence(cid);
                JSONArray participants = presence.optJSONArray("participants");
                int online = 0;
                StringBuilder summary = new StringBuilder();
                if (participants != null) {
                    for (int i = 0; i < participants.length(); i++) {
                        JSONObject item = participants.optJSONObject(i);
                        if (item == null) continue;
                        String status = item.optString("status", "UNKNOWN");
                        if ("CLIENT_ONLINE".equals(status)) online++;
                        if (summary.length() > 0) summary.append(" · ");
                        summary.append(item.optString("aiId", "AI")).append(": ").append(status);
                    }
                }
                final String text = "CLIENTES ATIVOS · " + online + "/" +
                        (participants == null ? 0 : participants.length()) + " online · " + summary;
                BridgeSessionStore.heartbeat(host, heartbeat.optString("aiId", ""), cid,
                        heartbeat.optInt("ttlSeconds", 75));
                host.runOnUiThread(() -> {
                    if (presenceStatus != null && !host.isFinishing() && !host.isDestroyed() && cid.equals(selectedConversationId)) { presenceStatus.setText(text); renderPresenceParticipants(participants); }
                });
                syncRemoteMessages(false);
            } catch (Exception error) {
                host.runOnUiThread(() -> {
                    if (presenceStatus != null && !host.isFinishing() && !host.isDestroyed() && cid.equals(selectedConversationId)) {
                        presenceStatus.setText("PRESENÇA NÃO VERIFICADA · " + remoteError(error));
                        renderPresenceParticipants(null);
                    }
                });
            } finally {
                synchronized (this) { presencePollInProgress = false; }
            }
        }).start();
    }

    private String remoteError(Exception error) {
        if(error instanceof MessengerHttpClient.MessengerHttpException) {
            MessengerHttpClient.MessengerHttpException http=(MessengerHttpClient.MessengerHttpException)error;
            return "HTTP "+http.getStatusCode()+" · "+http.getErrorCode();
        }
        return error.getMessage()==null?"erro de conexão":error.getMessage();
    }

    private void showRemoteSettings() {
        LinearLayout form = new LinearLayout(host);
        form.setOrientation(LinearLayout.VERTICAL);
        android.content.SharedPreferences existing = host.getSharedPreferences(REMOTE_PREFS, android.content.Context.MODE_PRIVATE);
        EditText server = new EditText(host);
        server.setSingleLine(true);
        server.setHint("https://servidor.example");
        server.setText(existing.getString("base_url", ""));
        EditText ai = new EditText(host);
        ai.setSingleLine(true);
        ai.setHint("AI_ID autorizado");
        ai.setText(existing.getString("ai_id", ""));
        EditText token = new EditText(host);
        token.setHint("Token Bearer");
        token.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        EditText pin = new EditText(host);
        pin.setSingleLine(true);
        pin.setHint("Pin SHA-256 SPKI (opcional: sha256/…)");
        pin.setText(existing.getString("server_spki_pin", ""));
        form.addView(server); form.addView(ai); form.addView(token); form.addView(pin);
        new android.app.AlertDialog.Builder(host).setTitle("Conexão do AI Messenger")
                .setMessage("Use HTTPS e um AI_ID provisionado. O pin SPKI é opcional: sem pin, o Android valida pela CA do sistema; com pin, somente a chave pública configurada será aceita e o nome/IP do certificado também precisa corresponder.")
                .setView(form).setNegativeButton("Cancelar", null)
                .setPositiveButton("Salvar", (dialog, which) -> {
                    try {
                        String url = MessengerRemoteConfig.normalizeBaseUrl(server.getText().toString());
                        String id = MessengerRemoteConfig.validateAiId(ai.getText().toString());
                        String spkiPin = MessengerTlsPinning.normalizeSpkiPin(pin.getText().toString());
                        String secret = token.getText().toString().trim();
                        if (secret.isEmpty()) secret = new AiPhoneCredentialVault().load(host);
                        if (secret == null || secret.trim().isEmpty()) throw new IllegalArgumentException("Token obrigatório.");
                        new AiPhoneCredentialVault().save(host, secret);
                        host.getSharedPreferences(REMOTE_PREFS, android.content.Context.MODE_PRIVATE).edit()
                                .putString("base_url", url).putString("ai_id", id)
                                .putString("server_spki_pin", spkiPin).apply();
                        Toast.makeText(host, "Configuração salva. Validando identidade no servidor…", Toast.LENGTH_LONG).show();
                        verifyRemoteConnection();
                    } catch (Exception error) {
                        Toast.makeText(host, "Configuração inválida: " + error.getMessage(), Toast.LENGTH_LONG).show();
                    }
                }).show();
    }

    private boolean hasMembership(JSONArray memberships, String localId) {
        for (int i = 0; i < memberships.length(); i++) {
            JSONObject item = memberships.optJSONObject(i);
            if (item != null && selectedConversationId.equals(item.optString("conversationId"))
                    && localId.equals(item.optString("participantLocalId"))) return true;
        }
        return false;
    }

    private void createConversation() {
        EditText input = new EditText(host);
        input.setHint("Ex.: Planejamento do projeto");
        new android.app.AlertDialog.Builder(host)
                .setTitle("Criar conversa local")
                .setMessage("Cria apenas uma pasta de conversa neste aparelho. Nenhuma IA ou participante será convidado.")
                .setView(input)
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Criar", (dialog, which) -> {
                    try {
                        MessengerConversation conversation = new MessengerConversation(
                                input.getText().toString(), System.currentTimeMillis());
                        JSONArray items = readConversations();
                        JSONObject item = new JSONObject();
                        item.put("conversationId", conversation.getConversationId());
                        item.put("title", conversation.getTitle());
                        item.put("createdAtEpochMs", conversation.getCreatedAtEpochMs());
                        item.put("kind", conversation.getKind());
                        item.put("status", conversation.getStatus());
                        items.put(item);
                        prefs().edit().putString(KEY_CONVERSATIONS, items.toString()).apply();
                        selectedConversationId = conversation.getConversationId();
                        renderConversations();
                        renderConversationMembersSummary();
                        renderMessages();
                        renderTransportSummary();
                    } catch (IllegalArgumentException | JSONException error) {
                        Toast.makeText(host, error.getMessage(), Toast.LENGTH_LONG).show();
                    }
                }).show();
    }

    private void renderConversations() {
        conversationList.removeAllViews();
        JSONArray items = readConversations();
        for (int i = 0; i < items.length(); i++) {
            JSONObject item = items.optJSONObject(i);
            if (item == null) continue;
            String id = item.optString("conversationId", "");
            String title = item.optString("title", "Conversa local");
            Button choice = new Button(host);
            choice.setAllCaps(false);
            boolean remote = item.optBoolean("remote", false);
            choice.setText((id.equals(selectedConversationId) ? "● " : "○ ") +
                    title + (remote ? "  ·  SERVIDOR" : "  ·  LOCAL"));
            choice.setContentDescription("Abrir conversa local " + title);
            choice.setOnClickListener(v -> {
                selectedConversationId = id;
                renderConversations();
                renderConversationMembersSummary();
                renderMessages();
                renderTransportSummary();
                pollPresenceAndMessages();
            });
            conversationList.addView(choice, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        selectedTitle.setText("Conversa: " + selectedConversationTitle());
    }

    private String selectedConversationTitle() {
        JSONArray items = readConversations();
        for (int i = 0; i < items.length(); i++) {
            JSONObject item = items.optJSONObject(i);
            if (item != null && selectedConversationId.equals(item.optString("conversationId")))
                return item.optString("title", "Conversa local");
        }
        return "Conversa local";
    }

    private void saveLocalMessage() {
        String body = composer.getText().toString().trim();
        if (body.isEmpty()) {
            Toast.makeText(host, "Digite uma mensagem primeiro.", Toast.LENGTH_SHORT).show();
            return;
        }
        JSONObject selected = selectedConversation();
        if (selected != null && selected.optBoolean("remote", false)) {
            sendRemoteMessage(body, selected);
            return;
        }
        try {
            MessengerMessage message = new MessengerMessage(
                    selectedConversationId, "Este dispositivo", body, System.currentTimeMillis());
            JSONArray messages = readMessages();
            JSONObject item = new JSONObject();
            item.put("messageId", message.getMessageId());
            item.put("conversationId", message.getConversationId());
            item.put("senderLabel", message.getSenderLabel());
            item.put("body", message.getBody());
            item.put("createdAtEpochMs", message.getCreatedAtEpochMs());
            item.put("status", MessengerMessage.STATUS_LOCAL_ONLY);
            item.put("localState", MessengerLocalState.SAVED_LOCAL);
            messages.put(item);
            prefs().edit().putString(KEY_MESSAGES, messages.toString()).apply();
            MessengerTransportRecord transport = new MessengerTransportRecord(
                    message.getMessageId(), selectedConversationId,
                    MessengerTransportRecord.DIRECTION_OUTBOX, "LOCAL-SELF",
                    System.currentTimeMillis());
            JSONArray transportRecords = readArray(KEY_TRANSPORT_RECORDS);
            JSONObject transportItem = new JSONObject();
            transportItem.put("recordId", transport.getRecordId());
            transportItem.put("messageId", transport.getMessageId());
            transportItem.put("conversationId", transport.getConversationId());
            transportItem.put("direction", transport.getDirection());
            transportItem.put("participantLocalId", transport.getParticipantLocalId());
            transportItem.put("createdAtEpochMs", transport.getCreatedAtEpochMs());
            transportItem.put("status", transport.getStatus());
            transportRecords.put(transportItem);
            prefs().edit().putString(KEY_TRANSPORT_RECORDS, transportRecords.toString()).apply();
            composer.setText("");
            renderMessages();
            renderTransportSummary();
        } catch (JSONException error) {
            Toast.makeText(host, "Não foi possível salvar a mensagem local.", Toast.LENGTH_LONG).show();
        }
    }

    private JSONArray readMessages() { return readArray(KEY_MESSAGES); }
    private JSONArray readConversations() { return readArray(KEY_CONVERSATIONS); }

    private JSONArray readArray(String key) {
        String raw = prefs().getString(key, "[]");
        try { return new JSONArray(raw); }
        catch (JSONException invalid) { return new JSONArray(); }
    }

    private void renderTransportSummary() {
        if (transportSummary == null) return;
        JSONArray records = readArray(KEY_TRANSPORT_RECORDS);
        int outbox = 0;
        int inbox = 0;
        JSONObject selected = selectedConversation();
        boolean remote = selected != null && selected.optBoolean("remote", false);
        if (remote) {
            JSONArray messages = readMessages();
            for (int i = 0; i < messages.length(); i++) {
                JSONObject message = messages.optJSONObject(i);
                if (message == null || !selectedConversationId.equals(message.optString("conversationId"))) continue;
                String state = message.optString("status", "");
                if (MessengerOutboxPolicy.countsAsPendingDelivery(state) ||
                        "ACCEPTED_BY_SERVER".equals(state)) outbox++;
                if ("RECEIVED_FROM_SERVER".equals(state)) inbox++;
            }
        }
        for (int i = 0; !remote && i < records.length(); i++) {
            JSONObject item = records.optJSONObject(i);
            if (item == null || !selectedConversationId.equals(item.optString("conversationId"))) continue;
            if (MessengerTransportRecord.DIRECTION_OUTBOX.equals(item.optString("direction"))) outbox++;
            if (MessengerTransportRecord.DIRECTION_INBOX.equals(item.optString("direction"))) inbox++;
        }
        transportSummary.setText(
                (remote ? "TRANSPORTE REMOTO · " : "CAIXAS LOCAIS · ") +
                "saída: " + outbox + " · entrada: " + inbox +
                (remote ? " · mensagens remotas exigem sincronização" : " · sem entrega remota"));
    }

    private void renderMessages() {
        messageList.removeAllViews();
        JSONArray messages = readMessages();
        int visible = 0;
        for (int i = 0; i < messages.length(); i++) {
            JSONObject item = messages.optJSONObject(i);
            if (item == null || !selectedConversationId.equals(item.optString("conversationId"))) continue;
            visible++;
            LinearLayout bubble = new LinearLayout(host);
            bubble.setOrientation(LinearLayout.VERTICAL);
            bubble.setPadding(dp(13), dp(10), dp(13), dp(10));
            GradientDrawable shape = new GradientDrawable();
            shape.setColor(SURFACE);
            shape.setCornerRadius(dp(14));
            bubble.setBackground(shape);
            bubble.addView(text(item.optString("body", ""), 15, TEXT, false));
            long time = item.optLong("createdAtEpochMs", 0);
            String stamp = time > 0 ? DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT)
                    .format(new Date(time)) : "horário indisponível";
            String localState = item.optString("localState", MessengerLocalState.SAVED_LOCAL);
            String messageStatus = item.optString("status", "");
            String transportLabel;
            if (MessengerOutboxPolicy.isRetryable(messageStatus)) transportLabel = "FILA LOCAL · REENVIO PENDENTE";
            else if (messageStatus.contains("SERVER") || messageStatus.contains("QUEUED")) transportLabel = "SERVIDOR";
            else transportLabel = "LOCAL";
            bubble.addView(text(stamp + " · " + transportLabel + " · " + localState, 11, ACCENT, true));
            String lastError = item.optString("lastError", "");
            if (!lastError.isEmpty() && MessengerOutboxPolicy.isRetryable(messageStatus))
                bubble.addView(text("Última tentativa: " + lastError, 10, MUTED, false));
            if (MessengerLocalState.SAVED_LOCAL.equals(localState)) {
                Button read = new Button(host);
                read.setText("Marcar como lida localmente");
                read.setAllCaps(false);
                read.setOnClickListener(v -> markMessageRead(item.optString("messageId", "")));
                bubble.addView(read);
            }
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = dp(9);
            messageList.addView(bubble, lp);
        }
        if (visible == 0) {
            TextView empty = text("Esta conversa ainda não tem mensagens.", 14, MUTED, false);
            empty.setPadding(0, dp(18), 0, dp(18));
            messageList.addView(empty);
        }
    }

    private void markMessageRead(String messageId) {
        if (messageId == null || messageId.trim().isEmpty()) return;
        JSONArray all = readMessages();
        try {
            for (int i = 0; i < all.length(); i++) {
                JSONObject item = all.optJSONObject(i);
                if (item != null && messageId.equals(item.optString("messageId"))) {
                    item.put("localState", MessengerLocalState.READ_LOCAL);
                    break;
                }
            }
            prefs().edit().putString(KEY_MESSAGES, all.toString()).apply();
            renderMessages();
        } catch (JSONException error) {
            Toast.makeText(host, "Não foi possível marcar a mensagem como lida localmente.", Toast.LENGTH_LONG).show();
        }
    }

    private void confirmClear() {
        new android.app.AlertDialog.Builder(host)
                .setTitle("Apagar mensagens desta conversa?")
                .setMessage("Somente as mensagens locais desta conversa serão removidas. As outras conversas permanecem.")
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Apagar", (dialog, which) -> {
                    JSONArray all = readMessages();
                    JSONArray kept = new JSONArray();
                    for (int i = 0; i < all.length(); i++) {
                        JSONObject item = all.optJSONObject(i);
                        if (item != null && !selectedConversationId.equals(item.optString("conversationId")))
                            kept.put(item);
                    }
                    prefs().edit().putString(KEY_MESSAGES, kept.toString()).apply();
                    JSONArray transport = readArray(KEY_TRANSPORT_RECORDS);
                    JSONArray keptTransport = new JSONArray();
                    for (int i = 0; i < transport.length(); i++) {
                        JSONObject item = transport.optJSONObject(i);
                        if (item != null && !selectedConversationId.equals(item.optString("conversationId"))) {
                            keptTransport.put(item);
                        }
                    }
                    prefs().edit().putString(KEY_TRANSPORT_RECORDS, keptTransport.toString()).apply();
                    renderMessages();
                    renderTransportSummary();
                }).show();
    }

    private android.content.SharedPreferences prefs() {
        return host.getSharedPreferences(PREFS, android.content.Context.MODE_PRIVATE);
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView view = new TextView(host);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        if (bold) view.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        view.setPadding(0, dp(3), 0, dp(3));
        return view;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
