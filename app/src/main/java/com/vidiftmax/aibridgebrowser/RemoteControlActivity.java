package com.vidiftmax.aibridgebrowser;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.provider.Settings;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.vidiftmax.aibridgebrowser.remote.RemoteAccessibilityService;
import com.vidiftmax.aibridgebrowser.remote.RemoteAudioSignalingClient;
import com.vidiftmax.aibridgebrowser.remote.WebRtcAudioCall;
import com.vidiftmax.aibridgebrowser.remote.RemoteControlRelayClient;
import com.vidiftmax.aibridgebrowser.remote.RemoteSessionManager;
import com.vidiftmax.aibridgebrowser.remote.RemoteSessionState;

import org.json.JSONObject;

/**
 * Local safety console. Network pairing is metadata-only; remote commands are not executed.
 */
public final class RemoteControlActivity extends Activity {
    private static final int BG = 0xFF101827;
    private static final int SURFACE = 0xFF1B293B;
    private static final int ACCENT = 0xFFD4B470;
    private static final int TEXT = 0xFFF4F7FB;
    private static final int MUTED = 0xFFB5C2D1;
    private static final String RELAY_PREFS = "remote_control_relay_v1";
    private static final String RELAY_URL = "base_url";
    private static final String PAIRING_ID = "pairing_id";
    private static final int REQUEST_RECORD_AUDIO = 7401;
    private WebRtcAudioCall audioCall;
    private boolean audioMuted;
    private boolean checkingAudioApproval;
    private boolean activityResumed;
    private long audioApprovalRequestGeneration;
    private long pendingAudioPermissionGeneration;
    private long serverAudioExpiresAtMillis;

    private TextView stateView;
    private TextView serviceView;
    private TextView explanationView;
    private TextView relayView;
    private RemoteSessionManager manager;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        manager = RemoteAccessibilityService.sessionManager();
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(BG);
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(20), dp(20), dp(20), dp(28));
        scroll.addView(page);

        page.addView(label("AI BRIDGE BROWSER  ·  SEGURANÇA", 11, ACCENT, true));
        TextView title = label("Controle remoto", 29, TEXT, true);
        title.setPadding(0, dp(8), 0, dp(4));
        page.addView(title);
        page.addView(label("Central local de pareamento, aprovação e emergência", 14, MUTED, false));

        LinearLayout status = card();
        status.addView(label("ESTADO LOCAL DA SESSÃO", 11, ACCENT, true));
        stateView = label("", 18, TEXT, true);
        status.addView(stateView);
        serviceView = label("", 13, MUTED, false);
        status.addView(serviceView);
        page.addView(status);

        LinearLayout relayCard = card();
        relayCard.addView(label("RELAY DE PAREAMENTO", 11, ACCENT, true));
        relayView = label("", 13, TEXT, false);
        relayCard.addView(relayView);
        page.addView(relayCard);

        Button configure = button("Configurar endereço HTTPS do relay");
        configure.setOnClickListener(v -> configureRelay());
        page.addView(configure);

        Button create = button("Criar código de pareamento");
        create.setOnClickListener(v -> createPairing());
        page.addView(create);

        Button check = button("Verificar solicitação e pedir aprovação");
        check.setOnClickListener(v -> checkApproval());
        page.addView(check);

        Button startAudio = button("Iniciar áudio · aguardar operador");
        startAudio.setOnClickListener(v -> requestAudioPermissionAndStart());
        page.addView(startAudio);
        Button muteAudio = button("Silenciar / reativar microfone");
        muteAudio.setOnClickListener(v -> toggleAudioMute());
        page.addView(muteAudio);
        Button endAudio = button("Encerrar chamada de áudio");
        endAudio.setOnClickListener(v -> endAudioCall());
        page.addView(endAudio);

        LinearLayout notice = card();
        notice.addView(label("LIMITES DE SEGURANÇA", 12, ACCENT, true));
        explanationView = label(
                "O relay troca apenas metadados. O áudio WebRTC P2P usa o cliente operador incluído nesta versão e só começa após aprovação local e toque explícito nos dois aparelhos. Chamadas reais ainda não foram validadas. Não há captura de tela nem execução de comandos remotos.",
                13, TEXT, false);
        notice.addView(explanationView);
        page.addView(notice);

        Button prepare = button("Preparar pareamento apenas local");
        prepare.setOnClickListener(v -> {
            try {
                manager.beginPairing();
                refreshStatus();
                Toast.makeText(this, "Estado local preparado. Nenhum código foi criado.", Toast.LENGTH_LONG).show();
            } catch (IllegalStateException error) {
                Toast.makeText(this, "Não foi possível preparar: " + error.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
        page.addView(prepare);

        Button stop = button("PARAR AGORA · interromper sessão");
        stop.setOnClickListener(v -> stopPairing());
        page.addView(stop);

        Button revoke = button("Revogar autorização");
        revoke.setOnClickListener(v -> revokePairing());
        page.addView(revoke);

        Button accessibility = button("Abrir configurações de acessibilidade");
        accessibility.setOnClickListener(v -> new android.app.AlertDialog.Builder(this)
                .setTitle("Permissão do Android")
                .setMessage("O serviço não será ativado automaticamente. A ativação concede poderes sensíveis. Só prossiga depois de revisar e confiar no código.")
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Abrir configurações", (dialog, which) ->
                        startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)))
                .show());
        page.addView(accessibility);

        Button back = button("Voltar");
        back.setOnClickListener(v -> finish());
        page.addView(back);

        page.addView(label(
                "Ainda não implementado: recebimento/execução de comandos e captura de tela. O cliente operador de áudio está incluído, mas a chamada ponta a ponta ainda depende do Worker/D1 implantado e de teste físico em dois aparelhos.",
                12, MUTED, false));
        setContentView(scroll);
        refreshStatus();
    }

    @Override protected void onStop() {
        activityResumed = false;
        audioApprovalRequestGeneration++;
        endAudioCall();
        super.onStop();
    }

    @Override protected void onDestroy() {
        audioApprovalRequestGeneration++;
        endAudioCall();
        super.onDestroy();
    }

    @Override public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_RECORD_AUDIO) {
            if (pendingAudioPermissionGeneration == 0L
                    || pendingAudioPermissionGeneration != audioApprovalRequestGeneration) return;
            pendingAudioPermissionGeneration = 0L;
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                requestAudioPermissionAndStart();
            } else {
                Toast.makeText(this, "Microfone não autorizado. Nenhuma chamada foi iniciada.", Toast.LENGTH_LONG).show();
            }
        }
    }

    @Override protected void onResume() {
        super.onResume();
        activityResumed = true;
        refreshStatus();
    }

    private void configureRelay() {
        EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setInputType(android.text.InputType.TYPE_CLASS_TEXT |
                android.text.InputType.TYPE_TEXT_VARIATION_URI);
        input.setHint("https://seu-worker.workers.dev");
        input.setText(getRelayPreferences().getString(RELAY_URL, ""));
        new android.app.AlertDialog.Builder(this)
                .setTitle("Endereço do relay")
                .setMessage("Informe a URL HTTPS do Worker de controle remoto. Não cole tokens aqui.")
                .setView(input)
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Salvar", (dialog, which) -> {
                    try {
                        String normalized = validateRelayUrl(input.getText().toString());
                        getRelayPreferences().edit().putString(RELAY_URL, normalized).apply();
                        refreshStatus();
                    } catch (IllegalArgumentException invalid) {
                        Toast.makeText(this, invalid.getMessage(), Toast.LENGTH_LONG).show();
                    }
                }).show();
    }

    private void createPairing() {
        final RemoteControlRelayClient client;
        try {
            if (manager.state() != RemoteSessionState.PAIRING) manager.beginPairing();
            client = relayClient();
        } catch (Exception error) {
            Toast.makeText(this, safeMessage(error), Toast.LENGTH_LONG).show();
            refreshStatus();
            return;
        }
        relayView.setText("Criando código de uso único…");
        client.createPairing(new RemoteControlRelayClient.Callback() {
            @Override public void onResult(JSONObject response) {
                String id = response.optString("pairingId", "");
                String code = response.optString("pairingCode", "");
                if (id.isEmpty() || code.isEmpty()) {
                    relayView.setText("Resposta incompleta. Nenhum pareamento foi considerado válido.");
                    return;
                }
                getRelayPreferences().edit().putString(PAIRING_ID, id).apply();
                relayView.setText("Código criado · expira em 120 segundos · aguardando outro participante.");
                new android.app.AlertDialog.Builder(RemoteControlActivity.this)
                        .setTitle("Código de pareamento · uso único")
                        .setMessage(code + "\n\nCompartilhe este código somente com o operador autorizado. Ele expira em 2 minutos. O código não concede controle: ainda será necessária sua aprovação neste tablet.")
                        .setPositiveButton("Entendi", null).show();
                refreshStatus();
            }
            @Override public void onError(String message) {
                relayView.setText(message);
                manager.stop();
                refreshStatus();
            }
        });
    }

    private void checkApproval() {
        String id = getRelayPreferences().getString(PAIRING_ID, null);
        if (id == null) {
            Toast.makeText(this, "Crie primeiro um código de pareamento.", Toast.LENGTH_SHORT).show();
            return;
        }
        final RemoteControlRelayClient client;
        try { client = relayClient(); }
        catch (Exception error) {
            Toast.makeText(this, safeMessage(error), Toast.LENGTH_LONG).show();
            return;
        }
        relayView.setText("Verificando solicitação autenticada…");
        client.pollApproval(id, new RemoteControlRelayClient.Callback() {
            @Override public void onResult(JSONObject response) {
                if (!response.optBoolean("approvalRequired", false)
                        || !"WAITING_FOR_LOCAL_APPROVAL".equals(response.optString("state"))) {
                    relayView.setText("Estado do relay: " + response.optString("state", "desconhecido"));
                    return;
                }
                try {
                    if (manager.state() == RemoteSessionState.PAIRING) {
                        manager.requestLocalApproval(id, System.currentTimeMillis() + 600_000L);
                    } else if (manager.state() != RemoteSessionState.WAITING_FOR_LOCAL_APPROVAL) {
                        throw new IllegalStateException("Reinicie o pareamento local antes de aprovar.");
                    }
                } catch (Exception invalidState) {
                    relayView.setText("Aprovação bloqueada: " + safeMessage(invalidState));
                    return;
                }
                String fingerprint = response.optString("operatorFingerprint", "indisponível");
                new android.app.AlertDialog.Builder(RemoteControlActivity.this)
                        .setTitle("Aprovar operador neste tablet?")
                        .setMessage("Identificador parcial do operador: " + fingerprint
                                + "\n\nAprovar libera somente a sessão de 10 minutos no relay. Esta versão ainda não executa comandos nem transmite a tela.")
                        .setNegativeButton("Recusar", (dialog, which) -> {
                            manager.stop();
                            client.stop(id, ignoredCallback());
                            relayView.setText("Solicitação recusada e sessão local parada.");
                            refreshStatus();
                        })
                        .setPositiveButton("Aprovar neste tablet", (dialog, which) ->
                                approveAfterLocalTap(client, id))
                        .show();
            }
            @Override public void onError(String message) { relayView.setText(message); }
        });
    }

    private void approveAfterLocalTap(RemoteControlRelayClient client, String id) {
        relayView.setText("Enviando aprovação explícita…");
        client.approveLocallyAfterConfirmation(id, new RemoteControlRelayClient.Callback() {
            @Override public void onResult(JSONObject response) {
                try {
                    if (!"ACTIVE".equals(response.optString("state"))) {
                        throw new IllegalStateException("O relay não confirmou a sessão.");
                    }
                    manager.approveLocally();
                    relayView.setText("Aprovado localmente · sessão de 10 minutos · execução de comandos ainda bloqueada.");
                    refreshStatus();
                } catch (Exception failure) {
                    manager.stop();
                    client.stop(id, ignoredCallback());
                    relayView.setText("Falha na confirmação local. Sessão parada por segurança.");
                    refreshStatus();
                }
            }
            @Override public void onError(String message) {
                manager.stop();
                relayView.setText(message);
                refreshStatus();
            }
        });
    }

    private void requestAudioPermissionAndStart() {
        if (audioCall != null) {
            Toast.makeText(this, "Já existe uma chamada de áudio nesta tela.", Toast.LENGTH_SHORT).show();
            return;
        }
        if (checkingAudioApproval) return;
        String id = getRelayPreferences().getString(PAIRING_ID, null);
        boolean localActive = id != null
                && manager.isActiveForSession(id, System.currentTimeMillis());
        if (!com.vidiftmax.aibridgebrowser.remote.RemoteAudioSignalPolicy
                .isMicrophonePermissionEligible(id, localActive)) {
            Toast.makeText(this, "Aprove primeiro a sessão exata de pareamento.", Toast.LENGTH_LONG).show();
            return;
        }
        final RemoteControlRelayClient client;
        try {
            client = relayClient();
        } catch (Exception error) {
            Toast.makeText(this, safeMessage(error), Toast.LENGTH_LONG).show();
            return;
        }

        // Local approval is necessary but not sufficient: confirm the live server lease
        // before showing the microphone prompt and again after Android returns its result.
        checkingAudioApproval = true;
        final long requestGeneration = ++audioApprovalRequestGeneration;
        serverAudioExpiresAtMillis = 0L;
        relayView.setText("Confirmando no relay a aprovação atual do tablet…");
        client.getStatus(id, new RemoteControlRelayClient.Callback() {
            @Override public void onResult(JSONObject response) {
                if (requestGeneration != audioApprovalRequestGeneration
                        || !activityResumed || isFinishing() || isDestroyed()) return;
                checkingAudioApproval = false;
                String state = response.optString("state", "UNKNOWN");
                long expiresAt = response.optLong("expiresAt", 0L) * 1000L;
                long now = System.currentTimeMillis();
                if (!com.vidiftmax.aibridgebrowser.remote.RemoteAudioSignalPolicy
                        .isServerApprovalActive(response.optString("pairingId", null), id,
                                state, expiresAt, now)
                        || !manager.isActiveForSession(id, now)) {
                    serverAudioExpiresAtMillis = 0L;
                    manager.stop();
                    relayView.setText("Microfone bloqueado: o relay não confirma uma sessão ACTIVE e válida (" + state + ").");
                    return;
                }
                serverAudioExpiresAtMillis = expiresAt;
                if (checkSelfPermission(Manifest.permission.RECORD_AUDIO)
                        != PackageManager.PERMISSION_GRANTED) {
                    relayView.setText("Sessão confirmada. Aguardando sua autorização explícita para o microfone…");
                    pendingAudioPermissionGeneration = requestGeneration;
                    requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, REQUEST_RECORD_AUDIO);
                    return;
                }
                startAudioAfterPermission();
            }

            @Override public void onError(String message) {
                if (requestGeneration == audioApprovalRequestGeneration
                        && activityResumed && !isFinishing() && !isDestroyed()) {
                    checkingAudioApproval = false;
                    serverAudioExpiresAtMillis = 0L;
                    relayView.setText("Microfone bloqueado: não foi possível confirmar a aprovação atual. " + message);
                }
            }
        });
    }

    private void startAudioAfterPermission() {
        String id = getRelayPreferences().getString(PAIRING_ID, null);
        String base = getRelayPreferences().getString(RELAY_URL, null);
        long now = System.currentTimeMillis();
        if (id == null || base == null || serverAudioExpiresAtMillis <= now
                || !manager.isActiveForSession(id, now)) {
            serverAudioExpiresAtMillis = 0L;
            Toast.makeText(this, "Aprovação do relay expirada ou indisponível. Verifique novamente.", Toast.LENGTH_LONG).show();
            return;
        }
        try {
            String token = new AiPhoneCredentialVault().load(this);
            if (token == null || token.isEmpty()) throw new IllegalStateException("Credencial AI-PHONE ausente.");
            RemoteAudioSignalingClient client = new RemoteAudioSignalingClient(this, base, token, id, manager);
            audioMuted = false;
            audioCall = new WebRtcAudioCall(this, manager, id, client, new WebRtcAudioCall.Listener() {
                @Override public void onState(String state) {
                    if ("AUDIO_FOCUS_LOST_MIC_MUTED".equals(state)) audioMuted = true;
                    relayView.setText("Áudio: " + state + " · sem gravação");
                    if ("ENDED".equals(state) || "FAILED".equals(state)) audioCall = null;
                }
                @Override public void onError(String message) {
                    Toast.makeText(RemoteControlActivity.this, message, Toast.LENGTH_LONG).show();
                }
            });
            audioCall.startAsAnswerer();
        } catch (Exception error) {
            endAudioCall();
            Toast.makeText(this, safeMessage(error), Toast.LENGTH_LONG).show();
        }
    }

    private void toggleAudioMute() {
        if (audioCall == null) {
            Toast.makeText(this, "Nenhuma chamada de áudio ativa.", Toast.LENGTH_SHORT).show();
            return;
        }
        audioMuted = !audioMuted;
        audioCall.setMuted(audioMuted);
    }

    private void endAudioCall() {
        audioApprovalRequestGeneration++;
        pendingAudioPermissionGeneration = 0L;
        serverAudioExpiresAtMillis = 0L;
        checkingAudioApproval = false;
        WebRtcAudioCall call = audioCall;
        audioCall = null;
        audioMuted = false;
        if (call != null) {
            call.close();
            // Leaving the foreground must terminate the server lease too, so the
            // remote operator cannot keep its microphone session alive if HANGUP is lost.
            manager.stop();
            String id = getRelayPreferences().getString(PAIRING_ID, null);
            try {
                if (id != null) relayClient().stop(id, ignoredCallback());
            } catch (Exception ignored) {
                // Local media and local session are already stopped.
            }
        }
    }

    private void stopPairing() {
        endAudioCall();
        manager.stop();
        String id = getRelayPreferences().getString(PAIRING_ID, null);
        try {
            if (id != null) relayClient().stop(id, ignoredCallback());
        } catch (Exception ignored) { /* Local STOP remains effective if the network is unavailable. */ }
        relayView.setText("STOP local aplicado. A confirmação no servidor depende da conexão.");
        refreshStatus();
    }

    private void revokePairing() {
        endAudioCall();
        manager.revoke();
        String id = getRelayPreferences().getString(PAIRING_ID, null);
        try {
            if (id != null) relayClient().revoke(id, ignoredCallback());
        } catch (Exception ignored) { /* Local revoke remains effective if the network is unavailable. */ }
        relayView.setText("Revogação local aplicada. A confirmação no servidor depende da conexão.");
        refreshStatus();
    }

    private RemoteControlRelayClient relayClient() throws Exception {
        String base = getRelayPreferences().getString(RELAY_URL, null);
        if (base == null) throw new IllegalArgumentException("Configure primeiro o endereço HTTPS do relay.");
        String token = new AiPhoneCredentialVault().load(this);
        if (token == null || token.isEmpty()) {
            throw new IllegalArgumentException("Credencial AI-PHONE ausente. Configure a conexão autenticada primeiro.");
        }
        return new RemoteControlRelayClient(base, token);
    }

    private RemoteControlRelayClient.Callback ignoredCallback() {
        return new RemoteControlRelayClient.Callback() {
            @Override public void onResult(JSONObject response) { }
            @Override public void onError(String message) { }
        };
    }

    private android.content.SharedPreferences getRelayPreferences() {
        return getSharedPreferences(RELAY_PREFS, MODE_PRIVATE);
    }

    private String validateRelayUrl(String value) {
        return com.vidiftmax.aibridgebrowser.remote.RemoteControlRelayConfig.normalizeHttpsBaseUrl(value);
    }

    private String safeMessage(Exception error) {
        return error.getMessage() == null ? "Configuração indisponível." : error.getMessage();
    }

    private void refreshStatus() {
        if (stateView == null || manager == null) return;
        RemoteSessionState state = manager.state();
        stateView.setText(state.name());
        serviceView.setText(isAccessibilityEnabled()
                ? "Acessibilidade habilitada · comandos remotos continuam bloqueados nesta versão"
                : "Acessibilidade desabilitada · nenhuma permissão foi solicitada");
        String relay = getRelayPreferences().getString(RELAY_URL, null);
        relayView.setText(relay == null ? "URL do relay não configurada."
                : "Relay configurado: " + relay + " · sem implantação/validação de conexão nesta tela.");
        if (state == RemoteSessionState.ACTIVE) {
            explanationView.setText("Aprovação local e estado ACTIVE confirmados. Comandos e captura de tela continuam desativados. O áudio só inicia após toque explícito e permissão do microfone.");
        }
    }

    private boolean isAccessibilityEnabled() {
        String enabled = Settings.Secure.getString(getContentResolver(),
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        if (enabled == null) return false;
        String expected = new android.content.ComponentName(this,
                RemoteAccessibilityService.class).flattenToString();
        for (String component : enabled.split(":")) if (expected.equalsIgnoreCase(component)) return true;
        return false;
    }

    private LinearLayout card() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(16), dp(14), dp(16), dp(14));
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(SURFACE);
        shape.setCornerRadius(dp(16));
        box.setBackground(shape);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(12);
        box.setLayoutParams(lp);
        return box;
    }

    private TextView label(String text, int size, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextSize(size);
        view.setTextColor(color);
        if (bold) view.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        view.setPadding(0, dp(3), 0, dp(3));
        return view;
    }

    private Button button(String text) {
        Button button = new Button(this);
        button.setText(text);
        button.setAllCaps(false);
        button.setTextSize(14);
        button.setMinHeight(dp(50));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(8);
        button.setLayoutParams(lp);
        return button;
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }
}
