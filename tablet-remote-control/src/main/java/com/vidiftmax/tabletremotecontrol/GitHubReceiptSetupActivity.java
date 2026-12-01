package com.vidiftmax.tabletremotecontrol;

import android.app.Activity;
import android.app.KeyguardManager;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.text.InputType;
import android.text.method.PasswordTransformationMethod;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.vidiftmax.tabletremotecontrol.remote.AndroidKeystoreGitHubReceiptCredentials;
import com.vidiftmax.tabletremotecontrol.remote.GitHubReceiptPolicy;
import com.vidiftmax.tabletremotecontrol.remote.GitHubReceiptSettingsStore;
import com.vidiftmax.tabletremotecontrol.remote.GitHubCommandInboxSettingsStore;

/**
 * Owner-authenticated setup for the separate private receipt repository.
 * Saving credentials does not enable command polling, Accessibility or capture.
 */
public final class GitHubReceiptSetupActivity extends Activity {
    private static final int REQUEST_OWNER_AUTH = 8201;
    private static final int ACTION_SAVE_TARGET = 1;
    private static final int ACTION_SAVE_TOKEN = 2;
    private static final int ACTION_REVOKE = 3;
    private static final int ACTION_CLEAR_TARGET = 4;

    private EditText ownerInput, repositoryInput, branchInput, rootInput, deviceInput, tokenInput;
    private TextView status;
    private AndroidKeystoreGitHubReceiptCredentials credentials;
    private GitHubReceiptSettingsStore settings;
    private String pendingToken;
    private String[] pendingTarget;
    private int pendingAction;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        credentials = new AndroidKeystoreGitHubReceiptCredentials(this);
        settings = new GitHubReceiptSettingsStore(this);

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Color.rgb(13, 17, 25));
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(24), dp(24), dp(24), dp(24));
        root.setBackgroundColor(Color.rgb(13, 17, 25));

        TextView title = new TextView(this);
        title.setText("CANAL PRIVADO DE RESPOSTAS");
        title.setTextColor(Color.rgb(226, 190, 112));
        title.setTextSize(20);
        root.addView(title);

        TextView note = new TextView(this);
        note.setText("Use um repositório privado separado do inbox e do código-fonte. "
                + "O token deve ser fine-grained, limitado a este repositório, com Contents: Read and write. "
                + "Nunca use o token de leitura do inbox. Salvar não ativa o controle remoto.");
        note.setTextColor(Color.rgb(205, 211, 222));
        note.setPadding(0, dp(12), 0, dp(12));
        root.addView(note);

        status = new TextView(this);
        status.setTextColor(Color.WHITE);
        root.addView(status);

        ownerInput = field("Proprietário GitHub");
        repositoryInput = field("Repositório privado exclusivo de respostas");
        branchInput = field("Branch (ex.: main)");
        rootInput = field("Diretório (receipts)");
        deviceInput = field("ID fixo do dispositivo (8–64 caracteres)");
        root.addView(ownerInput); root.addView(repositoryInput); root.addView(branchInput);
        root.addView(rootInput); root.addView(deviceInput);
        loadTarget();

        Button saveTarget = button("Salvar destino privado", () -> requestAuth(ACTION_SAVE_TARGET));
        root.addView(saveTarget);
        Button clearTarget = button("Remover destino salvo", () -> requestAuth(ACTION_CLEAR_TARGET));
        root.addView(clearTarget);

        tokenInput = field("Token fine-grained exclusivo de escrita");
        tokenInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        tokenInput.setTransformationMethod(PasswordTransformationMethod.getInstance());
        tokenInput.setSaveEnabled(false);
        tokenInput.setImportantForAutofill(android.view.View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS);
        root.addView(tokenInput);
        root.addView(button("Armazenar / substituir token", () -> requestAuth(ACTION_SAVE_TOKEN)));
        root.addView(button("Revogar token local", () -> requestAuth(ACTION_REVOKE)));

        TextView warning = new TextView(this);
        warning.setText("O token nunca será exibido após salvar. A autenticação do proprietário "
                + "é exigida para cada alteração. Esta tela não inicia polling nem captura.");
        warning.setTextColor(Color.rgb(170, 180, 195));
        warning.setPadding(0, dp(16), 0, 0);
        root.addView(warning);

        scroll.addView(root);
        setContentView(scroll);
        refresh();
    }

    private void requestAuth(int action) {
        if (action == ACTION_SAVE_TARGET || action == ACTION_SAVE_TOKEN) {
            try {
                String owner = ownerInput.getText().toString().trim();
                String repo = repositoryInput.getText().toString().trim();
                String branch = branchInput.getText().toString().trim();
                String root = rootInput.getText().toString().trim();
                String device = deviceInput.getText().toString().trim();
                GitHubReceiptPolicy.validateTarget(owner, repo, branch, root, device);
                GitHubCommandInboxSettingsStore.Settings inbox =
                        new GitHubCommandInboxSettingsStore(this).load();
                if (inbox != null && inbox.owner.equalsIgnoreCase(owner)
                        && inbox.repository.equalsIgnoreCase(repo)) {
                    throw new IllegalArgumentException("receipt repository must be separate from command inbox");
                }
                pendingTarget = new String[] {owner, repo, branch, root, device};
            } catch (IllegalArgumentException invalid) {
                Toast.makeText(this, "Destino inválido. Use diretório receipts e ID de dispositivo válido.", Toast.LENGTH_LONG).show();
                return;
            }
            if (action == ACTION_SAVE_TOKEN) {
                String candidate = tokenInput.getText().toString();
                if (!GitHubReceiptPolicy.isValidBearerToken(candidate)) {
                    tokenInput.setError("Formato de token inválido.");
                    pendingTarget = null;
                    return;
                }
                pendingToken = candidate;
            }
        }

        KeyguardManager keyguard = getSystemService(KeyguardManager.class);
        if (keyguard == null || !keyguard.isDeviceSecure()) {
            clearPending();
            Toast.makeText(this, "Configure bloqueio de tela seguro no Android.", Toast.LENGTH_LONG).show();
            return;
        }
        Intent confirmation = keyguard.createConfirmDeviceCredentialIntent(
                "Confirmar proprietário", "Autorize esta alteração localmente.");
        if (confirmation == null) {
            clearPending();
            Toast.makeText(this, "Autenticação local indisponível.", Toast.LENGTH_LONG).show();
            return;
        }
        pendingAction = action;
        startActivityForResult(confirmation, REQUEST_OWNER_AUTH);
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQUEST_OWNER_AUTH) return;
        try {
            if (resultCode != RESULT_OK) {
                Toast.makeText(this, "Autenticação não confirmada. Sem alterações.", Toast.LENGTH_LONG).show();
                return;
            }
            if (pendingAction == ACTION_SAVE_TARGET && pendingTarget != null) {
                settings.save(pendingTarget[0], pendingTarget[1], pendingTarget[2],
                        pendingTarget[3], pendingTarget[4]);
                Toast.makeText(this, "Destino privado salvo. Controle remoto continua desativado.", Toast.LENGTH_LONG).show();
            } else if (pendingAction == ACTION_SAVE_TOKEN && pendingToken != null) {
                credentials.storeBearerToken(pendingToken);
                Toast.makeText(this, "Credencial de respostas armazenada no Keystore.", Toast.LENGTH_LONG).show();
            } else if (pendingAction == ACTION_REVOKE) {
                credentials.clear();
                Toast.makeText(this, "Credencial de respostas revogada localmente.", Toast.LENGTH_LONG).show();
            } else if (pendingAction == ACTION_CLEAR_TARGET) {
                settings.clear();
                ownerInput.setText(""); repositoryInput.setText(""); branchInput.setText("");
                rootInput.setText(""); deviceInput.setText("");
                Toast.makeText(this, "Destino removido.", Toast.LENGTH_LONG).show();
            }
        } catch (Exception failure) {
            Toast.makeText(this, "Não foi possível concluir a operação segura.", Toast.LENGTH_LONG).show();
        } finally {
            clearPending();
            refresh();
        }
    }

    private void loadTarget() {
        GitHubReceiptSettingsStore.Settings saved = settings.load();
        if (saved == null) return;
        ownerInput.setText(saved.owner);
        repositoryInput.setText(saved.repository);
        branchInput.setText(saved.branch);
        rootInput.setText(saved.rootPath);
        deviceInput.setText(saved.deviceId);
    }

    private void refresh() {
        status.setText("Destino: " + (settings.load() == null ? "não configurado" : "configurado")
                + " | Token: " + (credentials.hasStoredCredential() ? "armazenado no Keystore" : "não configurado")
                + " | Controle remoto: DESATIVADO");
    }

    private EditText field(String hint) {
        EditText value = new EditText(this);
        value.setSingleLine(true);
        value.setHint(hint);
        value.setTextColor(Color.WHITE);
        value.setHintTextColor(Color.GRAY);
        value.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        value.setSaveEnabled(false);
        return value;
    }

    private Button button(String label, Runnable action) {
        Button value = new Button(this);
        value.setText(label);
        value.setOnClickListener(v -> action.run());
        return value;
    }

    private void clearPending() {
        pendingToken = null;
        pendingTarget = null;
        pendingAction = 0;
        if (tokenInput != null) tokenInput.setText("");
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    @Override protected void onDestroy() {
        clearPending();
        super.onDestroy();
    }
}
