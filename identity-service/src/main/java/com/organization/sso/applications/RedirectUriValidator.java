package com.organization.sso.applications;

import com.organization.sso.exceptions.BadRequestException;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.LinkedHashSet;

@Component
public class RedirectUriValidator {

    private static final Set<String> LOCAL_HOSTS = Set.of("localhost", "127.0.0.1", "::1", "[::1]");

    public List<String> validateRedirectUris(List<String> uris) {
        if (uris == null || uris.isEmpty()) {
            throw new BadRequestException("At least one redirect URI is required.");
        }
        LinkedHashSet<String> result = new LinkedHashSet<>();
        for (String uri : uris) {
            result.add(validate(uri, "redirect URI", false));
        }
        return List.copyOf(result);
    }

    public List<String> validatePostLogoutUris(List<String> uris) {
        if (uris == null) {
            return List.of();
        }
        LinkedHashSet<String> result = new LinkedHashSet<>();
        for (String uri : uris) {
            result.add(validate(uri, "post-logout redirect URI", false));
        }
        return List.copyOf(result);
    }

    public String validateBackchannelUri(String uri) {
        if (uri == null || uri.isBlank()) {
            return null;
        }
        return validate(uri, "back-channel logout URI", true);
    }

    private String validate(String value, String label, boolean backchannel) {
        String trimmed = value == null ? "" : value.trim();
        if (trimmed.isEmpty()) {
            throw new BadRequestException("The " + label + " must not be blank.");
        }
        if (trimmed.contains("*")) {
            throw new BadRequestException("Wildcards are not permitted in the " + label + ".");
        }
        URI uri;
        try {
            uri = new URI(trimmed);
        } catch (URISyntaxException ex) {
            throw new BadRequestException("The " + label + " is not a valid URI.");
        }
        if (!uri.isAbsolute() || uri.getScheme() == null) {
            throw new BadRequestException("The " + label + " must be an absolute URI.");
        }
        String scheme = uri.getScheme().toLowerCase(Locale.ROOT);
        if (!scheme.equals("https") && !scheme.equals("http")) {
            throw new BadRequestException("The " + label + " must use HTTPS.");
        }
        if (uri.getFragment() != null) {
            throw new BadRequestException("The " + label + " must not contain a fragment.");
        }
        if (uri.getUserInfo() != null) {
            throw new BadRequestException("The " + label + " must not contain user information.");
        }
        String host = uri.getHost() == null ? "" : uri.getHost().toLowerCase(Locale.ROOT);
        if (host.isBlank()) {
            throw new BadRequestException("The " + label + " must contain a host.");
        }
        if (scheme.equals("http") && !LOCAL_HOSTS.contains(host)) {
            throw new BadRequestException("Plain HTTP is only allowed for localhost development URIs.");
        }
        if (backchannel && scheme.equals("http") && !LOCAL_HOSTS.contains(host)) {
            throw new BadRequestException("The back-channel logout URI must use HTTPS.");
        }
        if (trimmed.length() > 2048) {
            throw new BadRequestException("The " + label + " is too long.");
        }
        return trimmed;
    }
}
