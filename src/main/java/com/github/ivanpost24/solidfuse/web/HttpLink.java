package com.github.ivanpost24.solidfuse.web;

import com.github.ivanpost24.solidfuse.exceptions.HttpLinkParseException;
import com.github.ivanpost24.solidfuse.util.CaseInsensitiveString;

import java.net.URI;
import java.net.URISyntaxException;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Represents an item in an HTTP Link header.
 */
public class HttpLink {

    private static final Pattern BRACKETED_LINK_REGEX = Pattern.compile("<(.*?)>");
    private static final Pattern ATTRIBUTE_REGEX = Pattern.compile(
            "([^ \t=]+?)=(?:([^ \t\"]+)|\"((?:[^\"\\\\]*?\\\\.)*[^\"\\\\]*?)\")");

    private final URI targetUri;
    private final AttributeMap attributes;

    private HttpLink(URI targetUri, AttributeMap attributes) {
        this.targetUri = targetUri;
        this.attributes = attributes;
    }

    /**
     * Parses the provided Link header component into a new {@link HttpLink} instance.
     * @param link HTTP Link header component
     * @return new instance of {@link HttpLink} representing the provided Link header component
     * @throws HttpLinkParseException something went wrong while parsing the Link header component
     */
    public static HttpLink parse(String link) throws HttpLinkParseException {
        ListIterator<String> linkParts = List.of(link.split(";")).listIterator();
        Matcher uriMatcher = BRACKETED_LINK_REGEX.matcher(linkParts.next());
        if (!uriMatcher.find()) {
            throw new HttpLinkParseException("Could not find target link: " + link);
        }
        final URI targetUri;
        try {
            targetUri = new URI(uriMatcher.group(1));
        } catch (URISyntaxException e) {
            throw new HttpLinkParseException("Invalid URI in Link: " + link, e);
        }

        AttributeMap attributes = new AttributeMap();
        String part, attributeName;
        String attributeValueString;
        String[] attributeValues;
        while (linkParts.hasNext()) {
            part = linkParts.next();
            Matcher attributeMatcher = ATTRIBUTE_REGEX.matcher(part);
            if (!attributeMatcher.find()) {
                throw new HttpLinkParseException("Invalid attribute: " + part);
            }
            attributeName = attributeMatcher.group(1);
            attributeValueString = attributeMatcher.group(2);
            if (attributeValueString == null) {
                attributeValues = attributeMatcher.group(3)
                        .replaceAll("\\\\(.)", "$1")  // Removing escape slash from escaped characters
                        .split("[ \t]+");
            } else {
                attributeValues = new String[]{URLDecoder.decode(attributeValueString, StandardCharsets.UTF_8)};
            }
            if ("rel".equals(attributeName)) {
                if (!attributes.containsKey(attributeName)) {
                    attributes.put(attributeName, attributeValues[0]);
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
                + attributes.entries().map(entry ->
                entry.getKey() + "=\""
                        + entry.getValue().stream().map(val ->
                        val.replaceAll("([ \"\\\\])", "\\\\$1"))
                        .collect(Collectors.joining(" ")) + "\"")
                .collect(Collectors.joining("; "));
    }

    private static final class AttributeMap {

        private final Map<CaseInsensitiveString, List<String>> attributes = new HashMap<>();

        public List<String> get(String attributeName) {
            return attributes.get(new CaseInsensitiveString(attributeName));
        }

        public void put(String name, String value) {
            CaseInsensitiveString key = new CaseInsensitiveString(name);
            if (attributes.containsKey(key)) {
                attributes.get(key).add(value);
            } else {
                attributes.put(key, new ArrayList<>(List.of(value)));
            }
        }

        public void putAll(String name, String[] value) {
            CaseInsensitiveString key = new CaseInsensitiveString(name);
            if (attributes.containsKey(key)) {
                attributes.get(key).addAll(Arrays.asList(value));
            } else {
                attributes.put(key, new ArrayList<>(Arrays.asList(value)));
            }
        }

        public boolean containsKey(String name) {
            return attributes.containsKey(new CaseInsensitiveString(name));
        }

        public Stream<Map.Entry<String, List<String>>> entries() {
            return attributes.entrySet().stream().map(
                    entry -> Map.entry(entry.getKey().toString(), entry.getValue()));
        }

        public Set<Map.Entry<String, List<String>>> entrySet() {
            return entries().collect(Collectors.toUnmodifiableSet());
        }

    }

}
