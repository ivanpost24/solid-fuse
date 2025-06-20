package com.github.ivanpost24.solidfuse.solid;

import com.github.ivanpost24.solidfuse.web.Namespace;
import com.inrupt.client.solid.SolidResource;

import java.net.URI;
import java.util.Optional;
import java.util.Set;

/**
 * Interface for all Solid resource representations.
 */
public interface SolidModelResource extends SolidResource {

    /**
     * Gets the URI for this resource's description if it has one.
     * @return URI wrapped in an {@link Optional} if the resource has a description, otherwise {@link Optional#empty()}
     */
    Optional<URI> getDescriptionUri();

    /**
     * Gets a description of this resource if it has one.
     * @return description for the resource wrapped in an {@link Optional} if the resource has a description, otherwise
     *         {@link Optional#empty()}
     */
    Optional<SolidModelDescription> getDescription();

    /**
     * Assigns a description to this resource from metadata about this resource in the provided description resource.
     * @param descriptionResource a {@link SolidModelDescriptionResource} containing metadata about this file
     */
    void assignDescription(SolidModelDescriptionResource descriptionResource);

    /**
     * Returns {@code true} if and only if the resource is a container resource, using metadata about the resource.
     * @return {@code true} if and only if the resource is a container resource, {@code false} otherwise
     */
    default boolean isContainer() {
        Set<URI> types = getMetadata().getTypes();
        return types.contains(Namespace.ldp.getUri("Container"))
                || types.contains(Namespace.ldp.getUri("BasicContainer"))
                || types.contains(Namespace.pim.getUri("Storage"));
    }

}
