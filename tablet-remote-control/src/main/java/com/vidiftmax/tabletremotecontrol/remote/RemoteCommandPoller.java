package com.vidiftmax.tabletremotecontrol.remote;

import android.accessibilityservice.AccessibilityService;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import com.vidiftmax.tabletremotecontrol.RemoteAccessibilityService;
import com.vidiftmax.tabletremotecontrol.OwnerCredentialConfirmation;
import com.vidiftmax.tabletremotecontrol.LocalRemoteControlSwitch;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Short-interval, fail-closed command poller. It executes only allow-listed
 * commands after the owner-approved lease and local Accessibility service are
 * both present. Any malformed, expired, replayed or unverifiable command ends
 * the local session.
 */
public final class RemoteCommandPoller {
    public interface Listener {
        void onStatus(String message);
        void onStopped(String reason);
        void onFailure(String safeMessage);
        default void onCommandResult(String commandId, long sequence,
                                     String result, String errorCode) { }
    }

    private static final long POLL_INTERVAL_MS = 1500;
    private static volatile RemoteCommandPoller activeInstance;

    private final RemoteCommandSource source;
    private final String pairingId;
    private final RemoteSessionGuard guard;
    private final Listener listener;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private long leaseExpiresAtEpochSeconds;
    private long serverTimeAnchorEpochSeconds;
    private long elapsedAnchorMillis;
    private long leaseDeadlineElapsedMillis;
    private boolean running;
    private final RemoteCommandPollGate pollGate = new RemoteCommandPollGate();
    private long sessionGeneration;

    public RemoteCommandPoller(RemoteControlRelayClient relay, String pairingId,
                               RemoteSessionGuard guard, Listener listener) {
        this(new RelayCommandSource(relay), pairingId, guard, listener);
    }

    public RemoteCommandPoller(RemoteCommandSource source, String pairingId,
                               RemoteSessionGuard guard, Listener listener) {
        if (source == null || pairingId == null || guard == null || listener == null) {
            throw new IllegalArgumentException("poller_dependencies_required");
        }
        this.source = source;
        this.pairingId = pairingId;
        this.guard = guard;
        this.listener = listener;
    }

    public synchronized boolean start(long expiresAtEpochSeconds, long expiresInSeconds,
                         OwnerCredentialConfirmation ownerConfirmation) {
        if (activeInstance != null && activeInstance != this) {
            listener.onFailure("Outra sessão de controle já está ativa neste processo.");
            return false;
        }
        if (ownerConfirmation == null || !ownerConfirmation.consumeFor(pairingId)) {
            listener.onFailure("Confirmação local recente para este pareamento é obrigatória.");
            return false;
        }
        if (!LocalRemoteControlSwitch.isEnabled()) {
            listener.onFailure("O controle local não foi habilitado pelo proprietário. Sessão não iniciada.");
            return false;
        }
        if (expiresInSeconds <= 0 || expiresInSeconds > 600) {
            listener.onFailure("Prazo de sessão inválido. Controle remoto bloqueado.");
            return false;
        }
        long serverNow = expiresAtEpochSeconds - expiresInSeconds;
        if (expiresAtEpochSeconds <= serverNow
                || !guard.approve(pairingId, expiresAtEpochSeconds, serverNow)) {
            listener.onFailure("Aprovação ou prazo da sessão inválido. Controle remoto bloqueado.");
            return false;
        }
        serverTimeAnchorEpochSeconds = serverNow;
        elapsedAnchorMillis = SystemClock.elapsedRealtime();
        leaseExpiresAtEpochSeconds = expiresAtEpochSeconds;
        leaseDeadlineElapsedMillis = elapsedAnchorMillis + expiresInSeconds * 1000L;
        running = true;
        activeInstance = this;
        sessionGeneration = pollGate.beginSession();
        handler.removeCallbacks(pollTask);
        pollTask.run();
        return true;
    }

    public void stop() {
        stopLocal("STOP local solicitado pelo proprietário.");
    }

    /**
     * Entry point for the always-visible local STOP control. It never waits for
     * GitHub/relay connectivity and also stops capture if no poller is active.
     */
    public static void stopActiveSession(String reason) {
        RemoteCommandPoller current = activeInstance;
        if (current != null) {
            current.stopLocal(reason == null ? "STOP local solicitado." : reason);
        } else {
            com.vidiftmax.tabletremotecontrol.ScreenCaptureService.stopActiveCapture();
            com.vidiftmax.tabletremotecontrol.ScreenVideoService.stopActiveTransmission();
        }
    }

    private final Runnable pollTask = new Runnable() {
        @Override public void run() {
            if (!running) return;
            if (!LocalRemoteControlSwitch.isEnabled()) {
                fail("Controle remoto desativado pelo botão flutuante. Sessão encerrada.");
                return;
            }
            if (SystemClock.elapsedRealtime() >= leaseDeadlineElapsedMillis) {
                fail("Prazo da sessão expirou. Execução remota encerrada.");
                return;
            }
            final long requestSession = sessionGeneration;
            final long requestId = pollGate.beginRequest(requestSession);
            if (requestId < 0) return;
            try {
                source.getCommands(pairingId, guard.lastSequence(), new RemoteCommandSource.Callback() {
                    @Override public void onResult(JSONObject response) {
                        handler.post(() -> {
                            if (!pollGate.complete(requestSession, requestId) || !running) return;
                            handleResponse(response);
                        });
                    }

                    @Override public void onError(String safeMessage) {
                        handler.post(() -> {
                            if (!pollGate.complete(requestSession, requestId) || !running) return;
                            fail("Falha na fonte de comandos. " + safeMessage
                                    + " Sessão encerrada por segurança.");
                        });
                    }
                });
            } catch (RuntimeException transportFailure) {
                pollGate.complete(requestSession, requestId);
                fail("A fonte de comandos não pôde iniciar a leitura. Sessão encerrada por segurança.");
            }
        }
    };

    private void handleResponse(JSONObject response) {
        if (!running) return;
        if (!LocalRemoteControlSwitch.isEnabled()) {
            fail("Controle remoto desativado pelo botão flutuante. Sessão encerrada.");
            return;
        }
        if (response == null) {
            fail("Fonte de comandos retornou resposta vazia. Sessão encerrada.");
            return;
        }
        String state = response.optString("state", "UNKNOWN");
        if (!"ACTIVE".equals(state) && !"STOPPED".equals(state)) {
            fail("Fonte de comandos informou estado inválido. Sessão local encerrada.");
            return;
        }
        JSONArray commands = response.optJSONArray("commands");
        if (commands == null || ("STOPPED".equals(state) && commands.length() != 0)) {
            fail("Resposta da fonte de comandos inválida. Sessão encerrada.");
            return;
        }
        for (int i = 0; i < commands.length(); i++) {
            JSONObject command = commands.optJSONObject(i);
            if (command == null || !execute(command)) return;
            if (!running) return;
        }
        if ("STOPPED".equals(state)) {
            stopLocal("Fonte de comandos sinalizou STOPPED.");
            return;
        }
        if (running) handler.postDelayed(pollTask, POLL_INTERVAL_MS);
    }

    private boolean execute(JSONObject command) {
        if (!RemoteCommandEnvelopeValidator.validEnvelope(command)) {
            fail("Envelope de comando inválido. Sessão encerrada.");
            return false;
        }
        String type = command.optString("type", "");
        long sequence = command.optLong("sequence", -1);
        long issuedAt = command.optLong("issuedAt", -1);
        long expiresAt = command.optLong("expiresAt", -1);
        long now = estimatedServerTimeSeconds();
        JSONObject payload = command.optJSONObject("payload");

        if (issuedAt > now + 5 || expiresAt > leaseExpiresAtEpochSeconds
                || !guard.accept(pairingId, sequence, expiresAt, now)) {
            fail("Comando expirado, inválido ou repetido. Sessão encerrada.");
            return false;
        }

        if ("STOP".equals(type)) {
            // Stop local execution before any receipt/network callback is attempted.
            stopLocal("STOP recebido do operador.");
            listener.onCommandResult(command.optString("commandId"), sequence,
                    "STOPPED", "REMOTE_STOP");
            return false;
        }

        if ("GET_DEVICE_STATUS".equals(type)) {
            listener.onCommandResult(command.optString("commandId"), sequence, "SUCCESS", null);
            listener.onStatus("GET_DEVICE_STATUS executado: pareamento ativo, lease válida, "
                    + "controle local habilitado; Accessibility "
                    + (RemoteAccessibilityService.getConnectedInstance() != null
                    ? "conectado." : "desconectado."));
            return true;
        }

        RemoteAccessibilityService service = RemoteAccessibilityService.getConnectedInstance();
        if (service == null) {
            fail("Serviço de acessibilidade desconectado. Sessão encerrada.");
            return false;
        }

        boolean accepted;
        switch (type) {
            case "TAP":
                accepted = service.dispatchApprovedTap(
                        (float) payload.optDouble("x", -1),
                        (float) payload.optDouble("y", -1));
                break;
            case "SWIPE":
                accepted = service.dispatchApprovedSwipe(
                        (float) payload.optDouble("x1", -1),
                        (float) payload.optDouble("y1", -1),
                        (float) payload.optDouble("x2", -1),
                        (float) payload.optDouble("y2", -1),
                        payload.optInt("duration_ms", -1));
                break;
            case "TYPE":
                accepted = service.dispatchApprovedType(payload.optString("text", ""));
                break;
            case "SCROLL":
                accepted = service.dispatchApprovedScroll(payload.optString("direction", ""));
                break;
            case "BACK":
                accepted = service.performApprovedGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK);
                break;
            case "HOME":
                accepted = service.performApprovedGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME);
                break;
            case "RECENTS":
                accepted = service.performApprovedGlobalAction(AccessibilityService.GLOBAL_ACTION_RECENTS);
                break;
            default:
                accepted = false;
        }
        if (!accepted) {
            listener.onCommandResult(command.optString("commandId"), sequence,
                    "FAILED", "ANDROID_ACTION_REJECTED");
            fail("Android recusou a ação. Sessão encerrada por segurança.");
            return false;
        }
        listener.onCommandResult(command.optString("commandId"), sequence, "SUCCESS", null);
        listener.onStatus("Comando " + type + " validado e enviado ao Android (sequência "
                + sequence + ").");
        return true;
    }

    private long estimatedServerTimeSeconds() {
        long elapsed = SystemClock.elapsedRealtime() - elapsedAnchorMillis;
        return serverTimeAnchorEpochSeconds + Math.max(0L, elapsed / 1000L);
    }

    private void stopLocal(String reason) {
        if (!running) return;
        running = false;
        pollGate.endSession(sessionGeneration);
        handler.removeCallbacks(pollTask);
        if (activeInstance == this) activeInstance = null;
        LocalRemoteControlSwitch.disableForSafety();
        stopLocalAndroidExecution();
        guard.stop();
        listener.onStopped(reason);
    }

    /** Local fail-closed shutdown; deliberately independent of the GitHub transport. */
    private void stopLocalAndroidExecution() {
        com.vidiftmax.tabletremotecontrol.ScreenCaptureService.stopActiveCapture();
        com.vidiftmax.tabletremotecontrol.ScreenVideoService.stopActiveTransmission();
    }

    private void fail(String safeMessage) {
        if (!running) return;
        running = false;
        pollGate.endSession(sessionGeneration);
        handler.removeCallbacks(pollTask);
        if (activeInstance == this) activeInstance = null;
        LocalRemoteControlSwitch.disableForSafety();
        stopLocalAndroidExecution();
        guard.failClosed();
        try {
            source.stop(pairingId, new RemoteCommandSource.Callback() {
                @Override public void onResult(JSONObject ignored) { }
                @Override public void onError(String ignored) { }
            });
        } catch (RuntimeException ignored) {
        }
        listener.onFailure(safeMessage);
    }
}