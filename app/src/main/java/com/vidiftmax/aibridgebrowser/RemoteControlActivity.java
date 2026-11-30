package com.vidiftmax.aibridgebrowser;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.vidiftmax.aibridgebrowser.remote.RemoteAccessibilityService;
import com.vidiftmax.aibridgebrowser.remote.RemoteSessionManager;
import com.vidiftmax.aibridgebrowser.remote.RemoteSessionState;

/**
 * Local safety console. It deliberately does not create a network pairing or remote-control link.
 */
public final class RemoteControlActivity extends Activity {
    private static final int BG = 0xFF101827;
    private static final int SURFACE = 0xFF1B293B;
    private static final int ACCENT = 0xFFD4B470;
    private static final int TEXT = 0xFFF4F7FB;
    private static final int MUTED = 0xFFB5C2D1;

    private TextView stateView;
    private TextView serviceView;
    private TextView explanationView;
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

        LinearLayout notice = card();
        notice.addView(label("IMPORTANTE", 12, ACCENT, true));
        explanationView = label(
                "Esta tela ainda não conecta o tablet pela internet. O servidor de pareamento, a entrega de comandos e a transmissão de tela ainda não foram implementados. Preparar pareamento aqui só altera o estado local; não cria um código remoto nem concede acesso.",
                13, TEXT, false);
        notice.addView(explanationView);
        page.addView(notice);

        Button prepare = button("Preparar pareamento local");
        prepare.setOnClickListener(v -> {
            try {
                manager.beginPairing();
                refreshStatus();
                Toast.makeText(this, "Preparação local iniciada. Nenhum acesso remoto foi concedido.", Toast.LENGTH_LONG).show();
            } catch (IllegalStateException error) {
                Toast.makeText(this, "Não foi possível preparar: " + error.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
        page.addView(prepare);

        Button stop = button("PARAR AGORA · interromper sessão");
        stop.setOnClickListener(v -> {
            manager.stop();
            refreshStatus();
            Toast.makeText(this, "Sessão local interrompida.", Toast.LENGTH_SHORT).show();
        });
        page.addView(stop);

        Button revoke = button("Revogar autorização local");
        revoke.setOnClickListener(v -> {
            manager.revoke();
            refreshStatus();
            Toast.makeText(this, "Autorização local revogada.", Toast.LENGTH_SHORT).show();
        });
        page.addView(revoke);

        Button accessibility = button("Abrir configurações de acessibilidade");
        accessibility.setOnClickListener(v -> {
            new android.app.AlertDialog.Builder(this)
                    .setTitle("Permissão do Android")
                    .setMessage("O serviço de acessibilidade não será ativado automaticamente. Se você decidir habilitá-lo, o Android mostrará a tela oficial de configurações. A ativação concede poderes sensíveis ao serviço; faça isso somente quando entender e confiar no código.")
                    .setNegativeButton("Cancelar", null)
                    .setPositiveButton("Abrir configurações", (dialog, which) ->
                            startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)))
                    .show();
        });
        page.addView(accessibility);

        Button back = button("Voltar");
        back.setOnClickListener(v -> finish());
        page.addView(back);

        page.addView(label(
                "Ainda bloqueado: pareamento remoto, aprovação recebida de outro dispositivo, comandos pela rede, captura de tela e WebRTC.",
                12, MUTED, false));
        setContentView(scroll);
        refreshStatus();
    }

    @Override protected void onResume() {
        super.onResume();
        refreshStatus();
    }

    private void refreshStatus() {
        if (stateView == null || manager == null) return;
        RemoteSessionState state = manager.state();
        stateView.setText(state.name());
        serviceView.setText(isAccessibilityEnabled()
                ? "Acessibilidade: habilitada nas configurações do Android · transporte remoto ainda ausente"
                : "Acessibilidade: desabilitada · nenhuma permissão foi solicitada automaticamente");
        if (state == RemoteSessionState.ACTIVE) {
            explanationView.setText("Existe uma sessão marcada como ativa no estado local. A tela de rede ainda não está conectada; use PARAR ou REVOGAR para encerrar.");
        } else {
            explanationView.setText("Esta tela ainda não conecta o tablet pela internet. O servidor de pareamento, a entrega de comandos e a transmissão de tela ainda não foram implementados. Preparar pareamento aqui só altera o estado local; não cria um código remoto nem concede acesso.");
        }
    }

    private boolean isAccessibilityEnabled() {
        String enabled = Settings.Secure.getString(getContentResolver(),
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        if (enabled == null) return false;
        String expected = new android.content.ComponentName(this,
                RemoteAccessibilityService.class).flattenToString();
        for (String component : enabled.split(":")) {
            if (expected.equalsIgnoreCase(component)) return true;
        }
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
