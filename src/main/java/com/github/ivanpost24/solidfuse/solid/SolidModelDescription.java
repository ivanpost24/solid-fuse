package com.github.ivanpost24.solidfuse.solid;

import java.net.URI;
import java.time.Instant;
import java.util.Optional;

/**
 * A {@code SolidModelDescription} stores a description of a Solid resource.
 */
public class SolidModelDescription {

    private final SolidModelResource describedResource;
    private final SolidModelDescriptionResource.Node subject;

    SolidModelDescription(SolidModelResource describedResource, SolidModelDescriptionResource.Node subject) {
        this.describedResource = describedResource;
        this.subject = subject;
    }

    /**
     * Gets the resource described by this description.
     * @return this {@link SolidModelResource} object which this description describes
     */
    public SolidModelResource getDescribedResource() {
        return describedResource;
    }

    /**
     * Gets the type of the described resource, if present in the description, as a URI.
     * @return a URI for the type of the described resource wrapped in an {@link Optional}, or {@link Optional#empty()}
     *         if not found
     */
    public Optional<URI> getRdfType() {
        return subject.getRdfType();
    }

    /**
     * Gets the size of the described resource, if present in the description, in bytes.
     * @return size of the described resource in bytes wrapped in an {@link Optional}, or {@link Optional#empty()} if
     *         not found
     */
    public Optional<Integer> getSize() {
        return subject.getSize();
    }

    /**
     * Gets the time the described resource was last accessed, if present in the description.
     * @return an {@link Instant} representing the time the described resource was last accessed wrapped in an
     *         {@link Optional}, or {@link Optional#empty()} if not found
     */
    public Optional<Instant> getLastAccessTime() {
        return subject.getLastAccessTime();
    }

    /**
     * Gets the time the described resource was created, if present in the description.
     * @return an {@link Instant} representing the time the described resource was created wrapped in an
     *         {@link Optional}, or {@link Optional#empty()} if not found
     */
    public Optional<Instant> getCreationTime() {
        return subject.getCreationTime();
    }

    /**
     * Gets the time the described resource was last modified, if present in the description.
     * @return an {@link Instant} representing the time the described resource was last modified wrapped in an
     *         {@link Optional}, or {@link Optional#empty()} if not found
     */
    public Optional<Instant> getLastModifiedTime() {
        return subject.getLastModifiedTime();
    }

}
