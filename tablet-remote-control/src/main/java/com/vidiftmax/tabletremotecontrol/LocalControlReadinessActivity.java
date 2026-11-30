package com.vidiftmax.tabletremotecontrol;

import android.app.Activity;
import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * Honest launcher screen for the Cloudflare-independent control milestone.
 *
 * The local companion transport and a supported ChatGPT connector do not
 * exist yet. This screen intentionally exposes no remote-control start action.
 */
public final class LocalControlReadinessActivity extends Activity {
    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(Color.rgb(13, 17, 25));

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER);
        root.setPadding(dp(28), dp(32), dp(28), dp(32));
        root.setBackgroundColor(Color.rgb(13, 17, 25));

        TextView title = new TextView(this);
        title.setText("TABLET LOCAL CONTROL");
        title.setTextColor(Color.rgb(226, 190, 112));
        title.setTextSize(22);
        title.setGravity(Gravity.CENTER);
        root.addView(title);

        TextView stateLabel = new TextView(this);
        stateLabel.setText("PREPARAÇÃO — CONTROLE REMOTO DESATIVADO");
        stateLabel.setTextColor(Color.WHITE);
        stateLabel.setTextSize(16);
        stateLabel.setGravity(Gravity.CENTER);
        stateLabel.setPadding(0, dp(24), 0, dp(12));
        root.addView(stateLabel);

        TextView explanation = new TextView(this);
        explanation.setText(
                "Este aplicativo ainda não está conectado ao ChatGPT. "
                + "O canal local autenticado, o envio seguro da tela e um conector "
                + "ChatGPT compatível ainda precisam ser implementados e testados.\n\n"
                + "Nenhuma sessão remota está ativa. Não informe senhas, tokens ou "
                + "credenciais nesta tela. A Cloudflare é apenas um possível site "
                + "de destino, nunca o transporte de controle.\n\n"
                + "A versão de desenvolvimento não oferece um botão para iniciar "
                + "controle remoto enquanto essas condições não forem comprovadas."
        );
        explanation.setTextColor(Color.rgb(205, 211, 222));
        explanation.setTextSize(15);
        explanation.setLineSpacing(dp(5), 1.0f);
        explanation.setGravity(Gravity.CENTER);
        root.addView(explanation);

        scroll.addView(root, new ScrollView.LayoutParams(
                ScrollView.LayoutParams.MATCH_PARENT,
                ScrollView.LayoutParams.WRAP_CONTENT));
        setContentView(scroll);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
