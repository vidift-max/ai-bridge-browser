package com.vidiftmax.tabletremotecontrol.remote;

import android.accessibilityservice.AccessibilityService;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import com.vidiftmax.tabletremotecontrol.RemoteAccessibilityService;
import com.vidiftmax.tabletremotecontrol.LocalRemoteControlSwitch;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.regex.Pattern;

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
    }

    private static final long POLL_INTERVAL_MS = 1500;
    private static final Pattern UUID = Pattern.compile(
            "[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[1-8][0-9a-fA-F]{3}-[89abAB][0-9a-fA-F]{3}-[0-9a-fA-F]{12}");

    private final RemoteControlRelayClient relay;
    private final String pairingId;
    private final RemoteSessionGuard guard;
    private final Listener listener;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private long leaseExpiresAtEpochSeconds;
    private long serverTimeAnchorEpochSeconds;
    private long elapsedAnchorMillis;
    private long leaseDeadlineElapsedMillis;
    private boolean running;

    public RemoteCommandPoller(RemoteControlRelayClient relay, String pairingId,
                               RemoteSessionGuard guard, Listener listener) {
        if (relay == null || pairingId == null || guard == null || listener == null) {
            throw new IllegalArgumentException("poller_dependencies_required");
        }
        this.relay = relay;
        this.pairingId = pairingId;
        this.guard = guard;
        this.listener = listener;
    }

    public boolean start(long expiresAtEpochSeconds, long expiresInSeconds) {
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
        handler.removeCallbacks(pollTask);
        pollTask.run();
        return true;
    }

    public void stop() {
        running = false;
        handler.removeCallbacks(pollTask);
    }

    private final Runnable pollTask = new Runnable() {
        @Override public void run() {
            if (!running) return;
            if (SystemClock.elapsedRealtime() >= leaseDeadlineElapsedMillis) {
                fail("Prazo da sessão expirou. Execução remota encerrada.");
                return;
            }
            if (RemoteAccessibilityService.getConnectedInstance() == null) {
                fail("Permissão/serviço de acessibilidade indisponível. Sessão encerrada por segurança.");
                return;
            }
            relay.getCommands(pairingId, guard.lastSequence(), new RemoteControlRelayClient.Callback() {
                @Override public void onResult(JSONObject response) {
                    if (!running) return;
                    String state = response.optString("state", "UNKNOWN");
                    if (!"ACTIVE".equals(state) && !"STOPPED".equals(state)) {
                        fail("Relay informou estado " + state + ". Sessão local encerrada.");
                        return;
                    }
                    JSONArray commands = response.optJSONArray("commands");
                    if (commands == null) {
                        fail("Resposta do relay inválida. Sessão encerrada.");
                        return;
                    }
                    for (int i = 0; i < commands.length(); i++) {
                        JSONObject command = commands.optJSONObject(i);
                        if (command == null || !execute(command)) return;
                        if (!running) return;
                    }
                    if ("STOPPED".equals(state)) {
                        stopLocal("STOP recebido do relay.");
                        return;
                    }
                    if (running) handler.postDelayed(pollTask, POLL_INTERVAL_MS);
                }

                @Override public void onError(String safeMessage) {
                    if (running) fail("Falha de comunicação com o relay. " + safeMessage
                            + " Sessão encerrada por segurança.");
                }
            });
        }
    };

    private boolean execute(JSONObject command) {
        String commandId = command.optString("commandId", "");
        String type = command.optString("type", "");
        long sequence = command.optLong("sequence", -1);
        long issuedAt = command.optLong("issuedAt", -1);
        long expiresAt = command.optLong("expiresAt", -1);
        long now = estimatedServerTimeSeconds();
        JSONObject payload = command.optJSONObject("payload");

        if (!UUID.matcher(commandId).matches() || command.optBoolean("expired", true)
                || issuedAt < 0 || issuedAt > now + 5 || expiresAt <= issuedAt
                || expiresAt - issuedAt > 30 || expiresAt > leaseExpiresAtEpochSeconds
                || !RemoteCommandEnvelopeValidator.valid(type, payload)
                || !guard.accept(pairingId, sequence, expiresAt, now)) {
            fail("Comando expirado, inválido ou repetido. Sessão encerrada.");
            return false;
        }

        if ("STOP".equals(type)) {
            guard.stop();
            stopLocal("STOP recebido do operador.");
            return false;
        }

        RemoteAccessibilityService service = RemoteAccessibilityService.getConnectedInstance();
        if ("ENABLE_CONTROL".equals(type) || "DISABLE_CONTROL".equals(type)) {
            if (service == null) {
                fail("Serviço de acessibilidade indisponível. Alteração remota bloqueada.");
                return false;
            }
            boolean enabled = "ENABLE_CONTROL".equals(type);
            service.setRemoteControlEnabled(enabled);
            listener.onStatus(enabled
                    ? "Controle remoto ativado pelo operador autorizado. A captura de tela ainda exige consentimento local."
                    : "Controle remoto desativado pelo operador autorizado. Gestos e captura interrompidos.");
            return true;
        }

        if (!LocalRemoteControlSwitch.isEnabled()) {
            listener.onStatus("Controle remoto desativado. Comando " + type + " ignorado.");
            return true;
        }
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
            fail("Android recusou a ação. Sessão encerrada por segurança.");
            return false;
        }
        listener.onStatus("Comando " + type + " validado e enviado ao Android (sequência " + sequence + ").");
        return true;
    }

    private long estimatedServerTimeSeconds() {
        long elapsed = SystemClock.elapsedRealtime() - elapsedAnchorMillis;
        return serverTimeAnchorEpochSeconds + Math.max(0L, elapsed / 1000L);
    }

    private void stopLocal(String reason) {
        if (!running) return;
        running = false;
        handler.removeCallbacks(pollTask);
        guard.stop();
        listener.onStopped(reason);
    }

    private void fail(String safeMessage) {
        if (!running) return;
        running = false;
        handler.removeCallbacks(pollTask);
        guard.failClosed();
        relay.stop(pairingId, new RemoteControlRelayClient.Callback() {
            @Override public void onResult(JSONObject ignored) { }
            @Override public void onError(String ignored) { }
        });
        listener.onFailure(safeMessage);
    }
}
