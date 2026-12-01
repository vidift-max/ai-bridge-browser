package com.vidiftmax.tabletremotecontrol;

import android.app.Activity;
import android.graphics.Color;
import android.content.Intent;
import android.media.projection.MediaProjectionManager;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * Honest launcher screen for the Cloudflare-independent control milestone.
 *
 * The GitHub inbox and receipt setup screens and the owner-approved session
 * activation screen are wired. A configured private repository pair and a
 * physical tablet round trip are still required before end-to-end readiness.
 */
public final class LocalControlReadinessActivity extends Activity {
    private static final int REQUEST_ONE_SHOT_CAPTURE = 8301;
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
                "Este aplicativo ainda não possui uma sessão GPT-6 ↔ tablet operacional. "
                + "Agora existem telas locais separadas para configurar o inbox somente leitura "
                + "e o repositório privado de respostas, além de um fluxo de captura PNG única "
                + "com consentimento explícito do Android.\n\n"
                + "O pareamento GitHub agora possui uma tela própria com aprovação local pelo bloqueio "
                + "de tela do Android. O polling só começa após essa aprovação e a configuração "
                + "dos dois repositórios privados. O primeiro comando permitido é GET_DEVICE_STATUS.\n\n"
                + "A permissão Accessibility permite ao Android fornecer a árvore da janela ativa para localizar o campo editável em foco e executar rolagem. O app não lê nem envia o texto já exibido; TYPE envia somente o texto recebido em comando permitido.\n\n"
                + "O vídeo WebRTC e o inbox GitHub ainda são fluxos separados nesta versão; a captura desta tela é PNG única. Nenhuma sessão remota está ativa. Não informe tokens fora das telas locais de configuração. A Cloudflare não é utilizada como transporte do inbox."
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

        Button githubSession = new Button(this);
        githubSession.setText("Parear e aprovar canal GPT-6 ↔ GitHub");
        githubSession.setOnClickListener(v ->
                startActivity(new Intent(this, GitHubOwnerSessionActivity.class)));
        root.addView(githubSession);

        Button capture = new Button(this);
        capture.setText("Autorizar e enviar uma captura real da tela");
        capture.setOnClickListener(v -> requestOneShotCapture());
        root.addView(capture);

        Button stopCapture = new Button(this);
        stopCapture.setText("STOP — interromper captura");
        stopCapture.setOnClickListener(v -> {
            stopService(new Intent(this, ScreenCaptureService.class));
            android.widget.Toast.makeText(this, "Captura interrompida localmente.", android.widget.Toast.LENGTH_SHORT).show();
        });
        root.addView(stopCapture);

        TextView boundary = new TextView(this);
        boundary.setText("Salvar credenciais não inicia polling. A sessão exige aprovação local explícita; STOP e revogação ficam disponíveis na tela de pareamento. A comunicação real ainda depende dos repositórios privados e do teste no tablet.");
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

    private void requestOneShotCapture() {
        MediaProjectionManager manager = (MediaProjectionManager) getSystemService(MEDIA_PROJECTION_SERVICE);
        if (manager == null) {
            android.widget.Toast.makeText(this, "MediaProjection indisponível.", android.widget.Toast.LENGTH_LONG).show();
            return;
        }
        startActivityForResult(manager.createScreenCaptureIntent(), REQUEST_ONE_SHOT_CAPTURE);
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQUEST_ONE_SHOT_CAPTURE) return;
        if (resultCode != RESULT_OK || data == null) {
            android.widget.Toast.makeText(this, "Captura não autorizada.", android.widget.Toast.LENGTH_LONG).show();
            return;
        }
        Intent service = new Intent(this, ScreenCaptureService.class);
        service.putExtra(ScreenCaptureService.EXTRA_RESULT_CODE, resultCode);
        service.putExtra(ScreenCaptureService.EXTRA_RESULT_DATA, data);
        service.putExtra(ScreenCaptureService.EXTRA_UPLOAD_ONE_FRAME, true);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(service);
        else startService(service);
        android.widget.Toast.makeText(this, "Consentimento recebido. Envio privado de uma única captura iniciado.", android.widget.Toast.LENGTH_LONG).show();
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
