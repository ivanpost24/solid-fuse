package com.github.ivanpost24.solidfuse.solid;

import com.inrupt.client.Headers;
import com.inrupt.client.solid.SolidNonRDFSource;

import java.io.InputStream;
import java.net.URI;
import java.util.Optional;

/**
 * A {@code SolidModelNonRDFSource} represents a non-RDF Solid resource.
 */
public final class SolidModelNonRDFSource extends SolidNonRDFSource implements SolidModelResource {

    private URI descriptionUri;
    private SolidModelDescription description;

    /**
     * Creates a new {@code SolidModelNonRDFSource} from the provided URI, content type, and data.
     * @param identifier URI of the referenced resource
     * @param contentType a string containing the content type of the resource
     * @param entity an {@link InputStream} containing data about the resource
     */
    public SolidModelNonRDFSource(URI identifier, String contentType, InputStream entity) {
        this(identifier, contentType, entity, null);
    }

    /**
     * Creates a new {@code SolidModelNonRDFSource} from the provided URI, content type, data, and headers.
     * @param identifier URI of the referenced resource
     * @param contentType a string containing the content type of the resource
     * @param entity an {@link InputStream} containing data about the RDF source
     * @param headers HTTP headers returned from a HEAD or GET request on the URI
     */
    public SolidModelNonRDFSource(URI identifier, String contentType, InputStream entity, Headers headers) {
        super(identifier, contentType, entity, headers);
        if (headers != null) {
            this.descriptionUri = headers.allValues("Link").stream()
                    .flatMap(link -> Headers.Link.parse(link).stream())
                    .filter(link -> link.getParameter("rel").contains("describedby"))
                    .map(Headers.Link::getUri)
                    .findAny()
                    .orElse(identifier);
        } else {
            this.descriptionUri = null;
        }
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

}
