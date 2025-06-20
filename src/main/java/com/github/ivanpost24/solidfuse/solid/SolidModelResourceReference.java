package com.github.ivanpost24.solidfuse.solid;

import com.inrupt.client.Headers;
import com.inrupt.client.solid.Metadata;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.URI;
import java.util.Optional;

/**
 * A {@code SolidModelResourceReference} stores a reference to a Solid resource without storing its data.
 */
public class SolidModelResourceReference implements SolidModelResource {

    private final InputStream entity = new ByteArrayInputStream(new byte[0]);
    private final Metadata metadata;
    private final URI identifier;
    private final Headers headers;

    private URI descriptionUri;
    private SolidModelDescription description;

    /**
     * Creates a new {@code SolidModelResourceReference} from the provided URI.
     * @param identifier URI of the referenced resource
     */
    public SolidModelResourceReference(URI identifier) {
        this.identifier = identifier;
        this.headers = Headers.empty();
        this.metadata = Metadata.newBuilder().build();
    }

    /**
     * Creates a new {@code SolidModelResourceReference} from the provided URI and headers.
     * @param identifier URI of the referenced resource
     * @param headers HTTP headers returned from a HEAD or GET request on the URI
     */
    public SolidModelResourceReference(URI identifier, Headers headers) {
        this.identifier = identifier;
        if (headers == null) {
            this.headers = Headers.empty();
            this.metadata = Metadata.newBuilder().build();
            this.descriptionUri = null;
        } else {
            this.headers = headers;
            this.metadata = Metadata.of(identifier, headers);
            this.descriptionUri = headers.allValues("Link").stream()
                    .flatMap(link -> Headers.Link.parse(link).stream())
                    .filter(link -> link.getParameter("rel").contains("describedby"))
                    .map(Headers.Link::getUri)
                    .findAny()
                    .orElse(identifier);
        }
    }

    /**
     * Creates a new {@code SolidModelResourceReference} from the provided URI and headers
     * @param identifier URI of the referenced resource
     * @param metadata metadata about the referenced resource
     */
    public SolidModelResourceReference(URI identifier, Metadata metadata) {
        this.identifier = identifier;
        if (metadata == null) {
            this.headers = Headers.empty();
            this.metadata = Metadata.newBuilder().build();
            this.descriptionUri = null;
        } else {
            this.headers = Headers.empty();
            this.metadata = metadata;
            this.descriptionUri = headers.allValues("Link").stream()
                    .flatMap(link -> Headers.Link.parse(link).stream())
                    .filter(link -> link.getParameter("rel").contains("describedby"))
                    .map(Headers.Link::getUri)
                    .findAny()
                    .orElse(identifier);
        }
    }

    @Override
    public URI getIdentifier() {
        return this.identifier;
    }

    @Override
    public Headers getHeaders() {
        return this.headers;
    }

    @Override
    public Metadata getMetadata() {
        return this.metadata;
    }

    @Override
    public InputStream getEntity() {
        return this.entity;
    }

    @Override
    public String getContentType() {
        return this.metadata.getContentType();
    }

    @Override
    public Optional<URI> getDescriptionUri() {
        return Optional.ofNullable(descriptionUri);
    }

    @Override
    public Optional<SolidModelDescription> getDescription() {
        return Optional.ofNullable(description);
    }

    @Override
    public void assignDescription(SolidModelDescriptionResource descriptionResource) {
        if (descriptionResource == null) {
            this.description = null;
        } else {
            this.description = descriptionResource.getDescriptionForResource(this);
            if (this.descriptionUri == null) {
                this.descriptionUri = descriptionResource.getIdentifier();
            }
        }
    }

    @Override
    public void close() {
        try {
            this.entity.close();
        } catch (IOException e) {
            throw new UncheckedIOException("Unable to close empty entity", e);
        }
    }

}
