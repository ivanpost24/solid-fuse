package com.github.ivanpost24.solidfuse.model.storage;

import com.github.ivanpost24.solidfuse.exceptions.SolidFuseException;
import com.github.ivanpost24.solidfuse.model.SolidHttpMetadata;
import com.github.ivanpost24.solidfuse.model.resource.SolidNonRDFSource;

import java.io.InputStream;
import java.time.Instant;
import java.util.Optional;

/**
 * <p>An interface for stores which contain non-RDF information sources.</p>
 *
 * <p>Because Solid resources are generally stored on the Internet, all stores have an expiration system which
 * indicates when the resource needs to be fetched from the server again. All stores should automatically refresh
 * expired sources when performing operations.</p>
 */
public interface NonRDFStore {

    sealed interface FetchResponse permits FullFetchResponse, PartialFetchResponse {

        InputStream data();
        SolidHttpMetadata metadata();

    }

    /**
     * Record for results of {@link #fetch(SolidNonRDFSource)}.
     * @param data an {@link InputStream} from which data on this resource can be read
     * @param metadata metadata extracted from HTTP response headers
     */
    record FullFetchResponse(InputStream data, SolidHttpMetadata metadata) implements FetchResponse {}

    record PartialFetchResponse(InputStream data, SolidHttpMetadata metadata, long offset, long length) implements FetchResponse {}

    /**
     * Returns {@code true} if this store contains the given non-RDF source.
     * @param resource non-RDF source to test for containment
     * @return {@code true} if this store contains the given non-RDF source, {@code false} otherwise
     */
    boolean contains(SolidNonRDFSource resource);

    /**
     * Registers the given non-RDF source to this store.
     * @param resource non-RDF source to register
     */
    void register(SolidNonRDFSource resource);

    /**
     * Fetches HTTP header metadata for the given non-RDF source if it is in this store.
     * @param resource non-RDF source for which to retrieve metadata
     * @return {@link SolidHttpMetadata} for this resource wrapped in an optional, or empty if this store does not
     *         contain the given resource
     * @throws SolidFuseException something bad happened when retrieving the metadata
     */
    Optional<SolidHttpMetadata> fetchHttpMetadata(SolidNonRDFSource resource) throws SolidFuseException;

    /**
     * Fetches the given non-RDF source from this store.
     * @param resource non-RDF source to retrieve
     * @return a {@link RDFStore.FetchResponse} containing the resource's data
     * @throws SolidFuseException something bad happened when retrieving the resource
     */
    Optional<FullFetchResponse> fetch(SolidNonRDFSource resource) throws SolidFuseException;

    Optional<FetchResponse> fetch(SolidNonRDFSource resource, long offset, long length) throws SolidFuseException;

    void remove(SolidNonRDFSource resource);

    /**
     * Gets the time at which this store's copy of the given non-RDF source was last updated.
     * @param resource non-RDF source for which to retrieve the last updated time
     * @return an {@link Instant} representing the time the resource was last updated in this store wrapped in an
     *         optional, or empty if this store does not contain the given resource
     * @throws SolidFuseException something bad happened when retrieving the last-updated time
     */
    Optional<Instant> getLastUpdated(SolidNonRDFSource resource) throws SolidFuseException;

    /**
     * <p>Checks whether the given non-RDF source has been marked as expired.</p>
     *
     * <p>Resources marked as expired will be updated the next time they are fetched.</p>
     *
     * <p>If the resource is not in the store, then {@code false} is returned.</p>
     * @param resource non-RDF source to check for expiration
     * @return {@code true} if the resource has expired, {@code false} otherwise
     */
    boolean hasExpired(SolidNonRDFSource resource);

    /**
     * <p>Marks the given non-RDF source as expired.</p>
     *
     * <p>Resources marked as expired will be updated the next time they are fetched.</p>
     *
     * <p>If the resource is not in the store, then nothing happens.</p>
     * @param resource non-RDF source to mark as expired
     */
    void markAsExpired(SolidNonRDFSource resource);

}
