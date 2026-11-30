package com.vidiftmax.aibridgebrowser.remote;

/** Pure HTTPS endpoint validation, independent of Android runtime classes. */
public final class RemoteControlRelayConfig {
    private RemoteControlRelayConfig() { }

    public static String normalizeHttpsBaseUrl(String value) {
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException("Endereço HTTPS do relay obrigatório.");
        }
        String candidate = value.trim();
        final java.net.URI uri;
        try { uri = new java.net.URI(candidate); }
        catch (Exception invalid) { throw new IllegalArgumentException("Endereço do relay inválido."); }
        if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null
                || uri.getUserInfo() != null || uri.getQuery() != null || uri.getFragment() != null) {
            throw new IllegalArgumentException("Use HTTPS válido, sem usuário, senha ou parâmetros.");
        }
        while (candidate.endsWith("/")) candidate = candidate.substring(0, candidate.length() - 1);
        return candidate;
    }
}
