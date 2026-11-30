package com.vidiftmax.tabletremotecontrol;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.KeyguardManager;
import android.content.Intent;
import android.media.projection.MediaProjectionManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.graphics.Color;
import android.text.InputType;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.vidiftmax.tabletremotecontrol.remote.AndroidKeystoreRelayCredentials;
import com.vidiftmax.tabletremotecontrol.remote.RemoteControlRelayClient;
import com.vidiftmax.tabletremotecontrol.remote.RemoteCommandPoller;
import com.vidiftmax.tabletremotecontrol.remote.RemoteSessionGuard;
import com.vidiftmax.tabletremotecontrol.remote.RemoteSessionGuardRegistry;
import com.vidiftmax.tabletremotecontrol.remote.RelaySetupStore;
import com.vidiftmax.tabletremotecontrol.LocalRemoteControlSwitch;
import com.vidiftmax.tabletremotecontrol.OwnerCredentialConfirmation;

import org.json.JSONObject;

/**
 * Standalone owner console. Credentials are entered locally and encrypted by
 * Android Keystore; the app never logs or displays the bearer token.
 */
public final class MainActivity extends Activity {
    private static final int REQUEST_SCREEN_CAPTURE = 7101;
    private static final int REQUEST_OWNER_APPROVAL_AUTH = 7102;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private TextView status;
    private EditText relayUrlInput;
    private EditText tokenInput;
    private MediaProjectionManager projectionManager;
    private RelaySetupStore setupStore;
    private AndroidKeystoreRelayCredentials credentials;
    private RemoteControlRelayClient relayClient;
    private RemoteCommandPoller commandPoller;
    private RemoteSessionGuard sessionGuard;
    private String pairingId;
    private long sessionExpiresAt;
    private long sessionExpiresIn;
    private boolean polling;
    private boolean approvalPromptShown;
    private boolean floatingControlRequested;
    private String pendingOwnerApprovalPairingId;

    private final Runnable approvalPoll = new Runnable() {
        @Override public void run() {
            if (!polling || relayClient == null || pairingId == null) return;
            final String requestedPairingId = pairingId;
            relayClient.pollApproval(requestedPairingId, new RemoteControlRelayClient.Callback() {
                @Override public void onResult(JSONObject response) {
                    // Ignore late responses from an older pairing after local state changes.
                    if (!requestedPairingId.equals(pairingId)
                            || sessionGuard.state() != RemoteSessionGuard.State.WAITING_APPROVAL) return;
                    String state = response.optString("state", "UNKNOWN");
                    if ("WAITING_FOR_LOCAL_APPROVAL".equals(state)) {
                        String fingerprint = response.optString("operatorFingerprint", "indisponível");
                        status.setText("Solicitação de pareamento recebida. Identidade do operador: "
                                + fingerprint + ". Aguardando sua aprovação explícita.");
                        if (!approvalPromptShown) {
                            approvalPromptShown = true;
                            showApprovalDialog(fingerprint);
                        }
                    } else if ("ACTIVE".equals(state)) {
                        // A process restart loses the in-memory local approval/lease guard.
                        // Never resume an already-active session without a fresh owner approval.
                        polling = false;
                        if (relayClient != null) relayClient.stop(pairingId, new RemoteControlRelayClient.Callback() {
                            @Override public void onResult(JSONObject ignored) { }
                            @Override public void onError(String ignored) { }
                        });
                        stopService(new Intent(MainActivity.this, ScreenCaptureService.class));
                        stopService(new Intent(MainActivity.this, ScreenVideoService.class));
                        status.setText("Havia uma sessão ativa antes da reabertura do app. Ela foi encerrada localmente; "
                                + "gere um novo pareamento e aprove novamente.");
                    } else if ("EXPIRED".equals(state) || "STOPPED".equals(state)
                            || "REVOKED".equals(state)) {
                        polling = false;
                        status.setText("Pareamento encerrado: " + state + ".");
                    } else if (polling) {
                        handler.postDelayed(approvalPoll, 2500);
                    }
                }
                @Override public void onError(String safeMessage) {
                    if (!requestedPairingId.equals(pairingId)
                            || sessionGuard.state() != RemoteSessionGuard.State.WAITING_APPROVAL) return;
                    status.setText(safeMessage + " A sessão permanece bloqueada.");
                    if (polling) handler.postDelayed(approvalPoll, 5000);
                }
            });
        }
    };

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        projectionManager = (MediaProjectionManager) getSystemService(MEDIA_PROJECTION_SERVICE);
        setupStore = new RelaySetupStore(this);
        credentials = new AndroidKeystoreRelayCredentials(this);
        sessionGuard = RemoteSessionGuardRegistry.shared();
        pairingId = setupStore.getPairingId();
        render();
    }

    private void render() {
        ScrollView scroll = new ScrollView(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.setPadding(dp(22), dp(30), dp(22), dp(28));
        root.setBackgroundColor(Color.rgb(13, 17, 25));

        TextView title = new TextView(this);
        title.setText("TABLET REMOTE CONTROL");
        title.setTextColor(Color.rgb(226, 190, 112));
        title.setTextSize(22);
        title.setGravity(Gravity.CENTER);
        title.setLetterSpacing(0.08f);
        root.addView(title, matchWrap());

        TextView subtitle = new TextView(this);
        subtitle.setText("Console seguro do proprietário do tablet");
        subtitle.setTextColor(Color.WHITE);
        subtitle.setTextSize(15);
        subtitle.setGravity(Gravity.CENTER);
        addTop(root, subtitle, 10);

        status = new TextView(this);
        status.setText("CONFIGURAÇÃO LOCAL. O relay ainda precisa estar implantado e possuir uma URL HTTPS válida. "
                + "Nenhum acesso remoto é ativado sem sua aprovação.");
        status.setTextColor(Color.rgb(205, 211, 222));
        status.setTextSize(14);
        status.setGravity(Gravity.CENTER);
        status.setLineSpacing(dp(5), 1.0f);
        addTop(root, status, 24);

        addSection(root, "CONTROLE RÁPIDO");
        addButton(root, "Mostrar botão flutuante ATIVAR / DESATIVAR", v -> showFloatingControl(), 8);

        addSection(root, "1. CONFIGURAÇÃO DO RELAY");
        relayUrlInput = new EditText(this);
        relayUrlInput.setSingleLine(true);
        relayUrlInput.setHint("https://seu-relay.example");
        relayUrlInput.setText(setupStore.getRelayUrl());
        relayUrlInput.setTextColor(Color.WHITE);
        relayUrlInput.setHintTextColor(Color.GRAY);
        relayUrlInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        addTop(root, relayUrlInput, 8);

        tokenInput = new EditText(this);
        tokenInput.setSingleLine(true);
        tokenInput.setHint("Credencial AI existente (não será exibida)");
        tokenInput.setTextColor(Color.WHITE);
        tokenInput.setHintTextColor(Color.GRAY);
        tokenInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        addTop(root, tokenInput, 8);

        addButton(root, "Salvar configuração segura", v -> saveConfiguration(), 12);
        addButton(root, "Apagar credencial salva", v -> clearCredential(), 8);

        addButton(root, "Operar outro tablet (modo operador)", v ->
                startActivity(new Intent(this, OperatorActivity.class)), 12);

        addSection(root, "2. PAREAMENTO");
        addButton(root, "Gerar código de pareamento", v -> createPairing(), 8);
        addButton(root, "Retomar verificação de aprovação", v -> startApprovalPolling(), 8);

        addSection(root, "3. PERMISSÕES DO ANDROID");
        addButton(root, "Autorizar transmissão de tela", v -> requestScreenCapture(), 8);
        addButton(root, "Configurar permissão de controle", v ->
                startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)), 8);

        addSection(root, "4. SEGURANÇA");
        addButton(root, "STOP — encerrar sessão e captura", v -> stopRemote(), 8);
        addButton(root, "REVOGAR pareamento", v -> revokePairing(), 8);

        TextView note = new TextView(this);
        note.setText("A transmissão WebRTC exige sessão aprovada e consentimento do Android. "
                + "O relay só troca metadados de sinalização; um visualizador autenticado do operador e o teste ponta a ponta ainda são necessários. "
                + "Nunca compartilhe sua credencial; insira-a somente nesta tela local.");
        note.setTextColor(Color.rgb(160, 170, 185));
        note.setTextSize(12);
        note.setGravity(Gravity.CENTER);
        addTop(root, note, 22);

        scroll.addView(root);
        setContentView(scroll);
    }

    private void showFloatingControl() {
        floatingControlRequested = true;
        if (!Settings.canDrawOverlays(this)) {
            status.setText("Autorize a exibição sobre outros apps para mostrar o botão flutuante. O controle permanece desativado até você tocar nele.");
            startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, android.net.Uri.parse("package:" + getPackageName())));
            return;
        }
        startService(new Intent(this, FloatingControlService.class));
        status.setText("Botão flutuante exibido. Ele começa DESATIVADO; toque nele para ativar. A aprovação e o pareamento continuam obrigatórios.");
    }

    @Override protected void onResume() {
        super.onResume();
        if (floatingControlRequested && Settings.canDrawOverlays(this)) {
            startService(new Intent(this, FloatingControlService.class));
            floatingControlRequested = false;
        }
    }

    private void saveConfiguration() {
        try {
            setupStore.saveRelayUrl(relayUrlInput.getText().toString().trim());
            String token = tokenInput.getText().toString();
            if (!token.isEmpty()) {
                credentials.storeBearerToken(token);
                tokenInput.setText("");
            } else {
                // Do not silently erase an existing credential when the field is blank.
                String existing = credentials.getBearerToken();
                if (existing == null) throw new IllegalStateException("Credential required");
            }
            relayClient = new RemoteControlRelayClient(setupStore.getRelayUrl(), credentials);
            status.setText("URL HTTPS validada e configuração salva. Credencial disponível no Android Keystore. "
                    + "Nenhum pareamento foi iniciado.");
        } catch (Exception invalid) {
            status.setText("Configuração não salva: URL inválida ou credencial ausente/inválida. "
                    + "Nenhum acesso remoto foi ativado.");
        }
    }

    private void clearCredential() {
        try {
            credentials.clear();
            tokenInput.setText("");
            relayClient = null;
            status.setText("Credencial local apagada. O relay não pode ser acessado até nova configuração.");
        } catch (Exception failure) {
            status.setText("Não foi possível confirmar a remoção segura da credencial.");
        }
    }

    private void createPairing() {
        if (!ensureRelayReady()) return;
        relayClient.createPairing(new RemoteControlRelayClient.Callback() {
            @Override public void onResult(JSONObject response) {
                pairingId = response.optString("pairingId", null);
                String code = response.optString("pairingCode", "");
                int ttl = response.optInt("expiresInSeconds", 0);
                if (pairingId == null || code.isEmpty() || ttl <= 0) {
                    status.setText("Resposta de pareamento inválida. Nenhum comando será aceito.");
                    return;
                }
                final String createdPairingId = pairingId;
                boolean localPairingClaimed = false;
                try {
                    // Claim local state before persisting; never overwrite a live/pending session.
                    sessionGuard.beginPairing(createdPairingId);
                    localPairingClaimed = true;
                    setupStore.savePairingId(createdPairingId);
                    status.setText("CÓDIGO DE PAREAMENTO (válido por " + ttl + " segundos):\n\n"
                            + code + "\n\nCompartilhe este código somente com o operador pretendido. "
                            + "A sessão ainda depende de aprovação neste tablet.");
                    approvalPromptShown = false;
                    startApprovalPolling();
                } catch (Exception failure) {
                    // If beginPairing itself refused, preserve the existing local session state.
                    if (localPairingClaimed) sessionGuard.failClosed();
                    pairingId = setupStore.getPairingId();
                    relayClient.revoke(createdPairingId, new RemoteControlRelayClient.Callback() {
                        @Override public void onResult(JSONObject ignored) { }
                        @Override public void onError(String ignored) { }
                    });
                    status.setText("Novo pareamento bloqueado ou não persistido. O pareamento remoto recém-criado foi revogado; a sessão anterior não foi substituída.");
                }
            }
            @Override public void onError(String safeMessage) { status.setText(safeMessage); }
        });
    }

    private void startApprovalPolling() {
        if (!ensureRelayReady()) return;
        if (pairingId == null) pairingId = setupStore.getPairingId();
        if (pairingId == null) {
            status.setText("Nenhum pareamento pendente. Gere um código primeiro.");
            return;
        }
        if (sessionGuard.state() == RemoteSessionGuard.State.IDLE) {
            try { sessionGuard.beginPairing(pairingId); }
            catch (Exception invalid) {
                status.setText("Referência de pareamento inválida. Gere um novo código.");
                return;
            }
        } else if (sessionGuard.state() != RemoteSessionGuard.State.WAITING_APPROVAL) {
            status.setText("Este pareamento já foi encerrado ou utilizado. Gere um novo código antes de solicitar aprovação.");
            return;
        }
        handler.removeCallbacks(approvalPoll);
        polling = true;
        approvalPoll.run();
    }

    private void showApprovalDialog(String fingerprint) {
        new AlertDialog.Builder(this)
                .setTitle("Autorizar operador remoto?")
                .setMessage("Fingerprint do operador: " + fingerprint
                        + "\n\nAprovar concede uma sessão limitada a 10 minutos. "
                        + "Aprove somente se você iniciou este pareamento e reconhece o operador.")
                .setCancelable(false)
                .setNegativeButton("RECUSAR", (dialog, which) -> revokePairing())
                .setPositiveButton("APROVAR", (dialog, which) -> requestOwnerApprovalAuthentication())
                .show();
    }

    /** Requires the Android device lock to confirm the owner's approval action. */
    private void requestOwnerApprovalAuthentication() {
        KeyguardManager keyguard = getSystemService(KeyguardManager.class);
        if (keyguard == null || !keyguard.isDeviceSecure()) {
            status.setText("Aprovação bloqueada: configure um bloqueio de tela seguro no Android.");
            approvalPromptShown = false;
            return;
        }
        if (pairingId == null) {
            status.setText("Aprovação bloqueada: pareamento não identificado.");
            approvalPromptShown = false;
            return;
        }
        pendingOwnerApprovalPairingId = pairingId;
        Intent confirmation = keyguard.createConfirmDeviceCredentialIntent(
                "Aprovar sessão remota",
                "Confirme sua identidade para o pareamento terminado em "
                        + pairingId.substring(Math.max(0, pairingId.length() - 6)) + ".");
        if (confirmation == null) {
            pendingOwnerApprovalPairingId = null;
            status.setText("Aprovação bloqueada: autenticação local indisponível.");
            approvalPromptShown = false;
            return;
        }
        try {
            startActivityForResult(confirmation, REQUEST_OWNER_APPROVAL_AUTH);
        } catch (RuntimeException unavailable) {
            pendingOwnerApprovalPairingId = null;
            approvalPromptShown = false;
            status.setText("Aprovação bloqueada: não foi possível abrir a confirmação segura do Android.");
        }
    }

    /** Called only after successful Android device-credential confirmation. */
    private void approveCurrentPairing() {
        if (relayClient == null || pairingId == null
                || sessionGuard.state() != RemoteSessionGuard.State.WAITING_APPROVAL
                || pendingOwnerApprovalPairingId == null
                || !pendingOwnerApprovalPairingId.equals(pairingId)) {
            pendingOwnerApprovalPairingId = null;
            status.setText("Aprovação cancelada: o pareamento mudou ou não está disponível.");
            return;
        }
        if (!LocalRemoteControlSwitch.isEnabled()
                || RemoteAccessibilityService.getConnectedInstance() == null) {
            pendingOwnerApprovalPairingId = null;
            status.setText("Aprovação bloqueada: ative o controle local e confirme a disponibilidade do serviço de Acessibilidade antes de aprovar.");
            approvalPromptShown = false;
            return;
        }
        final String approvedPairingId = pendingOwnerApprovalPairingId;
        // This method is reached only from RESULT_OK for the explicit APPROVE
        // dialog. The proof is exact-pairing-bound, one-use and short-lived.
        final OwnerCredentialConfirmation ownerConfirmation =
                OwnerCredentialConfirmation.issueAfterSuccessfulApproval(approvedPairingId);
        pendingOwnerApprovalPairingId = null;
        relayClient.approveAfterLocalConfirmation(approvedPairingId,
                new RemoteControlRelayClient.Callback() {
            @Override public void onResult(JSONObject response) {
                polling = false;
                long expiresAt = response.optLong("expiresAt", 0);
                long expiresInSeconds = response.optLong("expiresInSeconds", 0);
                sessionExpiresAt = expiresAt;
                sessionExpiresIn = expiresInSeconds;
                commandPoller = new RemoteCommandPoller(relayClient, pairingId, sessionGuard,
                        new RemoteCommandPoller.Listener() {
                    @Override public void onStatus(String message) { status.setText(message); }
                    @Override public void onStopped(String reason) {
                        stopService(new Intent(MainActivity.this, ScreenCaptureService.class));
                        stopService(new Intent(MainActivity.this, ScreenVideoService.class));
                        status.setText(reason + " Captura/transmissão encerrada.");
                    }
                    @Override public void onFailure(String safeMessage) {
                        stopService(new Intent(MainActivity.this, ScreenCaptureService.class));
                        stopService(new Intent(MainActivity.this, ScreenVideoService.class));
                        status.setText(safeMessage + " Captura/transmissão encerrada.");
                    }
                });
                if (commandPoller.start(expiresAt, expiresInSeconds, ownerConfirmation)) {
                    status.setText("Sessão aprovada após autenticação local. Monitoramento limitado ativo. O vídeo ainda não é transmitido.");
                } else {
                    // The relay may have approved just before a local prerequisite
                    // changed. Immediately request remote STOP and keep local guard closed.
                    sessionGuard.failClosed();
                    relayClient.stop(approvedPairingId, new RemoteControlRelayClient.Callback() {
                        @Override public void onResult(JSONObject ignored) { }
                        @Override public void onError(String ignored) { }
                    });
                    status.setText("Pré-condição local mudou durante a aprovação. STOP solicitado; sessão não iniciada.");
                }
            }
            @Override public void onError(String safeMessage) {
                status.setText(safeMessage);
                approvalPromptShown = false;
            }
        });
    }

    private void stopRemote() {
        handler.removeCallbacks(approvalPoll);
        polling = false;
        if (commandPoller != null) commandPoller.stop();
        sessionGuard.stop();
        stopService(new Intent(this, ScreenCaptureService.class));
        stopService(new Intent(this, ScreenVideoService.class));
        if (relayClient != null && pairingId != null) {
            relayClient.stop(pairingId, new RemoteControlRelayClient.Callback() {
                @Override public void onResult(JSONObject response) {
                    status.setText("STOP enviado ao relay e captura local encerrada: "
                            + response.optString("state", "STOPPED"));
                }
                @Override public void onError(String safeMessage) {
                    status.setText("STOP local executado. Relay não confirmou: " + safeMessage);
                }
            });
        } else {
            status.setText("STOP local executado. Nenhuma sessão remota configurada.");
        }
    }

    private void revokePairing() {
        handler.removeCallbacks(approvalPoll);
        polling = false;
        if (commandPoller != null) commandPoller.stop();
        sessionGuard.revoke();
        stopService(new Intent(this, ScreenCaptureService.class));
        stopService(new Intent(this, ScreenVideoService.class));
        if (relayClient == null || pairingId == null) {
            status.setText("Sem sessão configurada para revogar. STOP local continua disponível.");
            return;
        }
        relayClient.revoke(pairingId, new RemoteControlRelayClient.Callback() {
            @Override public void onResult(JSONObject response) {
                try { setupStore.clearPairingId(); } catch (Exception ignored) { }
                pairingId = null;
                status.setText("Pareamento revogado no relay: " + response.optString("state", "REVOKED"));
            }
            @Override public void onError(String safeMessage) {
                status.setText("Revogação não confirmada pelo relay: " + safeMessage);
            }
        });
    }

    private boolean ensureRelayReady() {
        if (relayClient != null) return true;
        try {
            String url = setupStore.getRelayUrl();
            if (url == null || url.isEmpty() || credentials.getBearerToken() == null) {
                status.setText("Configure uma URL HTTPS e uma credencial AI válida antes de continuar.");
                return false;
            }
            relayClient = new RemoteControlRelayClient(url, credentials);
            return true;
        } catch (Exception invalid) {
            status.setText("Relay não configurado ou credencial indisponível. Acesso remoto bloqueado.");
            return false;
        }
    }

    private void requestScreenCapture() {
        if (sessionGuard == null || sessionGuard.state() != RemoteSessionGuard.State.ACTIVE
                || pairingId == null || sessionExpiresAt <= 0 || sessionExpiresIn <= 0) {
            status.setText("A transmissão de tela exige um pareamento aprovado e uma sessão ativa.");
            return;
        }
        if (projectionManager == null) {
            status.setText("MediaProjection indisponível neste dispositivo.");
            return;
        }
        startActivityForResult(projectionManager.createScreenCaptureIntent(), REQUEST_SCREEN_CAPTURE);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQUEST_OWNER_APPROVAL_AUTH) {
            if (resultCode == RESULT_OK) {
                approveCurrentPairing();
            } else {
                pendingOwnerApprovalPairingId = null;
                approvalPromptShown = false;
                status.setText("Aprovação cancelada ou não confirmada. Nenhuma sessão foi autorizada.");
            }
            return;
        }
        if (requestCode != REQUEST_SCREEN_CAPTURE) return;
        if (resultCode != RESULT_OK || data == null) {
            status.setText("Captura não autorizada. Nenhuma tela foi capturada.");
            return;
        }
        Intent service = new Intent(this, ScreenVideoService.class);
        service.putExtra(ScreenVideoService.EXTRA_CONSENT, data);
        service.putExtra(ScreenVideoService.EXTRA_RELAY_URL, setupStore.getRelayUrl());
        service.putExtra(ScreenVideoService.EXTRA_PAIRING_ID, pairingId);
        service.putExtra(ScreenVideoService.EXTRA_EXPIRES_AT, sessionExpiresAt);
        service.putExtra(ScreenVideoService.EXTRA_EXPIRES_IN, sessionExpiresIn);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(service);
        else startService(service);
        status.setText("Consentimento do Android recebido. Inicializando transmissão WebRTC de tela.");
    }

    @Override protected void onDestroy() {
        pendingOwnerApprovalPairingId = null;
        handler.removeCallbacks(approvalPoll);
        polling = false;
        if (commandPoller != null) commandPoller.stop();
        if (sessionGuard.state() == RemoteSessionGuard.State.ACTIVE) {
            sessionGuard.failClosed();
            if (relayClient != null && pairingId != null) {
                relayClient.stop(pairingId, new RemoteControlRelayClient.Callback() {
                    @Override public void onResult(JSONObject ignored) { }
                    @Override public void onError(String ignored) { }
                });
            }
        }
        stopService(new Intent(this, ScreenCaptureService.class));
        stopService(new Intent(this, ScreenVideoService.class));
        super.onDestroy();
    }

    private void addSection(LinearLayout root, String text) {
        TextView heading = new TextView(this);
        heading.setText(text);
        heading.setTextColor(Color.rgb(226, 190, 112));
        heading.setTextSize(13);
        heading.setLetterSpacing(0.06f);
        addTop(root, heading, 24);
    }

    private void addButton(LinearLayout root, String label, android.view.View.OnClickListener action, int top) {
        Button button = new Button(this);
        button.setText(label);
        button.setAllCaps(false);
        button.setOnClickListener(action);
        addTop(root, button, top);
    }

    private void addTop(LinearLayout root, android.view.View view, int top) {
        LinearLayout.LayoutParams params = matchWrap();
        params.topMargin = dp(top);
        root.addView(view, params);
    }

    private LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
