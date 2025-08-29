package com.github.ivanpost24.solidfuse.web;

import com.github.ivanpost24.solidfuse.exceptions.HttpLinkParseException;

import java.net.URI;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Represents an HTTP Link header or a collection of HTTP Link headers.
 */
public final class HttpLinks {

    private static final Pattern LINK_PATTERN = Pattern.compile(
            """
            (?x)
            <([^>\\s]*)>  # Target URI
            \\s*;\\s*
            (  # Attributes
                (?:  # First attributes
                    [^,;=\\s]+  # Attribute name
                    (?:  # Attribute value(s) (optional)
                        \\s*=\\s*
                        (?:
                            [^,;"\\s]+  # Token value string (URL encoded)
                            |
                            "(?:[^"\\\\]\\\\.)*[^"\\\\]*"  # Quoted string
                        )
                    )?
                    \\s*;\\s*  # Item delimiter
                )*
                [^,;=\\s]+
                (?:  # Last attribute
                    \\s*=\\s*
                    (?:  # Attribute value(s) (optional)
                        [^,;"\\s]+  # Token value string (URL encoded)
                        |
                        "(?:[^"\\\\]\\\\.)*[^"\\\\]*"  # Quoted string
                    )
                )?
            )
            """, Pattern.CASE_INSENSITIVE | Pattern.COMMENTS);

    private final CaseInsensitiveMultimap<HttpLink> links;

    private HttpLinks(CaseInsensitiveMultimap<HttpLink> links) {
        this.links = links;
    }

    /**
     * Parses the provided HTTP Link headers into a new {@link HttpLinks} object.
     * @param linkHeaders HTTP Link headers
     * @return a new {@link HttpLinks} object
     * @throws HttpLinkParseException an error occurred while parsing the given link headers
     */
    public static HttpLinks parse(URI anchor, String... linkHeaders) throws HttpLinkParseException {
        return parse(anchor, Arrays.asList(linkHeaders));
    }

    /**
     * Parses the provided collection of HTTP Link headers into a new {@link HttpLinks} object.
     * @param linkHeaders collection of HTTP Link headers
     * @return a new {@link HttpLinks} object
     * @throws HttpLinkParseException an error occurred while parsing the given link headers
     */
    public static HttpLinks parse(URI anchor, Collection<String> linkHeaders) throws HttpLinkParseException {
        List<HttpLink> links = new ArrayList<>();
        for (String linkHeader : linkHeaders) {
            final Matcher linkMatcher = LINK_PATTERN.matcher(linkHeader);
            while (linkMatcher.find()) {
                links.add(HttpLink.parse(linkMatcher.group(1), linkMatcher.group(2), anchor));
            }
        }
        return new HttpLinks(CaseInsensitiveMultimap.multiGrouping(links, HttpLink::getRelationTypes));
    }

    public boolean has(String rel) {
        return links.containsKey(rel);
    }

    /**
     * Gets the links which have the provided relationship with the subject.
     * @param rel relationship with the subject
     * @return {@link List} of {@link HttpLink}s with the given relationship
     */
    public List<HttpLink> get(String rel) {
        return links.get(rel);
    }

    /**
     * Returns a {@link Stream} of all the {@link HttpLink} objects in this instance.
     * @return {@link Stream} of {@link HttpLink}s
     */
    public Stream<HttpLink> stream() {
        return links.groupedEntries()
                .map(Map.Entry::getValue)
                .flatMap(Collection::stream);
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
