package com.github.ivanpost24.solidfuse.solid;

import com.inrupt.client.Headers;
import com.inrupt.client.solid.SolidRDFSource;
import org.apache.commons.rdf.api.Dataset;

import java.net.URI;
import java.util.Optional;

/**
 * A {@code SolidModelRDFSource} represents a Solid RDF source.
 */
public class SolidModelRDFSource extends SolidRDFSource implements SolidModelResource {

    private URI descriptionUri;
    private SolidModelDescription description;

    /**
     * Creates a new {@code SolidModelRDFSource} from the provided URI.
     * @param identifier URI of the referenced resource
     */
    public SolidModelRDFSource(URI identifier) {
        this(identifier, null, null);
    }

    /**
     * Creates a new {@code SolidModelRDFSource} from the provided URI, dataset, and headers.
     * @param identifier URI of the referenced resource
     * @param dataset dataset containing corresponding container resource data
     * @param headers HTTP headers returned from a HEAD or GET request on the URI
     */
    public SolidModelRDFSource(URI identifier, Dataset dataset, Headers headers) {
        super(identifier, dataset, headers);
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
