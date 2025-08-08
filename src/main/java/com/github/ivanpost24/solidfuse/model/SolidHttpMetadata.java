package com.github.ivanpost24.solidfuse.model;

import com.github.ivanpost24.solidfuse.exceptions.ParseException;
import com.github.ivanpost24.solidfuse.exceptions.SolidFuseException;
import com.github.ivanpost24.solidfuse.web.HttpLink;
import com.github.ivanpost24.solidfuse.web.HttpLinks;
import org.eclipse.jetty.http.HttpFields;
import org.eclipse.jetty.http.HttpHeader;

import java.net.URI;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;

public class SolidHttpMetadata {

    private final String contentType;
    private final List<URI> rdfTypes;
    private final URI description;
    private final URI storageDescription;
    private final Long contentLength;

    private SolidHttpMetadata(String contentType, List<URI> rdfTypes, URI description, URI storageDescription, Long contentLength) {
        this.contentType = contentType;
        this.rdfTypes = rdfTypes;
        this.description = description;
        this.storageDescription = storageDescription;
        this.contentLength = contentLength;
    }

    public static SolidHttpMetadata parse(HttpFields headers) throws SolidFuseException {
        String contentType = headers.get(HttpHeader.CONTENT_TYPE);
        final HttpLinks links = HttpLinks.parse(headers.getValuesList(HttpHeader.LINK));
        List<URI> rdfTypes = links.get("type").stream()
                .map(HttpLink::getTargetUri)
                .toList();
        final List<HttpLink> describedby = links.get("describedby");
        final URI description;
        if (describedby.isEmpty()) {
            description = null;
        } else {
            description = describedby.getFirst().getTargetUri();
        }
        final List<HttpLink> storageDescription = links.get("storageDescription");
        final URI storageDescriptionUri;
        if (storageDescription.isEmpty()) {
            storageDescriptionUri = null;
        } else {
            storageDescriptionUri = storageDescription.getFirst().getTargetUri();
        }
        final String contentLengthString = headers.get(HttpHeader.CONTENT_LENGTH);
        final Long contentLength;
        if (contentLengthString == null) {
            contentLength = null;
        } else {
            try {
                contentLength = Long.parseUnsignedLong(contentLengthString);
            } catch (NumberFormatException e) {
                throw new ParseException("Content-Length header is invalid: " + contentLengthString);
            }
        }
        return new SolidHttpMetadata(contentType, rdfTypes, description, storageDescriptionUri, contentLength);
    }

    public Optional<String> getContentType() {
        return Optional.ofNullable(contentType);
    }

    public List<URI> getRdfTypes() {
        return rdfTypes;
    }

    public Optional<URI> getDescription() {
        return Optional.ofNullable(description);
    }

    public Optional<URI> getStorageDescription() {
        return Optional.ofNullable(storageDescription);
    }

    public OptionalLong getContentLength() {
        if (contentLength == null) {
            return OptionalLong.empty();
        }
        return OptionalLong.of(contentLength);
    }

    @Override
    public String toString() {
        return getClass().getTypeName() + "{" +
                "contentType='" + contentType + '\'' +
                ", rdfTypes=" + rdfTypes +
                ", description=" + description +
                ", storageDescription=" + storageDescription +
                '}';
    }
}
