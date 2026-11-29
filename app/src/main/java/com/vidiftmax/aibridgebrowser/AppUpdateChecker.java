package com.vidiftmax.aibridgebrowser;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/** Checks the official GitHub Releases endpoint; installation remains user-approved by Android. */
public final class AppUpdateChecker {
    private static final String RELEASE_API =
            "https://api.github.com/repos/vidift-max/ai-bridge-browser/releases/latest";
    private AppUpdateChecker() {}

    public interface Callback { void onResult(Result result); }

    public static final class Result {
        public final String message;
        public final String version;
        public final String releaseUrl;
        Result(String message, String version, String releaseUrl) {
            this.message = message;
            this.version = version;
            this.releaseUrl = releaseUrl;
        }
    }

    public static void check(Context context, Callback callback) {
        Context app = context.getApplicationContext();
        Handler main = new Handler(Looper.getMainLooper());
        new Thread(() -> {
            Result result;
            HttpURLConnection connection = null;
            try {
                connection = (HttpURLConnection) new URL(RELEASE_API).openConnection();
                connection.setRequestMethod("GET");
                connection.setConnectTimeout(10000);
                connection.setReadTimeout(10000);
                connection.setRequestProperty("Accept", "application/vnd.github+json");
                connection.setRequestProperty("User-Agent", "AI-Bridge-Browser-Android");
                int status = connection.getResponseCode();
                if (status == 404) {
                    result = new Result("NENHUMA VERSÃO ESTÁVEL PUBLICADA AINDA", null, null);
                } else if (status != 200) {
                    result = new Result("NÃO FOI POSSÍVEL VERIFICAR · HTTP " + status, null, null);
                } else {
                    String json = readAll(connection.getInputStream());
                    JSONObject release = new JSONObject(json);
                    String tag = release.optString("tag_name", "").trim();
                    String url = release.optString("html_url", "").trim();
                    String remote = tag.startsWith("v") || tag.startsWith("V") ? tag.substring(1) : tag;
                    if (!isVersion(remote) || !url.startsWith("https://github.com/vidift-max/ai-bridge-browser/releases/")) {
                        result = new Result("RESPOSTA DE VERSÃO INVÁLIDA · nenhuma ação realizada", null, null);
                    } else if (compareVersions(remote, BuildConfig.VERSION_NAME) > 0) {
                        result = new Result("NOVA VERSÃO DISPONÍVEL · " + tag, remote, url);
                    } else {
                        result = new Result("APLICATIVO ATUALIZADO · versão " + BuildConfig.VERSION_NAME, remote, null);
                    }
                }
            } catch (Exception error) {
                result = new Result("FALHA NA VERIFICAÇÃO · confira a internet e tente novamente", null, null);
            } finally {
                if (connection != null) connection.disconnect();
            }
            Result completed = result;
            main.post(() -> callback.onResult(completed));
        }, "app-update-check").start();
    }

    private static String readAll(InputStream input) throws Exception {
        try (InputStream in = input; ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[4096];
            int count;
            while ((count = in.read(buffer)) != -1) out.write(buffer, 0, count);
            if (out.size() > 256 * 1024) throw new IllegalStateException("Release metadata too large");
            return out.toString("UTF-8");
        }
    }

    private static boolean isVersion(String value) {
        return value != null && value.matches("[0-9]+\\.[0-9]+\\.[0-9]+");
    }

    private static int compareVersions(String left, String right) {
        String[] a = left.split("\\.");
        String[] b = right.split("\\.");
        for (int i = 0; i < 3; i++) {
            long x = Long.parseLong(a[i]);
            long y = Long.parseLong(b[i]);
            if (x != y) return Long.compare(x, y);
        }
        return 0;
    }
}
