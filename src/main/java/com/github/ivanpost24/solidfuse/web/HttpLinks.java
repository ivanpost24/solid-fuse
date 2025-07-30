package com.github.ivanpost24.solidfuse.web;

import com.github.ivanpost24.solidfuse.exceptions.HttpLinkParseException;
import com.github.ivanpost24.solidfuse.exceptions.WrapperRuntimeException;
import com.github.ivanpost24.solidfuse.util.CaseInsensitiveString;

import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Represents an HTTP Link header or a collection of HTTP Link headers.
 */
public final class HttpLinks {

    private final Map<CaseInsensitiveString, List<HttpLink>> links;

    private HttpLinks(Map<CaseInsensitiveString, List<HttpLink>> links) {
        this.links = links;
    }

    /**
     * Parses the provided HTTP Link headers into a new {@link HttpLinks} object.
     * @param linkHeaders HTTP Link headers
     * @return a new {@link HttpLinks} object
     * @throws HttpLinkParseException an error occurred while parsing the given link headers
     */
    public static HttpLinks parse(String... linkHeaders) throws HttpLinkParseException {
        return parse(Arrays.asList(linkHeaders));
    }

    /**
     * Parses the provided collection of HTTP Link headers into a new {@link HttpLinks} object.
     * @param linkHeaders collection of HTTP Link headers
     * @return a new {@link HttpLinks} object
     * @throws HttpLinkParseException an error occurred while parsing the given link headers
     */
    public static HttpLinks parse(Collection<String> linkHeaders) throws HttpLinkParseException {
        try {
            return new HttpLinks(linkHeaders.stream()
                    .flatMap(link -> Arrays.stream(link.split(",")))
                    .map(link -> {
                        try {
                            return HttpLink.parse(link);
                        } catch (HttpLinkParseException e) {
                            throw new WrapperRuntimeException(e);
                        }
                    })
                    .collect(Collectors.<HttpLink, CaseInsensitiveString>groupingBy(
                            link -> new CaseInsensitiveString(link.getRelationType()))));
        } catch (WrapperRuntimeException e) {
            throw (HttpLinkParseException) e.unwrap();
        }

    }

    /**
     * Gets the links which have the provided relationship with the subject.
     * @param rel relationship with the subject
     * @return {@link List} of {@link HttpLink}s with the given relationship
     */
    public List<HttpLink> get(String rel) {
        List<HttpLink> result = links.get(new CaseInsensitiveString(rel));
        if (result == null) {
            return List.of();
        }
        return Collections.unmodifiableList(result);
    }

    /**
     * Returns a {@link Stream} of all the {@link HttpLink} objects in this instance.
     * @return {@link Stream} of {@link HttpLink}s
     */
    public Stream<HttpLink> stream() {
        return links.values().stream().flatMap(Collection::stream);
    }

    /**
     * Returns a {@link List} of all the {@link HttpLink} objects in this instance.
     * @return {@link List} of {@link HttpLink}s
     */
    public List<HttpLink> toList() {
        return stream().toList();
    }

    @Override
    public String toString() {
        return stream().map(HttpLink::toString).collect(Collectors.joining(", "));
    }
}
