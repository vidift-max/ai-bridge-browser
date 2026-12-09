package com.vidiftmax.aibridgebrowser;

import java.net.URI;
import java.net.URISyntaxException;

/** Validates the HTTPS origin of the dedicated AI Bridge Browser API. */
public final class BrowserApiConfig {
    private BrowserApiConfig() { }

    public static String normalizeBaseUrl(String value) {
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException("Endereço da API obrigatório.");
        }
        String candidate = value.trim();
        final URI uri;
        try {
            uri = new URI(candidate);
        } catch (URISyntaxException invalid) {
            throw new IllegalArgumentException("Endereço da API inválido.");
        }
        if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null
                || uri.getUserInfo() != null || uri.getQuery() != null
                || uri.getFragment() != null || (uri.getPath() != null
                && !uri.getPath().isEmpty() && !"/".equals(uri.getPath()))) {
            throw new IllegalArgumentException(
                    "Use um endereço HTTPS válido, sem caminho, usuário, senha ou parâmetros.");
        }
        String normalized = candidate;
        while (normalized.endsWith("/")) {
            normalized = normalized.substring(0, normalized.length() - 1);
        }
        return normalized;
    }
}
