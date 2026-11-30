package com.vidiftmax.tabletremotecontrol;

import android.app.Activity;
import android.content.Intent;
import android.media.projection.MediaProjectionManager;
import android.os.Build;
import android.provider.Settings;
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
    private static final int REQUEST_SCREEN_CAPTURE = 7101;
    private TextView status;
    private MediaProjectionManager projectionManager;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        projectionManager = (MediaProjectionManager) getSystemService(MEDIA_PROJECTION_SERVICE);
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

        Button startCapture = new Button(this);
        startCapture.setText("Autorizar captura de tela");
        startCapture.setAllCaps(false);
        startCapture.setOnClickListener(v -> requestScreenCapture());
        LinearLayout.LayoutParams captureParams = matchWrap();
        captureParams.topMargin = dp(24);
        root.addView(startCapture, captureParams);

        Button accessibility = new Button(this);
        accessibility.setText("Configurar permissão de controle");
        accessibility.setAllCaps(false);
        accessibility.setOnClickListener(v ->
                startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        LinearLayout.LayoutParams accessibilityParams = matchWrap();
        accessibilityParams.topMargin = dp(12);
        root.addView(accessibility, accessibilityParams);

        Button stop = new Button(this);
        stop.setText("STOP — encerrar acesso remoto");
        stop.setAllCaps(false);
        stop.setOnClickListener(v -> {
            stopService(new Intent(this, ScreenCaptureService.class));
            status.setText("STOP local enviado. A captura de tela foi encerrada.");
        });
        LinearLayout.LayoutParams stopParams = matchWrap();
        stopParams.topMargin = dp(28);
        root.addView(stop, stopParams);

        setContentView(root);
    }

    private void requestScreenCapture() {
        if (projectionManager == null) {
            status.setText("MediaProjection indisponível neste dispositivo.");
            return;
        }
        // Android displays its own system consent dialog; this app never bypasses it.
        startActivityForResult(projectionManager.createScreenCaptureIntent(), REQUEST_SCREEN_CAPTURE);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQUEST_SCREEN_CAPTURE) return;
        if (resultCode != RESULT_OK || data == null) {
            status.setText("Captura não autorizada. Nenhuma tela foi capturada.");
            return;
        }
        Intent service = new Intent(this, ScreenCaptureService.class);
        service.putExtra(ScreenCaptureService.EXTRA_RESULT_CODE, resultCode);
        service.putExtra(ScreenCaptureService.EXTRA_RESULT_DATA, data);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(service);
        else startService(service);
        status.setText("Consentimento recebido. Inicializando captura local; ainda não há transmissão remota.");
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
