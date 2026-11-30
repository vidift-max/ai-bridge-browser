package com.vidiftmax.tabletremotecontrol;

import android.app.Activity;
import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * Honest launcher screen for the Cloudflare-independent control milestone.
 *
 * A read-only GitHub inbox adapter and protocol validation exist in source,
 * but credential provisioning, owner-selected activation, screen return and
 * a complete supported ChatGPT connector workflow are not wired or tested.
 * This screen intentionally exposes no remote-control start action.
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
                "Este aplicativo ainda não está conectado operacionalmente ao ChatGPT. "
                + "O projeto já contém um adaptador de leitura do inbox privado do GitHub "
                + "e validação de comandos, mas a configuração segura da credencial, "
                + "a ativação escolhida pelo proprietário e a integração completa ainda "
                + "não foram ligadas nem testadas.\n\n"
                + "O retorno seguro da tela do tablet ao ChatGPT também não está pronto. "
                + "Nenhuma sessão remota está ativa. Não informe senhas, tokens ou "
                + "credenciais nesta tela.\n\n"
                + "A Cloudflare é apenas um possível site de destino, nunca o transporte "
                + "de controle. Esta versão não oferece um botão para iniciar controle "
                + "remoto enquanto essas condições não forem comprovadas."
        );
        explanation.setTextColor(Color.rgb(205, 211, 222));
        explanation.setTextSize(15);
        explanation.setLineSpacing(dp(5), 1.0f);
        explanation.setGravity(Gravity.CENTER);
        root.addView(explanation);

        Button inboxSetup = new Button(this);
        inboxSetup.setText("Configurar credencial de leitura do inbox");
        inboxSetup.setOnClickListener(v ->
                startActivity(new android.content.Intent(this, GitHubInboxCredentialActivity.class)));
        root.addView(inboxSetup);

        Button receiptSetup = new Button(this);
        receiptSetup.setText("Configurar canal privado de respostas");
        receiptSetup.setOnClickListener(v ->
                startActivity(new android.content.Intent(this, GitHubReceiptSetupActivity.class)));
        root.addView(receiptSetup);

        TextView boundary = new TextView(this);
        boundary.setText("Configurar credenciais não inicia polling, não aprova pareamento e não ativa Acessibilidade ou captura.");
        boundary.setTextColor(Color.rgb(170, 180, 195));
        boundary.setTextSize(13);
        boundary.setGravity(Gravity.CENTER);
        boundary.setPadding(0, dp(16), 0, 0);
        root.addView(boundary);

        scroll.addView(root, new ScrollView.LayoutParams(
                ScrollView.LayoutParams.MATCH_PARENT,
                ScrollView.LayoutParams.WRAP_CONTENT));
        setContentView(scroll);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
