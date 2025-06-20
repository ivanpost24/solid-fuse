package com.github.ivanpost24.solidfuse.solid;

import com.inrupt.client.Headers;
import com.inrupt.client.solid.SolidContainer;
import org.apache.commons.rdf.api.Dataset;

import java.net.URI;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * A {@code SolidModelContainer} represents a Solid container.
 */
public final class SolidModelContainer extends SolidContainer implements SolidModelResource {

    private URI descriptionUri;
    private SolidModelDescription description;

    /**
     * Creates a new {@code SolidModelContainer} from the provided URI.
     * @param identifier URI of the referenced resource
     */
    public SolidModelContainer(URI identifier) {
        this(identifier, null, null);
    }

    /**
     * Creates a new {@code SolidModelResourceReference} from the provided URI, dataset, and headers.
     * @param identifier URI of the referenced resource
     * @param dataset dataset containing corresponding container resource data
     * @param headers HTTP headers returned from a HEAD or GET request on the URI
     */
    public SolidModelContainer(URI identifier, Dataset dataset, Headers headers) {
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

    /**
     * Gets the set of contents of this container as {@link SolidModelResourceReference} objects.
     * @return a {@link Set} of {@link SolidModelResourceReference} objects
     */
    public Set<SolidModelResourceReference> getContentReferences() {
        return getResources().stream()
                .map(resource ->
                        // FIXME: Consider including contained resource metadata, if available. Will require some modifications to SolidModelResourceReference.
                        new SolidModelResourceReference(resource.getIdentifier(), resource.getMetadata()))
                .collect(Collectors.toUnmodifiableSet());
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
