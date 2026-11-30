package com.vidiftmax.aibridgebrowser;

import android.Manifest;
import android.app.Activity;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.vidiftmax.aibridgebrowser.remote.RemoteAudioSignalingClient;
import com.vidiftmax.aibridgebrowser.remote.RemoteControlRelayClient;
import com.vidiftmax.aibridgebrowser.remote.RemoteControlRelayConfig;
import com.vidiftmax.aibridgebrowser.remote.RemoteSessionManager;
import com.vidiftmax.aibridgebrowser.remote.WebRtcAudioCall;

import org.json.JSONObject;

/** Operator-side audio-only client. No screen-control commands are exposed here. */
public final class OperatorAudioActivity extends Activity {
    private static final int BG = 0xFF101827;
    private static final int SURFACE = 0xFF1B293B;
    private static final int ACCENT = 0xFFD4B470;
    private static final int TEXT = 0xFFF4F7FB;
    private static final int MUTED = 0xFFB5C2D1;
    private static final int REQUEST_RECORD_AUDIO = 7402;

    private EditText relayInput;
    private EditText codeInput;
    private TextView statusView;
    private String pairingId;
    private long serverExpiresAtMillis;
    private RemoteSessionManager localSession;
    private WebRtcAudioCall call;
    private boolean muted;
    private boolean checkingApprovalForStart;
    private boolean activityResumed;
    private long approvalRequestGeneration;
    private long pendingPermissionGeneration;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(BG);
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(20), dp(20), dp(20), dp(28));
        scroll.addView(page);

        page.addView(label("AI BRIDGE BROWSER  ·  OPERADOR", 11, ACCENT, true));
        page.addView(label("Conexão de áudio", 28, TEXT, true));
        page.addView(label("Use o código de uso único mostrado no tablet. O operador precisa de uma credencial AI-PHONE própria.", 14, MUTED, false));

        LinearLayout card = card();
        card.addView(label("ENDEREÇO HTTPS DO RELAY", 11, ACCENT, true));
        relayInput = new EditText(this);
        relayInput.setSingleLine(true);
        relayInput.setTextColor(TEXT);
        relayInput.setHintTextColor(MUTED);
        relayInput.setHint("https://seu-worker.workers.dev");
        card.addView(relayInput);
        card.addView(label("CÓDIGO DE PAREAMENTO", 11, ACCENT, true));
        codeInput = new EditText(this);
        codeInput.setSingleLine(true);
        codeInput.setTextColor(TEXT);
        codeInput.setHintTextColor(MUTED);
        codeInput.setHint("Código de 16 caracteres");
        card.addView(codeInput);
        page.addView(card);

        Button claim = button("Vincular como operador");
        claim.setOnClickListener(v -> claimPairing());
        page.addView(claim);

        Button status = button("Verificar se o tablet aprovou");
        status.setOnClickListener(v -> checkApproval());
        page.addView(status);

        Button start = button("Iniciar chamada · solicitar microfone");
        start.setOnClickListener(v -> requestPermissionAndStart());
        page.addView(start);

        Button muteButton = button("Silenciar / reativar");
        muteButton.setOnClickListener(v -> toggleMute());
        page.addView(muteButton);

        Button end = button("Encerrar chamada e sessão");
        end.setOnClickListener(v -> endCall());
        page.addView(end);

        LinearLayout info = card();
        info.addView(label("ESTADO", 11, ACCENT, true));
        statusView = label("Aguardando código de pareamento.", 14, TEXT, false);
        info.addView(statusView);
        info.addView(label("Áudio P2P usa STUN público gratuito. O endereço IP público pode ficar visível ao outro participante. Sem TURN pago, gravação ou transcrição.", 12, MUTED, false));
        page.addView(info);

        Button back = button("Voltar");
        back.setOnClickListener(v -> finish());
        page.addView(back);
        setContentView(scroll);
    }

    private void claimPairing() {
        final RemoteControlRelayClient client;
        try { client = relayClient(); }
        catch (Exception error) { showError(error); return; }
        String code = codeInput.getText().toString().trim();
        statusView.setText("Validando código e vinculando identidade do operador…");
        try {
            client.claimPairingCode(code, new RemoteControlRelayClient.Callback() {
                @Override public void onResult(JSONObject response) {
                    pairingId = response.optString("pairingId", null);
                    if (pairingId == null || pairingId.isEmpty()) {
                        statusView.setText("Resposta inválida do relay.");
                        return;
                    }
                    statusView.setText("Código aceito. Aguarde a aprovação explícita no tablet e depois verifique o estado.");
                }
                @Override public void onError(String message) { statusView.setText(message); }
            });
        } catch (Exception invalid) { showError(invalid); }
    }

    private void checkApproval() {
        if (pairingId == null) {
            statusView.setText("Vincule primeiro o código do tablet.");
            return;
        }
        final RemoteControlRelayClient client;
        try { client = relayClient(); }
        catch (Exception error) { showError(error); return; }
        statusView.setText("Consultando o estado da sessão…");
        client.getStatus(pairingId, new RemoteControlRelayClient.Callback() {
            @Override public void onResult(JSONObject response) {
                String state = response.optString("state", "UNKNOWN");
                long expiresAt = response.optLong("expiresAt", 0L) * 1000L;
                serverExpiresAtMillis = "ACTIVE".equals(state)
                        && expiresAt > System.currentTimeMillis() ? expiresAt : 0L;
                if (serverExpiresAtMillis > 0L) {
                    statusView.setText("Tablet aprovou. Toque em Iniciar chamada para solicitar o microfone.");
                } else {
                    statusView.setText("Sessão ainda não ativa: " + state);
                }
            }
            @Override public void onError(String message) { statusView.setText(message); }
        });
    }

    private void requestPermissionAndStart() {
        if (call != null) {
            statusView.setText("Já existe uma chamada nesta tela.");
            return;
        }
        if (pairingId == null) {
            statusView.setText("Vincule primeiro o código do tablet.");
            return;
        }
        if (checkingApprovalForStart) return;

        // Never trust the previously displayed approval state for microphone capture.
        // Re-query the authenticated relay immediately before showing the permission prompt
        // and again after the user responds to that prompt.
        checkingApprovalForStart = true;
        final long requestGeneration = ++approvalRequestGeneration;
        serverExpiresAtMillis = 0L;
        statusView.setText("Confirmando novamente no relay se o tablet mantém a aprovação…");
        final RemoteControlRelayClient client;
        try {
            client = relayClient();
        } catch (Exception error) {
            checkingApprovalForStart = false;
            showError(error);
            return;
        }
        client.getStatus(pairingId, new RemoteControlRelayClient.Callback() {
            @Override public void onResult(JSONObject response) {
                if (requestGeneration != approvalRequestGeneration
                        || !activityResumed || isFinishing() || isDestroyed()) return;
                checkingApprovalForStart = false;
                String state = response.optString("state", "UNKNOWN");
                long expiresAt = response.optLong("expiresAt", 0L) * 1000L;
                if (!com.vidiftmax.aibridgebrowser.remote.RemoteAudioSignalPolicy
                        .isServerApprovalActive(response.optString("pairingId", null), pairingId,
                                state, expiresAt, System.currentTimeMillis())) {
                    serverExpiresAtMillis = 0L;
                    statusView.setText("Microfone bloqueado: o relay não confirma uma sessão ACTIVE e válida (" + state + ").");
                    return;
                }
                serverExpiresAtMillis = expiresAt;
                if (checkSelfPermission(Manifest.permission.RECORD_AUDIO)
                        != PackageManager.PERMISSION_GRANTED) {
                    statusView.setText("Sessão confirmada. Aguardando sua autorização explícita para o microfone…");
                    pendingPermissionGeneration = requestGeneration;
                    requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, REQUEST_RECORD_AUDIO);
                    return;
                }
                startAfterPermission();
            }

            @Override public void onError(String message) {
                if (requestGeneration == approvalRequestGeneration
                        && activityResumed && !isFinishing() && !isDestroyed()) {
                    checkingApprovalForStart = false;
                    serverExpiresAtMillis = 0L;
                    statusView.setText("Microfone bloqueado: não foi possível confirmar a aprovação atual. " + message);
                }
            }
        });
    }

    private void startAfterPermission() {
        if (pairingId == null || serverExpiresAtMillis <= System.currentTimeMillis()) {
            statusView.setText("A sessão expirou. Verifique novamente.");
            return;
        }
        try {
            String token = new AiPhoneCredentialVault().load(this);
            if (token == null || token.isEmpty()) throw new IllegalStateException("Credencial AI-PHONE ausente.");
            localSession = new RemoteSessionManager();
            localSession.beginPairing();
            localSession.requestLocalApproval(pairingId, serverExpiresAtMillis);
            localSession.approveLocally();
            String base = RemoteControlRelayConfig.normalizeHttpsBaseUrl(relayInput.getText().toString());
            RemoteAudioSignalingClient signaling = new RemoteAudioSignalingClient(
                    this, base, token, pairingId, localSession);
            call = new WebRtcAudioCall(this, localSession, pairingId, signaling,
                    new WebRtcAudioCall.Listener() {
                        @Override public void onState(String state) {
                            if ("AUDIO_FOCUS_LOST_MIC_MUTED".equals(state)) muted = true;
                            statusView.setText("Chamada: " + state + " · sem gravação");
                            if ("REMOTE_SESSION_ENDED".equals(state)) serverExpiresAtMillis = 0L;
                            if ("ENDED".equals(state) || "FAILED".equals(state)) call = null;
                        }
                        @Override public void onError(String message) {
                            Toast.makeText(OperatorAudioActivity.this, message, Toast.LENGTH_LONG).show();
                        }
                    });
            muted = false;
            call.startAsOfferer();
        } catch (Exception error) {
            endCall();
            showError(error);
        }
    }

    @Override public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_RECORD_AUDIO) {
            if (pendingPermissionGeneration == 0L
                    || pendingPermissionGeneration != approvalRequestGeneration) return;
            pendingPermissionGeneration = 0L;
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                // Permission can take time; revalidate server approval after the prompt.
                requestPermissionAndStart();
            } else {
                statusView.setText("Microfone não autorizado. Nenhuma chamada foi iniciada.");
            }
        }
    }

    private void toggleMute() {
        if (call == null) { statusView.setText("Nenhuma chamada ativa."); return; }
        muted = !muted;
        call.setMuted(muted);
    }

    private void endCall() {
        approvalRequestGeneration++;
        pendingPermissionGeneration = 0L;
        checkingApprovalForStart = false;
        serverExpiresAtMillis = 0L;
        WebRtcAudioCall active = call;
        call = null;
        muted = false;
        if (active != null) {
            active.close();
            // The local session is stopped immediately below, so also stop the server lease
            // independently; this guarantees the tablet closes even if AUDIO_HANGUP races.
            serverExpiresAtMillis = 0L;
            if (pairingId != null && relayInput != null) {
                try {
                    relayClient().stop(pairingId, new RemoteControlRelayClient.Callback() {
                        @Override public void onResult(JSONObject response) { }
                        @Override public void onError(String message) { }
                    });
                } catch (Exception ignored) { /* Local media is already closed. */ }
            }
        }
        if (localSession != null) localSession.stop();
        localSession = null;
    }

    @Override protected void onStop() {
        activityResumed = false;
        approvalRequestGeneration++;
        checkingApprovalForStart = false;
        serverExpiresAtMillis = 0L;
        endCall();
        super.onStop();
    }

    @Override protected void onResume() {
        super.onResume();
        activityResumed = true;
    }

    @Override protected void onDestroy() {
        approvalRequestGeneration++;
        endCall();
        super.onDestroy();
    }

    private RemoteControlRelayClient relayClient() throws Exception {
        String base = RemoteControlRelayConfig.normalizeHttpsBaseUrl(relayInput.getText().toString());
        String token = new AiPhoneCredentialVault().load(this);
        if (token == null || token.isEmpty()) throw new IllegalStateException("Credencial AI-PHONE ausente.");
        return new RemoteControlRelayClient(base, token);
    }

    private void showError(Exception error) {
        statusView.setText(error.getMessage() == null ? "Operação indisponível." : error.getMessage());
    }

    private LinearLayout card() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(16), dp(14), dp(16), dp(14));
        android.graphics.drawable.GradientDrawable shape = new android.graphics.drawable.GradientDrawable();
        shape.setColor(SURFACE);
        shape.setCornerRadius(dp(16));
        box.setBackground(shape);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(12);
        box.setLayoutParams(lp);
        return box;
    }

    private TextView label(String value, int size, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        if (bold) view.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        view.setPadding(0, dp(4), 0, dp(4));
        return view;
    }

    private Button button(String value) {
        Button button = new Button(this);
        button.setText(value);
        button.setAllCaps(false);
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
