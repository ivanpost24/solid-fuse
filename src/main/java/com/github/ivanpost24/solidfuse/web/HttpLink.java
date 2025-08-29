package com.github.ivanpost24.solidfuse.web;

import com.github.ivanpost24.solidfuse.exceptions.HttpLinkParseException;
import com.github.ivanpost24.solidfuse.exceptions.LocalizedStringParseException;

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
            """
            (?x)
            ([^;=\\s]+)  # Attribute name
            (?:
                \\s*=\\s*
                (?:
                    ([^,;\\s"]+)  # Token value string (URL encoded)
                    |
                    "((?:[^"\\\\]*\\\\.)*[^"\\\\]*)"  # Quoted string
                )
            )?
            """, Pattern.CASE_INSENSITIVE | Pattern.COMMENTS);
    private static final Pattern RELATION_TYPE_PATTERN = Pattern.compile("(?:[^\\\\\\s]*\\\\.)*(?:[^\\\\\\s]+|\\\\.)");

    private final URI sourceUri;
    private final URI targetUri;
    private final List<String> relationTypes;
    private final URI context;
    private final CaseInsensitiveMultimap<LocalizedString> attributes;

    public HttpLink(URI sourceUri, URI targetUri, List<String> relationTypes, URI context, CaseInsensitiveMultimap<LocalizedString> attributes) {
        this.sourceUri = sourceUri;
        this.targetUri = targetUri;
        this.relationTypes = Collections.unmodifiableList(relationTypes);
        this.context = context;
        this.attributes = attributes;
    }

    static HttpLink parse(String link, String attributesString, URI sourceUri) throws HttpLinkParseException {
        final URI targetUri;
        try {
            targetUri = new URI(link);
        } catch (URISyntaxException e) {
            throw new HttpLinkParseException("Invalid URI in Link: " + link, e);
        }

        final CaseInsensitiveMultimap<LocalizedString> attributes = new CaseInsensitiveMultimap<>();
        String attributeName;
        String attributeValue;
        
        final List<String> relationTypes = new ArrayList<>();

        final Matcher attributeMatcher = ATTRIBUTE_REGEX.matcher(attributesString);
        URI context = sourceUri;
        while (attributeMatcher.find()) {
            attributeName = attributeMatcher.group(1);
            attributeValue = attributeMatcher.group(2);
            if (attributeValue == null) {
                attributeValue = attributeMatcher.group(3);
                if (attributeValue == null) {
                    attributeValue = "";
                } else {
                    attributeValue = attributeValue.replaceAll("\\\\(.)", "$1");
                }
            }
            if ("rel".equalsIgnoreCase(attributeName)) {
                if (!attributes.containsKey(attributeName)) {
                    final Matcher relationTypeMatcher = RELATION_TYPE_PATTERN.matcher(attributeValue);
                    while (relationTypeMatcher.find()) {
                        relationTypes.add(URLDecoder.decode(relationTypeMatcher.group(), StandardCharsets.UTF_8));
                    }
                }
            } else if ("anchor".equalsIgnoreCase(attributeName)) {
                if (!attributes.containsKey(attributeName) && sourceUri != null) {
                    try {
                        context = sourceUri.resolve(URLDecoder.decode(attributeValue, StandardCharsets.UTF_8));
                    } catch (IllegalArgumentException e) {
                        throw new HttpLinkParseException();
                    }
                }
            } else if ("media".equalsIgnoreCase(attributeName)
                    || "title".equalsIgnoreCase(attributeName)
                    || "title*".equalsIgnoreCase(attributeName)
                    || "type".equalsIgnoreCase(attributeName)) {
                if (!attributes.containsKey(attributeName)) {
                    if (attributeName.endsWith("*")) {
                        attributes.put(attributeName.substring(0, attributeName.length() - 1),
                                attemptToParseAsLocalizedString(attributeValue));
                    } else {
                        attributes.put(attributeName, LocalizedString.withDefault(attributeValue));
                    }
                }
            } else {
                if (attributeName.endsWith("*")) {
                    attributes.put(attributeName.substring(0, attributeName.length() - 1),
                            attemptToParseAsLocalizedString(attributeValue));
                } else {
                    attributes.put(attributeName, LocalizedString.withDefault(attributeValue));
                }
            }
        }
        return new HttpLink(sourceUri, targetUri, relationTypes, context, attributes);
    }

    public Optional<URI> getSourceUri() {
        return Optional.ofNullable(sourceUri);
    }

    /**
     * Gets the target URI of the Link header component.
     * @return target URI of the link
     */
    public URI getTargetUri() {
        return targetUri;
    }

    /**
     * Gets the relation types of the link.
     * @return relation type of the link
     */
    public List<String> getRelationTypes() {
        return relationTypes;
    }

    public Optional<URI> getContext() {
        return Optional.ofNullable(context);
    }

    public boolean hasAttribute(String name) {
        return attributes.containsKey(name);
    }

    /**
     * Gets the values for the provided attribute of this link.
     * @param name name of the attribute
     * @return a {@link List} of values for this attribute
     */
    public List<String> getAttribute(String name) {
        return attributes.get(name).stream().map(LocalizedString::getValue).collect(Collectors.toList());
    }

    public List<LocalizedString> getLocalizedAttribute(String name) {
        return attributes.get(name);
    }

    @Override
    public String toString() {
        final StringBuilder builder = new StringBuilder(
                String.format("<%s>; rel=\"%s\"", targetUri, String.join(" ", relationTypes)));
        if (sourceUri != null && context != null) {
            builder.append("; anchor=\"")
                    .append(sourceUri.relativize(context))
                    .append("\"");
        }
        attributes.groupedEntries().forEach(entry -> entry.getValue().forEach(value -> {
            builder.append("; ");
            if (value.hasDefaultLocalization()) {
                builder.append(entry.getKey())
                        .append("=\"")
                        .append(value.getValue().replaceAll("([\"\\\\])", "\\\\$1"))
                        .append("\"");
            } else {
                builder.append(entry.getKey())
                        .append("*=\"")
                        .append(value.toExtensionString().replaceAll("([\"\\\\])", "\\\\$1"))
                        .append("\"");
            }
        }));
        return builder.toString();
    }

    private static LocalizedString attemptToParseAsLocalizedString(String value) {
        try {
            return LocalizedString.parse(value);
        } catch (LocalizedStringParseException _) {}
        return LocalizedString.withDefault(value);
    }

}
