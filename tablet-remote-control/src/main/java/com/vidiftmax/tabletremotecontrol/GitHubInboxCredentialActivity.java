package com.vidiftmax.tabletremotecontrol;

import android.app.Activity;
import android.app.KeyguardManager;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.text.InputType;
import android.text.method.PasswordTransformationMethod;
import android.view.Gravity;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.ScrollView;
import android.widget.Toast;

import com.vidiftmax.tabletremotecontrol.remote.AndroidKeystoreGitHubCredentials;
import com.vidiftmax.tabletremotecontrol.remote.GitHubInboxCredentialPolicy;

/**
 * Owner-local provisioning and revocation of the read-only GitHub inbox token.
 * This screen never starts polling, enables remote control, or grants Accessibility.
 */
public final class GitHubInboxCredentialActivity extends Activity {
    private static final int REQUEST_OWNER_AUTH = 5101;
    private static final int ACTION_STORE = 1;
    private static final int ACTION_REVOKE = 2;

    private EditText tokenInput;
    private TextView status;
    private AndroidKeystoreGitHubCredentials credentials;
    private int pendingAction;
    private String pendingToken;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        credentials = new AndroidKeystoreGitHubCredentials(this);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(Color.rgb(13, 17, 25));

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(24), dp(28), dp(24), dp(24));
        root.setBackgroundColor(Color.rgb(13, 17, 25));

        TextView title = new TextView(this);
        title.setText("CREDENCIAL DO INBOX PRIVADO");
        title.setTextColor(Color.rgb(226, 190, 112));
        title.setTextSize(20);
        root.addView(title);

        TextView note = new TextView(this);
        note.setText("Armazenamento local protegido pelo Android Keystore. "
                + "Use somente um token fine-grained do repositório privado de controle, "
                + "com Contents: Read-only. Não use token com escrita, administração ou workflows. "
                + "Salvar aqui não conecta nem ativa o controle remoto.");
        note.setTextColor(Color.rgb(205, 211, 222));
        note.setTextSize(14);
        note.setPadding(0, dp(16), 0, dp(16));
        root.addView(note);

        status = new TextView(this);
        status.setTextColor(Color.WHITE);
        status.setTextSize(14);
        status.setPadding(0, 0, 0, dp(12));
        root.addView(status);
        refreshStatus();

        tokenInput = new EditText(this);
        tokenInput.setSingleLine(true);
        tokenInput.setTextColor(Color.WHITE);
        tokenInput.setHintTextColor(Color.GRAY);
        tokenInput.setHint("Token GitHub (não será exibido após salvar)");
        tokenInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        tokenInput.setTransformationMethod(PasswordTransformationMethod.getInstance());
        tokenInput.setImportantForAutofill(android.view.View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS);
        tokenInput.setSelectAllOnFocus(false);
        tokenInput.setSaveEnabled(false);
        root.addView(tokenInput);

        Button save = new Button(this);
        save.setText("Salvar / substituir token");
        save.setOnClickListener(v -> requestOwnerAuthentication(ACTION_STORE));
        root.addView(save);

        Button revoke = new Button(this);
        revoke.setText("Revogar credencial armazenada");
        revoke.setOnClickListener(v -> requestOwnerAuthentication(ACTION_REVOKE));
        root.addView(revoke);

        TextView safety = new TextView(this);
        safety.setText("A autenticação usa o bloqueio de tela do próprio Android. "
                + "Sem bloqueio de tela seguro, a operação é recusada. "
                + "A revogação local apaga o token cifrado e a chave Keystore.");
        safety.setTextColor(Color.rgb(170, 180, 195));
        safety.setTextSize(13);
        safety.setPadding(0, dp(18), 0, 0);
        root.addView(safety);

        scroll.addView(root, new ScrollView.LayoutParams(
                ScrollView.LayoutParams.MATCH_PARENT, ScrollView.LayoutParams.WRAP_CONTENT));
        setContentView(scroll);
    }

    private void requestOwnerAuthentication(int action) {
        if (action == ACTION_STORE) {
            String candidate = tokenInput.getText().toString();
            if (!GitHubInboxCredentialPolicy.isValid(candidate)) {
                tokenInput.setError("Formato de token inválido.");
                return;
            }
            pendingToken = candidate;
        } else {
            pendingToken = null;
        }

        KeyguardManager keyguard = getSystemService(KeyguardManager.class);
        if (keyguard == null || !keyguard.isDeviceSecure()) {
            pendingToken = null;
            Toast.makeText(this, "Configure um bloqueio de tela seguro no Android.", Toast.LENGTH_LONG).show();
            return;
        }
        Intent confirmation = keyguard.createConfirmDeviceCredentialIntent(
                "Confirmar proprietário", "Autorize esta operação localmente.");
        if (confirmation == null) {
            pendingToken = null;
            Toast.makeText(this, "Autenticação local indisponível. Operação bloqueada.", Toast.LENGTH_LONG).show();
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
                Toast.makeText(this, "Autenticação não confirmada. Nenhuma alteração realizada.", Toast.LENGTH_LONG).show();
                return;
            }
            if (pendingAction == ACTION_STORE && pendingToken != null) {
                credentials.storeBearerToken(pendingToken);
                tokenInput.setText("");
                Toast.makeText(this, "Credencial protegida armazenada localmente.", Toast.LENGTH_LONG).show();
            } else if (pendingAction == ACTION_REVOKE) {
                credentials.clear();
                Toast.makeText(this, "Credencial local revogada.", Toast.LENGTH_LONG).show();
            }
            refreshStatus();
        } catch (Exception failure) {
            Toast.makeText(this, "Não foi possível concluir a operação segura.", Toast.LENGTH_LONG).show();
        } finally {
            pendingToken = null;
            pendingAction = 0;
            if (tokenInput != null) tokenInput.setText("");
        }
    }

    private void refreshStatus() {
        status.setText(credentials.hasStoredCredential()
                ? "Estado: credencial armazenada (integridade será verificada ao utilizá-la)."
                : "Estado: nenhuma credencial armazenada.");
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    @Override protected void onDestroy() {
        pendingToken = null;
        if (tokenInput != null) tokenInput.setText("");
        super.onDestroy();
    }
}
