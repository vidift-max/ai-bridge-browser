package com.vidiftmax.tabletremotecontrol;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.vidiftmax.tabletremotecontrol.remote.AndroidKeystoreRelayCredentials;
import com.vidiftmax.tabletremotecontrol.remote.AudioWebRtcSession;
import com.vidiftmax.tabletremotecontrol.remote.RemoteControlRelayClient;
import com.vidiftmax.tabletremotecontrol.remote.RelaySetupStore;
import com.vidiftmax.tabletremotecontrol.remote.ScreenWebRtcViewer;

import org.json.JSONObject;
import org.webrtc.SurfaceViewRenderer;

import java.util.concurrent.atomic.AtomicBoolean;

/** Operator-side claim, screen viewer and bounded command console. */
public final class OperatorActivity extends Activity {
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final AtomicBoolean commandInFlight = new AtomicBoolean(false);
    private static final int REQUEST_AUDIO_PERMISSION = 7201;
    private AudioWebRtcSession audioSession;
    private RelaySetupStore setupStore;
    private AndroidKeystoreRelayCredentials credentials;
    private RemoteControlRelayClient relayClient;
    private ScreenWebRtcViewer viewer;
    private String pairingId;
    private EditText relayUrlInput;
    private EditText tokenInput;
    private EditText pairingCodeInput;
    private TextView status;
    private SurfaceViewRenderer video;
    private float downX;
    private float downY;
    private long downAt;

    private final Runnable statusPoll = new Runnable() {
        @Override public void run() {
            if (relayClient == null || pairingId == null) return;
            relayClient.getStatus(pairingId, new RemoteControlRelayClient.Callback() {
                @Override public void onResult(JSONObject response) {
                    String state = response.optString("state", "UNKNOWN");
                    if ("ACTIVE".equals(state)) {
                        if (viewer == null) startViewer();
                        if (viewer == null) status.setText("Sessão ativa. Aguardando o tablet iniciar a transmissão.");
                        handler.postDelayed(statusPoll, 2000);
                    } else if ("WAITING_FOR_LOCAL_APPROVAL".equals(state)
                            || "WAITING_FOR_OPERATOR".equals(state)) {
                        status.setText("Código recebido. Aguardando aprovação explícita no tablet.");
                        handler.postDelayed(statusPoll, 2000);
                    } else {
                        stopViewer();
                        if (audioSession != null) { audioSession.hangup(); audioSession = null; }
                        status.setText("Sessão encerrada: " + state + ".");
                    }
                }
                @Override public void onError(String safeMessage) {
                    status.setText(safeMessage);
                    handler.postDelayed(statusPoll, 4000);
                }
            });
        }
    };

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        setupStore = new RelaySetupStore(this);
        credentials = new AndroidKeystoreRelayCredentials(this);
        render();
    }

    private void render() {
        ScrollView scroll = new ScrollView(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(18), dp(24), dp(18), dp(24));
        root.setBackgroundColor(Color.rgb(13, 17, 25));

        TextView title = new TextView(this);
        title.setText("REMOTE OPERATOR CONSOLE");
        title.setTextColor(Color.rgb(226, 190, 112));
        title.setTextSize(21);
        title.setGravity(Gravity.CENTER);
        root.addView(title, matchWrap());

        status = new TextView(this);
        status.setText("Conecte-se com uma identidade AI diferente da identidade proprietária do tablet.");
        status.setTextColor(Color.WHITE);
        status.setTextSize(14);
        status.setGravity(Gravity.CENTER);
        addTop(root, status, 16);

        relayUrlInput = new EditText(this);
        relayUrlInput.setSingleLine(true);
        relayUrlInput.setHint("https://seu-relay.example");
        relayUrlInput.setText(setupStore.getRelayUrl());
        relayUrlInput.setTextColor(Color.WHITE);
        relayUrlInput.setHintTextColor(Color.GRAY);
        relayUrlInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        addTop(root, relayUrlInput, 16);

        tokenInput = new EditText(this);
        tokenInput.setSingleLine(true);
        tokenInput.setHint("Credencial AI do operador");
        tokenInput.setTextColor(Color.WHITE);
        tokenInput.setHintTextColor(Color.GRAY);
        tokenInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        addTop(root, tokenInput, 8);

        pairingCodeInput = new EditText(this);
        pairingCodeInput.setSingleLine(true);
        pairingCodeInput.setHint("Código de pareamento de 16 caracteres");
        pairingCodeInput.setTextColor(Color.WHITE);
        pairingCodeInput.setHintTextColor(Color.GRAY);
        pairingCodeInput.setInputType(InputType.TYPE_CLASS_TEXT);
        addTop(root, pairingCodeInput, 8);

        addButton(root, "Salvar credencial e conectar ao pareamento", v -> claim(), 12);

        video = new SurfaceViewRenderer(this);
        video.setBackgroundColor(Color.BLACK);
        LinearLayout.LayoutParams videoParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(300));
        videoParams.topMargin = dp(18);
        root.addView(video, videoParams);
        video.setOnTouchListener((view, event) -> handleVideoTouch(event));

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        addSmallButton(row, "BACK", v -> sendCommand("BACK", new JSONObject()));
        addSmallButton(row, "HOME", v -> sendCommand("HOME", new JSONObject()));
        addSmallButton(row, "RECENTS", v -> sendCommand("RECENTS", new JSONObject()));
        root.addView(row, matchWrap());

        addButton(root, "Iniciar / atender chamada de áudio", v -> startAudioCall(), 10);
        addButton(root, "Encerrar chamada de áudio", v -> stopAudioCall(), 8);
        addButton(root, "ATIVAR CONTROLE REMOTO", v -> sendCommand("ENABLE_CONTROL", new JSONObject()), 10);
        addButton(root, "DESATIVAR CONTROLE REMOTO", v -> sendCommand("DISABLE_CONTROL", new JSONObject()), 8);
        addButton(root, "STOP — encerrar sessão remota", v -> stopSession(), 14);
        TextView note = new TextView(this);
        note.setText("O vídeo usa conexão WebRTC direta com STUN gratuito. Redes com NAT restritivo podem impedir a conexão; nenhum TURN pago será ativado. ATIVAR/DESATIVAR controla gestos remotos; DESATIVAR também interrompe a captura no tablet. Reativar gestos não reinicia a captura: o proprietário precisa conceder novamente a permissão de tela do Android. Toque na imagem para TAP ou arraste para SWIPE.");
        note.setTextColor(Color.rgb(160, 170, 185));
        note.setTextSize(12);
        note.setGravity(Gravity.CENTER);
        addTop(root, note, 14);

        scroll.addView(root);
        setContentView(scroll);
    }

    private void claim() {
        try {
            setupStore.saveRelayUrl(relayUrlInput.getText().toString().trim());
            String token = tokenInput.getText().toString();
            if (!token.isEmpty()) {
                credentials.storeBearerToken(token);
                tokenInput.setText("");
            } else if (credentials.getBearerToken() == null) {
                status.setText("Insira uma credencial AI válida do operador.");
                return;
            }
            relayClient = new RemoteControlRelayClient(setupStore.getRelayUrl(), credentials);
        } catch (Exception invalid) {
            status.setText("URL HTTPS ou credencial inválida. Conexão bloqueada.");
            return;
        }
        String code = pairingCodeInput.getText().toString().trim();
        try {
            relayClient.claimPairingCode(code, new RemoteControlRelayClient.Callback() {
                @Override public void onResult(JSONObject response) {
                    pairingId = response.optString("pairingId", null);
                    if (pairingId == null) {
                        status.setText("Relay não retornou uma referência de pareamento válida.");
                        return;
                    }
                    pairingCodeInput.setText("");
                    status.setText("Código reivindicado. O proprietário precisa aprovar no tablet.");
                    handler.removeCallbacks(statusPoll);
                    statusPoll.run();
                }
                @Override public void onError(String safeMessage) { status.setText(safeMessage); }
            });
        } catch (Exception invalid) {
            status.setText("Código inválido. Use o código de 16 caracteres exibido pelo tablet.");
        }
    }

    private void startViewer() {
        try {
            viewer = new ScreenWebRtcViewer(this, setupStore.getRelayUrl(), credentials,
                    pairingId, video, new ScreenWebRtcViewer.Listener() {
                @Override public void onState(String state) {
                    status.setText("Sessão ativa: " + state);
                    if ("TABLET_STOPPED_SCREEN_SHARE".equals(state)) {
                        handler.post(() -> {
                            if (viewer != null) { viewer.close(); viewer = null; }
                        });
                    }
                }
                @Override public void onError(String safeMessage) {
                    status.setText(safeMessage);
                    handler.post(() -> stopSession());
                }
                @Override public void onVideoSizeChanged(int width, int height) {
                    if (width <= 0 || height <= 0) return;
                    video.post(() -> {
                        int availableWidth = video.getWidth();
                        if (availableWidth <= 0) return;
                        ViewGroup.LayoutParams params = video.getLayoutParams();
                        params.height = Math.round((float) availableWidth * height / width);
                        video.setLayoutParams(params);
                    });
                }
            });
            viewer.start();
        } catch (Exception failure) {
            if (viewer != null) viewer.close();
            viewer = null;
            status.setText("Não foi possível iniciar o visualizador de vídeo.");
        }
    }

    private boolean handleVideoTouch(MotionEvent event) {
        if (viewer == null || pairingId == null) return false;
        float width = video.getWidth();
        float height = video.getHeight();
        if (width <= 0 || height <= 0) return false;
        if (event.getAction() == MotionEvent.ACTION_DOWN) {
            downX = clamp(event.getX() / width);
            downY = clamp(event.getY() / height);
            downAt = System.currentTimeMillis();
            return true;
        }
        if (event.getAction() == MotionEvent.ACTION_UP) {
            float x = clamp(event.getX() / width);
            float y = clamp(event.getY() / height);
            long duration = Math.max(50, Math.min(10000, System.currentTimeMillis() - downAt));
            if (Math.abs(x - downX) < 0.015f && Math.abs(y - downY) < 0.015f) {
                try { sendCommand("TAP", new JSONObject().put("x", x).put("y", y)); }
                catch (Exception ignored) { }
            } else {
                try {
                    sendCommand("SWIPE", new JSONObject().put("x1", downX).put("y1", downY)
                            .put("x2", x).put("y2", y).put("duration_ms", duration));
                } catch (Exception ignored) { }
            }
            return true;
        }
        return true;
    }

    private void sendCommand(String type, JSONObject payload) {
        if (relayClient == null || pairingId == null || !commandInFlight.compareAndSet(false, true)) return;
        relayClient.getStatus(pairingId, new RemoteControlRelayClient.Callback() {
            @Override public void onResult(JSONObject state) {
                if (!"ACTIVE".equals(state.optString("state", ""))) {
                    commandInFlight.set(false);
                    status.setText("Sessão não está ativa; comando bloqueado.");
                    stopViewer();
                    return;
                }
                long sequence = state.optLong("lastSequence", -1) + 1;
                if (sequence <= 0) {
                    commandInFlight.set(false);
                    status.setText("Sequência de comandos inválida.");
                    return;
                }
                relayClient.enqueueCommand(pairingId, sequence, type, payload,
                        new RemoteControlRelayClient.Callback() {
                    @Override public void onResult(JSONObject response) {
                        commandInFlight.set(false);
                        status.setText("Comando " + type + " enviado. Sequência " + sequence + ".");
                    }
                    @Override public void onError(String safeMessage) {
                        commandInFlight.set(false);
                        status.setText(safeMessage);
                    }
                });
            }
            @Override public void onError(String safeMessage) {
                commandInFlight.set(false);
                status.setText(safeMessage);
            }
        });
    }

    private void startAudioCall() {
        if (relayClient == null || pairingId == null) {
            status.setText("Conecte primeiro a um pareamento aprovado.");
            return;
        }
        if (checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{android.Manifest.permission.RECORD_AUDIO}, REQUEST_AUDIO_PERMISSION);
            return;
        }
        relayClient.getStatus(pairingId, new RemoteControlRelayClient.Callback() {
            @Override public void onResult(JSONObject response) {
                if (!"ACTIVE".equals(response.optString("state", ""))) {
                    status.setText("Sessão não está ativa. Chamada de áudio bloqueada.");
                    return;
                }
                beginAudioAnswerer();
            }
            @Override public void onError(String message) { status.setText(message); }
        });
    }

    private void beginAudioAnswerer() {
        if (audioSession != null) audioSession.hangup();
        try {
            audioSession = new AudioWebRtcSession(this, setupStore.getRelayUrl(), credentials,
                    pairingId, false, new AudioWebRtcSession.Listener() {
                @Override public void onState(String state) { status.setText("Áudio: " + state); }
                @Override public void onError(String message) { status.setText(message); audioSession = null; }
            });
            audioSession.start();
            status.setText("Canal de áudio pronto. Aguardando oferta do tablet.");
        } catch (Exception failure) {
            audioSession = null;
            status.setText("Não foi possível iniciar o áudio. Verifique a permissão do microfone.");
        }
    }

    private void stopAudioCall() {
        if (audioSession != null) {
            audioSession.hangup();
            audioSession = null;
        }
        status.setText("Chamada de áudio encerrada no operador.");
    }

    @Override public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_AUDIO_PERMISSION) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                startAudioCall();
            } else {
                status.setText("Microfone não autorizado. Nenhum áudio foi transmitido.");
            }
        }
    }

    private void stopSession() {
        handler.removeCallbacks(statusPoll);
        stopAudioCall();
        stopViewer();
        if (relayClient != null && pairingId != null) {
            relayClient.stop(pairingId, new RemoteControlRelayClient.Callback() {
                @Override public void onResult(JSONObject response) {
                    status.setText("STOP confirmado pelo relay: " + response.optString("state", "STOPPED"));
                }
                @Override public void onError(String safeMessage) {
                    status.setText("Visualizador encerrado localmente. Relay não confirmou STOP: " + safeMessage);
                }
            });
        } else {
            status.setText("Nenhuma sessão ativa para encerrar.");
        }
    }

    private void stopViewer() {
        handler.removeCallbacks(statusPoll);
        if (audioSession != null) { audioSession.hangup(); audioSession = null; }
        if (viewer != null) {
            viewer.close();
            viewer = null;
        }
    }

    @Override protected void onDestroy() {
        handler.removeCallbacks(statusPoll);
        if (viewer != null) {
            viewer.close();
            viewer = null;
        }
        if (relayClient != null && pairingId != null) {
            relayClient.stop(pairingId, new RemoteControlRelayClient.Callback() {
                @Override public void onResult(JSONObject ignored) { }
                @Override public void onError(String ignored) { }
            });
        }
        super.onDestroy();
    }

    private float clamp(float value) {
        return Math.max(0f, Math.min(1f, value));
    }

    private void addSmallButton(LinearLayout row, String label, android.view.View.OnClickListener action) {
        Button button = new Button(this);
        button.setText(label);
        button.setAllCaps(false);
        button.setOnClickListener(action);
        row.addView(button, new LinearLayout.LayoutParams(0, dp(54), 1f));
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
        return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
