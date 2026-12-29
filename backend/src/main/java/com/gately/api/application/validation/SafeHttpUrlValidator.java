package com.gately.api.application.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

import java.net.URI;
import java.util.Locale;
import java.util.regex.Pattern;

public class SafeHttpUrlValidator implements ConstraintValidator<SafeHttpUrl, String> {

    private static final Pattern CONTROL_OR_WHITESPACE = Pattern.compile("[\\s\\u0000-\\u001F]");
    private static final Pattern IPV4_LITERAL = Pattern.compile("^(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})$");

    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {
        if (value == null || value.isBlank()) {
            return true;
        }

        String trimmed = value.trim();
        if (CONTROL_OR_WHITESPACE.matcher(trimmed).find()) {
            return false;
        }

        URI uri;
        try {
            uri = URI.create(trimmed);
        } catch (IllegalArgumentException ex) {
            return false;
        }

        String scheme = uri.getScheme();
        if (scheme == null || (!scheme.equalsIgnoreCase("http") && !scheme.equalsIgnoreCase("https"))) {
            return false;
        }

        if (uri.getUserInfo() != null) {
            return false;
        }

        String host = uri.getHost();
        if (host == null || host.isBlank()) {
            return false;
        }

        String lowerHost = host.toLowerCase(Locale.ROOT);
        if (isBlockedHost(lowerHost)) {
            return false;
        }

        return !isPrivateOrLoopbackIpv4(lowerHost);
    }

    private boolean isBlockedHost(String lowerHost) {
        return lowerHost.equals("localhost")
                || lowerHost.endsWith(".localhost")
                || lowerHost.endsWith(".local")
                || lowerHost.endsWith(".internal")
                || lowerHost.equals("0.0.0.0")
                || lowerHost.equals("::1")
                || lowerHost.equals("[::1]");
    }

    private boolean isPrivateOrLoopbackIpv4(String host) {
        var matcher = IPV4_LITERAL.matcher(host);
        if (!matcher.matches()) {
            return false;
        }

        int a = Integer.parseInt(matcher.group(1));
        int b = Integer.parseInt(matcher.group(2));
        int c = Integer.parseInt(matcher.group(3));
        int d = Integer.parseInt(matcher.group(4));

        if (a > 255 || b > 255 || c > 255 || d > 255) {
            return true;
        }

        return a == 0
                || a == 10
                || a == 127
                || (a == 169 && b == 254)
                || (a == 172 && b >= 16 && b <= 31)
                || (a == 192 && b == 168);
    }
}
