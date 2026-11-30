package com.vidiftmax.tabletremotecontrol;

import android.app.Activity;
import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Standalone launcher for the tablet remote-control application.
 * Remote access is deliberately unavailable until pairing, consent,
 * screen transport and command execution are implemented and verified.
 */
public final class MainActivity extends Activity {
    private TextView status;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        render();
    }

    private void render() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.setPadding(dp(24), dp(36), dp(24), dp(24));
        root.setBackgroundColor(Color.rgb(13, 17, 25));

        TextView title = new TextView(this);
        title.setText("TABLET REMOTE CONTROL");
        title.setTextColor(Color.rgb(226, 190, 112));
        title.setTextSize(22);
        title.setGravity(Gravity.CENTER);
        title.setLetterSpacing(0.08f);
        root.addView(title, matchWrap());

        TextView subtitle = new TextView(this);
        subtitle.setText("Controle remoto seguro do seu tablet");
        subtitle.setTextColor(Color.WHITE);
        subtitle.setTextSize(16);
        subtitle.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams subtitleParams = matchWrap();
        subtitleParams.topMargin = dp(14);
        root.addView(subtitle, subtitleParams);

        status = new TextView(this);
        status.setText("APLICATIVO INDEPENDENTE\n\nO módulo próprio do controlador foi criado. "
                + "Pareamento, transmissão de tela e execução remota ainda estão bloqueados "
                + "até serem implementados e testados.");
        status.setTextColor(Color.rgb(205, 211, 222));
        status.setTextSize(14);
        status.setGravity(Gravity.CENTER);
        status.setLineSpacing(dp(5), 1.0f);
        LinearLayout.LayoutParams statusParams = matchWrap();
        statusParams.topMargin = dp(32);
        root.addView(status, statusParams);

        Button stop = new Button(this);
        stop.setText("STOP — encerrar acesso remoto");
        stop.setAllCaps(false);
        stop.setOnClickListener(v -> status.setText(
                "STOP solicitado. Nenhuma sessão remota está ativa neste build inicial."));
        LinearLayout.LayoutParams stopParams = matchWrap();
        stopParams.topMargin = dp(28);
        root.addView(stop, stopParams);

        setContentView(root);
    }

    private LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
