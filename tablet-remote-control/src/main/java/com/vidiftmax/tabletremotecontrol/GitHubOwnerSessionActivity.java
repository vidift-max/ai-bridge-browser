package com.vidiftmax.tabletremotecontrol;

import android.app.Activity;
import android.app.KeyguardManager;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.vidiftmax.tabletremotecontrol.remote.GitHubInboxSessionCoordinator;
import com.vidiftmax.tabletremotecontrol.remote.GitHubCommandInboxSettingsStore;
import com.vidiftmax.tabletremotecontrol.remote.GitHubReceiptSettingsStore;
import com.vidiftmax.tabletremotecontrol.remote.RemoteCommandPoller;
import com.vidiftmax.tabletremotecontrol.remote.RemoteSessionGuard;
import com.vidiftmax.tabletremotecontrol.remote.RemoteSessionGuardRegistry;

import org.json.JSONObject;

import java.util.UUID;

/**
 * Explicit owner-controlled activation for the GitHub command/receipt channel.
 * The pairing ID is displayed for the owner to copy into the private inbox
 * command document. No session starts until the exact pairing is approved
 * through Android's device-credential challenge.
 */
public final class GitHubOwnerSessionActivity extends Activity {
    private static final int REQUEST_OWNER_APPROVAL = 9101;
    private static final long LEASE_SECONDS = 600L;

    private final RemoteSessionGuard guard = RemoteSessionGuardRegistry.shared();
    private EditText pairingInput;
    private TextView status;
    private TextView channelStatus;
    private String pendingPairingId;
    private RemoteCommandPoller poller;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        render();
    }

    private void render() {
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Color.rgb(13, 17, 25));
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(24), dp(24), dp(24), dp(24));
        root.setBackgroundColor(Color.rgb(13, 17, 25));

        TextView title = new TextView(this);
        title.setText("PAREAMENTO GITHUB — APROVAÇÃO LOCAL");
        title.setTextColor(Color.rgb(226, 190, 112));
        title.setTextSize(19);
        title.setGravity(Gravity.CENTER);
        root.addView(title);

        TextView instructions = new TextView(this);
        instructions.setText("1. Configure previamente o inbox e o repositório privado de respostas.\n"
                + "2. Gere um ID de pareamento e copie-o para o comando publicado pelo GPT-6.\n"
                + "3. Confira o ID e aprove localmente. A sessão dura no máximo 10 minutos.\n"
                + "O primeiro comando permitido é GET_DEVICE_STATUS; gestos exigem Accessibility.");
        instructions.setTextColor(Color.rgb(205, 211, 222));
        instructions.setPadding(0, dp(16), 0, dp(16));
        root.addView(instructions);

        channelStatus = new TextView(this);
        channelStatus.setTextColor(Color.rgb(205, 211, 222));
        channelStatus.setPadding(0, 0, 0, dp(16));
        root.addView(channelStatus);
        refreshChannelConfiguration();

        pairingInput = new EditText(this);
        pairingInput.setSingleLine(true);
        pairingInput.setHint("ID de pareamento (UUID)");
        pairingInput.setTextColor(Color.WHITE);
        pairingInput.setHintTextColor(Color.GRAY);
        pairingInput.setText(UUID.randomUUID().toString());
        root.addView(pairingInput);
        refreshChannelConfiguration();

        Button generate = new Button(this);
        generate.setText("Gerar novo ID");
        generate.setOnClickListener(v -> { pairingInput.setText(UUID.randomUUID().toString()); refreshChannelConfiguration(); });
        root.addView(generate);

        Button approve = new Button(this);
        approve.setText("Aprovar e iniciar canal GitHub");
        approve.setOnClickListener(v -> requestOwnerApproval());
        root.addView(approve);

        Button stop = new Button(this);
        stop.setText("STOP — encerrar sessão");
        stop.setOnClickListener(v -> stopLocally());
        root.addView(stop);

        Button revoke = new Button(this);
        revoke.setText("REVOGAR PAREAMENTO");
        revoke.setOnClickListener(v -> revokePairingLocally());
        root.addView(revoke);

        status = new TextView(this);
        status.setText("SESSÃO INATIVA. Nenhuma leitura será iniciada antes da aprovação.");
        status.setTextColor(Color.WHITE);
        status.setPadding(0, dp(18), 0, 0);
        root.addView(status);

        scroll.addView(root);
        setContentView(scroll);
    }

    private void requestOwnerApproval() {
        if (poller != null) {
            status.setText("Já existe uma sessão neste painel. Use STOP antes de criar outro pareamento.");
            return;
        }
        String candidate = pairingInput.getText().toString().trim();
        if (!candidate.matches("[A-Za-z0-9_-]{16,128}")) {
            pairingInput.setError("ID inválido.");
            return;
        }
        try {
            guard.beginPairing(candidate);
        } catch (RuntimeException stateConflict) {
            status.setText("Sessão anterior ainda não foi encerrada. Use STOP ou revogue o pareamento.");
            return;
        }
        pendingPairingId = candidate;

        KeyguardManager keyguard = getSystemService(KeyguardManager.class);
        if (keyguard == null || !keyguard.isDeviceSecure()) {
            guard.failClosed();
            pendingPairingId = null;
            status.setText("Bloqueio de tela seguro não configurado. Aprovação recusada.");
            return;
        }
        Intent confirmation = keyguard.createConfirmDeviceCredentialIntent(
                "Aprovar canal GPT-6", "Confirme o pareamento " + candidate);
        if (confirmation == null) {
            guard.failClosed();
            pendingPairingId = null;
            status.setText("Autenticação local indisponível. Sessão não iniciada.");
            return;
        }
        startActivityForResult(confirmation, REQUEST_OWNER_APPROVAL);
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQUEST_OWNER_APPROVAL) return;
        String approvedPairing = pendingPairingId;
        pendingPairingId = null;
        if (resultCode != RESULT_OK || approvedPairing == null
                || !guard.isWaitingFor(approvedPairing)) {
            guard.failClosed();
            status.setText("Aprovação não confirmada para este pareamento. Nenhum polling iniciado.");
            return;
        }

        LocalRemoteControlSwitch.setEnabled(true);
        OwnerCredentialConfirmation proof =
                OwnerCredentialConfirmation.issueAfterSuccessfulApproval(approvedPairing);
        long expiresAt = System.currentTimeMillis() / 1000L + LEASE_SECONDS;
        try {
            poller = GitHubInboxSessionCoordinator.startWithPrivateReceiptsAfterOwnerConfirmation(
                    getApplicationContext(), approvedPairing, proof, guard,
                    expiresAt, LEASE_SECONDS, new RemoteCommandPoller.Listener() {
                        @Override public void onStatus(String message) {
                            runOnUiThread(() -> status.setText(message));
                        }
                        @Override public void onStopped(String reason) {
                            runOnUiThread(() -> {
                                status.setText(reason);
                                LocalRemoteControlSwitch.setEnabled(false);
                                poller = null;
                            });
                        }
                        @Override public void onFailure(String safeMessage) {
                            runOnUiThread(() -> {
                                status.setText(safeMessage);
                                LocalRemoteControlSwitch.setEnabled(false);
                                poller = null;
                            });
                        }
                    });
            if (poller == null) {
                LocalRemoteControlSwitch.setEnabled(false);
                status.setText("Sessão não iniciada. Verifique os dois canais privados e as permissões locais.");
                return;
            }
            status.setText("SESSÃO ATIVA por até 10 minutos. Pairing ID: " + approvedPairing);
            refreshChannelConfiguration();
        } catch (Exception failure) {
            LocalRemoteControlSwitch.setEnabled(false);
            guard.failClosed();
            status.setText("Não foi possível preparar os canais privados. Nenhum comando foi executado.");
        }
    }

    private void stopLocally() {
        if (poller != null) {
            poller.stop();
            poller = null;
        } else {
            guard.stop();
        }
        LocalRemoteControlSwitch.setEnabled(false);
        pendingPairingId = null;
        status.setText("STOP local executado. Sessão desativada.");
    }

    private void revokePairingLocally() {
        if (poller != null) {
            poller.stop();
            poller = null;
        }
        guard.revoke();
        LocalRemoteControlSwitch.setEnabled(false);
        pendingPairingId = null;
        status.setText("PAREAMENTO REVOGADO LOCALMENTE. Uma nova aprovação será necessária.");
    }

    private void refreshChannelConfiguration() {
        GitHubCommandInboxSettingsStore.Settings inbox =
                new GitHubCommandInboxSettingsStore(this).load();
        GitHubReceiptSettingsStore.Settings receipt =
                new GitHubReceiptSettingsStore(this).load();
        StringBuilder summary = new StringBuilder("CONFIGURAÇÃO DOS CANAIS\n");
        if (inbox == null) {
            summary.append("Entrada: NÃO CONFIGURADA\n");
        } else {
            summary.append("Entrada: ").append(inbox.owner).append("/")
                    .append(inbox.repository).append(" @ ").append(inbox.branch)
                    .append(" — somente leitura\n");
        }
        if (receipt == null) {
            summary.append("Respostas: NÃO CONFIGURADAS\n");
        } else {
            summary.append("Respostas: ").append(receipt.owner).append("/")
                    .append(receipt.repository).append(" @ ").append(receipt.branch)
                    .append("\nID lógico do dispositivo: ").append(receipt.deviceId)
                    .append(" — escrita independente\n");
        }
        summary.append("Estado local: ").append(guard.state().name())
                .append("\nPareamento: ")
                .append(pairingInput == null ? "gerado ao abrir a tela" : pairingInput.getText().toString());
        channelStatus.setText(summary.toString());
    }

    @Override protected void onDestroy() {
        if (poller != null) {
            poller.stop();
            poller = null;
        }
        LocalRemoteControlSwitch.setEnabled(false);
        super.onDestroy();
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}