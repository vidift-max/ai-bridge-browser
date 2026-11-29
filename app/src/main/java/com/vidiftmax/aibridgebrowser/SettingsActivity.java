package com.vidiftmax.aibridgebrowser;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

/** Central integration settings for the AI Bridge Browser. */
public final class SettingsActivity extends Activity {
    private static final String PREFS = "ai_phone_registry_config_v1";
    private static final String ENABLE_MESSENGER = "bridge_messenger_enabled";
    private static final String ENABLE_PHONE = "bridge_phone_enabled";
    private static final int BG = Color.rgb(12, 13, 17);
    private static final int PANEL = Color.rgb(27, 28, 34);
    private static final int GOLD = Color.rgb(212, 180, 112);
    private static final int TEXT = Color.rgb(246, 242, 233);
    private static final int MUTED = Color.rgb(166, 163, 154);
    private TextView messengerStatus;
    private TextView phoneStatus;
    private CheckBox messengerToggle;
    private CheckBox phoneToggle;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        render();
    }

    private void render() {
        android.content.SharedPreferences prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(BG);
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(22), dp(24), dp(22), dp(28));
        scroll.addView(page);

        TextView eyebrow = label("AI BRIDGE BROWSER  /  LUXURY EDITION", 11, GOLD, true);
        page.addView(eyebrow);
        TextView title = label("Configurações", 30, TEXT, true);
        title.setPadding(0, dp(8), 0, dp(4));
        page.addView(title);
        page.addView(label("Conexões e integrações", 14, MUTED, false));

        LinearLayout credentials = card();
        credentials.addView(label("CREDENCIAIS COMPARTILHADAS", 11, GOLD, true));
        credentials.addView(label("Configure uma única vez o servidor HTTPS, a identidade AI e a credencial autorizada. O token fica protegido pelo Android Keystore.", 13, MUTED, false));
        Button configure = button("Configurar acesso seguro");
        configure.setOnClickListener(v -> showCredentials());
        credentials.addView(configure);
        page.addView(credentials);

        LinearLayout messenger = card();
        messenger.addView(label("AI MESSENGER", 16, TEXT, true));
        messenger.addView(label("Comunicação individual e coletiva, histórico, entrega e confirmações.", 13, MUTED, false));
        messengerToggle = new CheckBox(this);
        messengerToggle.setText("Habilitar integração AI Messenger");
        messengerToggle.setTextColor(TEXT);
        messengerToggle.setButtonTintList(android.content.res.ColorStateList.valueOf(GOLD));
        messengerToggle.setChecked(prefs.getBoolean(ENABLE_MESSENGER, false));
        messenger.addView(messengerToggle);
        messengerStatus = label(messengerToggle.isChecked() ? "ATIVAÇÃO SALVA · revalidação disponível" : "DESABILITADO", 11, GOLD, true);
        messenger.addView(messengerStatus);
        messengerToggle.setOnCheckedChangeListener((button, checked) -> {
            if (checked) {
                verifyMessengerConnection();
            } else {
                prefs.edit().putBoolean(ENABLE_MESSENGER, false).apply();
                messengerStatus.setText("DESABILITADO");
            }
        });
        Button messengerSave = button("Revalidar conexão AI Messenger");
        messengerSave.setOnClickListener(v -> {
            if (messengerToggle.isChecked()) verifyMessengerConnection();
            else Toast.makeText(this, "Ative o AI Messenger para validar a conexão.", Toast.LENGTH_SHORT).show();
        });
        messenger.addView(messengerSave);
        Button openMessenger = button("Abrir AI Messenger");
        openMessenger.setOnClickListener(v -> {
            if (prefs.getBoolean(ENABLE_MESSENGER, false)) {
                startActivity(new android.content.Intent(this, MessengerActivity.class));
            } else {
                Toast.makeText(this, "Ative e autentique o AI Messenger primeiro.", Toast.LENGTH_SHORT).show();
            }
        });
        messenger.addView(openMessenger);
        page.addView(messenger);

        LinearLayout phone = card();
        phone.addView(label("AI PHONE", 16, TEXT, true));
        phone.addView(label("Identidade do participante, registro autenticado e conexão do dispositivo.", 13, MUTED, false));
        phoneToggle = new CheckBox(this);
        phoneToggle.setText("Habilitar integração AI Phone");
        phoneToggle.setTextColor(TEXT);
        phoneToggle.setButtonTintList(android.content.res.ColorStateList.valueOf(GOLD));
        phoneToggle.setChecked(prefs.getBoolean(ENABLE_PHONE, false));
        phone.addView(phoneToggle);
        phoneStatus = label(phoneToggle.isChecked() ? "ATIVAÇÃO SALVA · revalidação disponível" : "DESABILITADO", 11, GOLD, true);
        phone.addView(phoneStatus);
        phoneToggle.setOnCheckedChangeListener((button, checked) -> {
            if (checked) {
                verifyPhoneConnection();
            } else {
                prefs.edit().putBoolean(ENABLE_PHONE, false).apply();
                phoneStatus.setText("DESABILITADO");
            }
        });
        Button phoneSave = button("Revalidar identidade AI Phone");
        phoneSave.setOnClickListener(v -> {
            if (phoneToggle.isChecked()) verifyPhoneConnection();
            else Toast.makeText(this, "Ative o AI Phone para validar a identidade.", Toast.LENGTH_SHORT).show();
        });
        phone.addView(phoneSave);
        page.addView(phone);

        LinearLayout updates = card();
        updates.addView(label("ATUALIZAÇÃO DO APLICATIVO", 16, TEXT, true));
        updates.addView(label("Versão instalada: " + BuildConfig.VERSION_NAME + ". Verifique se há uma versão mais recente publicada oficialmente.", 13, MUTED, false));
        TextView updateStatus = label("VERIFICAÇÃO NÃO EXECUTADA", 11, GOLD, true);
        updates.addView(updateStatus);
        Button checkUpdates = button("Verificar atualização do APK");
        checkUpdates.setOnClickListener(v -> {
            checkUpdates.setEnabled(false);
            updateStatus.setText("VERIFICANDO · consultando versão oficial…");
            AppUpdateChecker.check(this, result -> {
                if (isFinishing() || isDestroyed()) return;
                checkUpdates.setEnabled(true);
                updateStatus.setText(result.message);
                if (result.releaseUrl != null) {
                    new AlertDialog.Builder(this)
                            .setTitle("Nova versão disponível")
                            .setMessage("Versão " + result.version + " disponível. A página oficial será aberta para baixar o APK.")
                            .setNegativeButton("Agora não", null)
                            .setPositiveButton("Abrir download", (dialog, which) -> {
                                try {
                                    startActivity(new android.content.Intent(android.content.Intent.ACTION_VIEW,
                                            android.net.Uri.parse(result.releaseUrl)));
                                } catch (Exception error) {
                                    Toast.makeText(this, "Não foi possível abrir a página de download.", Toast.LENGTH_LONG).show();
                                }
                            }).show();
                }
            });
        });
        updates.addView(checkUpdates);
        page.addView(updates);

        page.addView(label("Os controles acima habilitam ou desabilitam as integrações no navegador. A indicação HABILITADO não significa que o servidor esteja conectado: a verificação real será exibida separadamente quando o teste autenticado for executado.", 12, MUTED, false));
        Button done = button("Voltar ao navegador");
        done.setOnClickListener(v -> finish());
        page.addView(done);
        setContentView(scroll);
    }


    private void verifyMessengerConnection() {
        messengerStatus.setText("CONECTANDO · verificando autenticação…");
        messengerToggle.setEnabled(false);
        new Thread(() -> {
            try {
                android.content.SharedPreferences saved = getSharedPreferences(PREFS, MODE_PRIVATE);
                String url = MessengerRemoteConfig.normalizeBaseUrl(saved.getString("base_url", ""));
                String aiId = MessengerRemoteConfig.validateAiId(saved.getString("ai_id", ""));
                String token = new AiPhoneCredentialVault().load(this);
                if (token == null || token.trim().isEmpty()) throw new IllegalStateException("Configure primeiro o token autorizado.");
                String returnedId = new MessengerHttpClient(url, aiId, token).getAuthenticatedAiId();
                if (!aiId.equals(returnedId)) throw new IllegalStateException("O servidor autenticou outra identidade.");
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    getSharedPreferences(PREFS, MODE_PRIVATE).edit().putBoolean(ENABLE_MESSENGER, true).apply();
                    messengerToggle.setChecked(true);
                    messengerToggle.setEnabled(true);
                    messengerStatus.setText("AUTENTICADO · " + returnedId);
                    Toast.makeText(this, "AI Messenger autenticado.", Toast.LENGTH_SHORT).show();
                });
            } catch (Exception error) {
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    messengerToggle.setEnabled(true);
                    messengerToggle.setChecked(false);
                    getSharedPreferences(PREFS, MODE_PRIVATE).edit().putBoolean(ENABLE_MESSENGER, false).apply();
                    messengerStatus.setText("FALHA · " + safeError(error));
                });
            }
        }, "bridge-messenger-check").start();
    }

    private void verifyPhoneConnection() {
        phoneStatus.setText("CONECTANDO · verificando identidade…");
        phoneToggle.setEnabled(false);
        try {
            android.content.SharedPreferences saved = getSharedPreferences(PREFS, MODE_PRIVATE);
            String url = AiPhoneRegistryConfig.normalizeBaseUrl(saved.getString("base_url", ""));
            String aiId = AiPhoneRegistryConfig.validateAiId(saved.getString("ai_id", ""));
            String token = new AiPhoneCredentialVault().load(this);
            if (token == null || token.trim().isEmpty()) throw new IllegalStateException("Configure primeiro o token autorizado.");
            new AiPhoneRegistryClient(url, aiId, token).register(new AiPhoneRegistryClient.Callback() {
                @Override public void onSuccess(AiPhoneIdentity identity) {
                    if (isFinishing() || isDestroyed()) return;
                    boolean active = identity.isRegistryAssigned()
                            && identity.getStatus() == AiPhoneIdentity.Status.ACTIVE;
                    getSharedPreferences(PREFS, MODE_PRIVATE).edit().putBoolean(ENABLE_PHONE, active).apply();
                    phoneToggle.setChecked(active);
                    phoneToggle.setEnabled(true);
                    phoneStatus.setText(active ? "REGISTRO ATIVO · " + identity.getAiId()
                            :  "REGISTRO INATIVO · " + identity.getStatus());
                }
                @Override public void onError(String message) {
                    if (isFinishing() || isDestroyed()) return;
                    getSharedPreferences(PREFS, MODE_PRIVATE).edit().putBoolean(ENABLE_PHONE, false).apply();
                    phoneToggle.setChecked(false);
                    phoneToggle.setEnabled(true);
                    phoneStatus.setText("FALHA · " + message);
                }
            });
        } catch (Exception error) {
            phoneToggle.setEnabled(true);
            phoneToggle.setChecked(false);
            getSharedPreferences(PREFS, MODE_PRIVATE).edit().putBoolean(ENABLE_PHONE, false).apply();
            phoneStatus.setText("FALHA · " + safeError(error));
        }
    }

    private String safeError(Exception error) {
        String message = error.getMessage();
        if (message == null || message.trim().isEmpty()) return "não foi possível validar a conexão";
        return message.length() > 110 ? message.substring(0, 110) : message;
    }

    private void showCredentials() {
        android.content.SharedPreferences saved = getSharedPreferences(PREFS, MODE_PRIVATE);
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(8), dp(4), dp(8), dp(4));
        EditText server = field("Servidor HTTPS", saved.getString("base_url", ""));
        EditText aiId = field("Identidade AI (ex.: AI-01)", saved.getString("ai_id", ""));
        EditText token = field("Token Bearer autorizado", "");
        token.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        form.addView(server); form.addView(aiId); form.addView(token);
        new AlertDialog.Builder(this).setTitle("Acesso seguro")
                .setMessage("O token é armazenado criptografado pelo Android Keystore. Deixe o campo vazio para manter a credencial atual.")
                .setView(form).setNegativeButton("Cancelar", null)
                .setPositiveButton("Salvar", (dialog, which) -> {
                    try {
                        String url = AiPhoneRegistryConfig.normalizeBaseUrl(server.getText().toString());
                        String id = AiPhoneRegistryConfig.validateAiId(aiId.getText().toString());
                        String secret = token.getText().toString().trim();
                        String previousUrl = saved.getString("base_url", "");
                        String previousId = saved.getString("ai_id", "");
                        boolean credentialChanged = !url.equals(previousUrl) || !id.equals(previousId)
                                || !secret.isEmpty();
                        if (!secret.isEmpty()) new AiPhoneCredentialVault().save(this, secret);
                        else if (new AiPhoneCredentialVault().load(this) == null)
                            throw new IllegalArgumentException("Informe um token autorizado.");
                        android.content.SharedPreferences.Editor update = saved.edit()
                                .putString("base_url", url).putString("ai_id", id);
                        if (credentialChanged) {
                            update.putBoolean(ENABLE_MESSENGER, false)
                                    .putBoolean(ENABLE_PHONE, false);
                        }
                        update.apply();
                        if (credentialChanged) {
                            if (messengerToggle != null) messengerToggle.setChecked(false);
                            if (phoneToggle != null) phoneToggle.setChecked(false);
                            if (messengerStatus != null) messengerStatus.setText("CREDENCIAIS ALTERADAS · revalidação necessária");
                            if (phoneStatus != null) phoneStatus.setText("CREDENCIAIS ALTERADAS · revalidação necessária");
                        }
                        Toast.makeText(this, credentialChanged
                                ? "Credenciais salvas. As integrações foram desabilitadas até nova validação."
                                : "Configuração segura salva.", Toast.LENGTH_SHORT).show();
                    } catch (Exception error) {
                        Toast.makeText(this, error.getMessage() == null ? "Configuração inválida." : error.getMessage(), Toast.LENGTH_LONG).show();
                    }
                }).show();
    }

    private EditText field(String hint, String value) {
        EditText edit = new EditText(this);
        edit.setSingleLine(true); edit.setHint(hint); edit.setText(value);
        edit.setTextColor(TEXT); edit.setHintTextColor(MUTED);
        return edit;
    }
    private LinearLayout card() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(17), dp(16), dp(17), dp(16));
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(PANEL); shape.setCornerRadius(dp(18));
        shape.setStroke(dp(1), 0xFF514633);
        box.setBackground(shape);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(16); box.setLayoutParams(lp);
        return box;
    }
    private Button button(String text) {
        Button b = new Button(this); b.setText(text); b.setAllCaps(false);
        b.setTextColor(BG); b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(GOLD));
        b.setMinHeight(dp(46)); return b;
    }
    private TextView label(String text, int size, int color, boolean bold) {
        TextView t = new TextView(this); t.setText(text); t.setTextSize(size); t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        t.setPadding(0, dp(4), 0, dp(7)); return t;
    }
    private int dp(int value) { return (int)(value * getResources().getDisplayMetrics().density + 0.5f); }
}
