package com.github.ivanpost24.solidfuse.web;

import com.github.ivanpost24.solidfuse.exceptions.HttpLinkParseException;

import java.net.URI;
import java.net.URISyntaxException;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Represents an item in an HTTP Link header.
 */
public class HttpLink {

    private static final Pattern ATTRIBUTE_REGEX = Pattern.compile(
            "([^;=\\s]+)=(?:([^,;\\s\"]+)|\"((?:[^\"\\\\]*\\\\.)*[^\"\\\\]*)\")");

    private final URI targetUri;
    private final CaseInsensitiveMultimap<String> attributes;

    private HttpLink(URI targetUri, CaseInsensitiveMultimap<String> attributes) {
        this.targetUri = targetUri;
        this.attributes = attributes;
    }

    static HttpLink parse(String link, String attributesString) throws HttpLinkParseException {
        final URI targetUri;
        try {
            targetUri = new URI(link);
        } catch (URISyntaxException e) {
            throw new HttpLinkParseException("Invalid URI in Link: " + link, e);
        }

        CaseInsensitiveMultimap<String> attributes = new CaseInsensitiveMultimap<>();
        String attributeName;
        String attributeValueString;
        List<String> attributeValues;

        final Matcher attributeMatcher = ATTRIBUTE_REGEX.matcher(attributesString);
        while (attributeMatcher.find()) {
            attributeName = attributeMatcher.group(1);
            attributeValueString = attributeMatcher.group(2);
            if (attributeValueString == null) {
                attributeValues = Arrays.stream(attributeMatcher.group(3)
                        .split("(?<!\\\\)\\s+"))
                        .map(attr -> attr.replaceAll("\\\\(.)", "$1"))
                        .toList();
            } else {
                attributeValues = List.of(URLDecoder.decode(attributeValueString, StandardCharsets.UTF_8));
            }
            if ("rel".equals(attributeName)) {
                if (!attributes.containsKey(attributeName)) {
                    attributes.put(attributeName, attributeValues.getFirst());
                }
            } else {
                attributes.putAll(attributeName, attributeValues);
            }
        }
        if (!attributes.containsKey("rel")) {
            throw new HttpLinkParseException("Missing 'rel' attribute in Link: " + link);
        }
        return new HttpLink(targetUri, attributes);
    }

    /**
     * Gets the target URI of the Link header component.
     * @return target URI of the link
     */
    public URI getTargetUri() {
        return targetUri;
    }

    /**
     * Gets the relation type of the link.
     * @return relation type of the link
     */
    public String getRelationType() {
        return attributes.get("rel").getFirst();
    }

    /**
     * Gets the values for the provided attribute of this link.
     * @param name name of the attribute
     * @return a {@link List} of values for this attribute
     */
    public List<String> getAttribute(String name) {
        return attributes.get(name);
    }

    @Override
    public String toString() {
        return "<" + targetUri + ">; "
                + attributes.groupedEntries().map(entry ->
                entry.getKey() + "=\""
                        + entry.getValue().stream().map(val ->
                        val.replaceAll("([ \"\\\\])", "\\\\$1"))
                        .collect(Collectors.joining(" ")) + "\"")
                .collect(Collectors.joining("; "));
    }

}
