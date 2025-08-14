package com.github.ivanpost24.solidfuse.web;

import com.github.ivanpost24.solidfuse.exceptions.WwwAuthenticateParseException;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

public class WwwAuthenticateChallenge {

    private static final Pattern CHALLENGE_PATTERN = Pattern.compile("(\\S+)\\s+(\\S.*)");
    private static final Pattern TOKEN68_PATTERN = Pattern.compile("^\\s*([-._~+/A-Za-z0-9]+=*)\\s*$");
    private static final Pattern PARAMETER_PATTERN = Pattern.compile(
            "([^,=\\s]+)\\s*=\\s*(?:([^,\"\\s]+)|\"((?:[^\"\\\\]\\\\.)*[^\"\\\\]*)\")");

    private final String scheme;
    private final String token;
    private final CaseInsensitiveMultimap<String> parameters;

    private WwwAuthenticateChallenge(String scheme, String token, CaseInsensitiveMultimap<String> parameters) {
        this.scheme = scheme;
        this.token = token;
        this.parameters = parameters;
    }

    static WwwAuthenticateChallenge parseToken(String scheme, String token) throws WwwAuthenticateParseException {
        final Matcher token68Matcher = TOKEN68_PATTERN.matcher(token);
        if (token68Matcher.find()) {
            return new WwwAuthenticateChallenge(scheme, token68Matcher.group(1), null);
        } else {
            throw new WwwAuthenticateParseException("Invalid challenge token: " + token);
        }
    }

    static WwwAuthenticateChallenge parseAuthParams(String scheme, String authParams) throws WwwAuthenticateParseException {
        final Matcher parameterMatcher = PARAMETER_PATTERN.matcher(authParams.trim());
        CaseInsensitiveMultimap<String> attributes = new CaseInsensitiveMultimap<>();
        String parameterName;
        String parameterValueString;
        String parameterValue;
        while (parameterMatcher.find()) {
            parameterName = parameterMatcher.group(1);
            parameterValueString = parameterMatcher.group(2);
            if (parameterValueString == null) {
                parameterValue = parameterMatcher.group(3)
                        .replaceAll("\\\\(.)", "$1");  // Removing escape slash from escaped characters
            } else {
                parameterValue = URLDecoder.decode(parameterValueString, StandardCharsets.UTF_8);
            }
            attributes.put(parameterName, parameterValue);
        }

        if (attributes.isEmpty()) {
            throw new WwwAuthenticateParseException("No parameters found: " + authParams);
        }
        return new WwwAuthenticateChallenge(scheme, null, attributes);
    }

    public String getScheme() {
        return scheme;
    }

    public Optional<String> getToken() {
        return Optional.ofNullable(token);
    }

    public Optional<List<String>> getParameter(String name) {
        return Optional.ofNullable(parameters)
                .map(paramMap -> paramMap.get(name));
    }

    @Override
    public String toString() {
        final String info;
        //noinspection ReplaceNullCheck
        if (token != null) {
            info = token;
        } else {
            info = parameters.entries()
                    .map(entry ->
                            entry.getKey() + "=\"" +
                                    entry.getValue().replaceAll("([\"\\\\])", "\\\\$1") + "\"")
                    .collect(Collectors.joining(", "));
        }
        return scheme + " " + info;
    }

}
