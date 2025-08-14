package com.github.ivanpost24.solidfuse.web;

import com.github.ivanpost24.solidfuse.exceptions.WwwAuthenticateParseException;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

public final class WwwAuthenticateChallenges {

    private static final Pattern CHALLENGE_PATTERN = Pattern.compile(
            "([^,\\s]+)\\s+(?:((?:[^,=\\s]+\\s*=\\s*(?:[^,\"\\s]+|\"(?:[^\"\\\\]\\\\.)*[^\"\\\\]*\")\\s*,\\s*)*[^,=\\s]+\\s*=\\s*(?:[^,\"\\s]+|\"(?:[^\"\\\\]\\\\.)*[^\"\\\\]*\"))|([A-Za-z0-9\\-._~+/]+=*)(?!\"))");

    private CaseInsensitiveMultimap<WwwAuthenticateChallenge> challenges;

    private WwwAuthenticateChallenges(CaseInsensitiveMultimap<WwwAuthenticateChallenge> challenges) {
        this.challenges = challenges;
    }

    public static WwwAuthenticateChallenges parse(Collection<String> wwwAuthenticateHeaders) throws WwwAuthenticateParseException {
        CaseInsensitiveMultimap<WwwAuthenticateChallenge> challenges = new CaseInsensitiveMultimap<>();
        for (String wwwAuthenticateHeader : wwwAuthenticateHeaders) {
            final Matcher matcher = CHALLENGE_PATTERN.matcher(wwwAuthenticateHeader);
            String authScheme;
            String token;
            String authParams;
            while (matcher.find()) {
                authScheme = matcher.group(1);
                token = matcher.group(3);
                if (token == null) {
                    authParams = matcher.group(2);
                    challenges.put(authScheme, WwwAuthenticateChallenge.parseAuthParams(authScheme, authParams));
                } else {
                    challenges.put(authScheme, WwwAuthenticateChallenge.parseToken(authScheme, token));
                }
            }
        }
        return new WwwAuthenticateChallenges(challenges);
    }

    public static WwwAuthenticateChallenges parse(String... wwwAuthenticateHeaders) throws WwwAuthenticateParseException {
        return parse(Arrays.asList(wwwAuthenticateHeaders));
    }

    public List<WwwAuthenticateChallenge> getChallengesForScheme(String scheme) {
        return challenges.get(scheme);
    }

    @Override
    public String toString() {
        return challenges.values()
                .map(WwwAuthenticateChallenge::toString)
                .collect(Collectors.joining(", "));
    }
}
