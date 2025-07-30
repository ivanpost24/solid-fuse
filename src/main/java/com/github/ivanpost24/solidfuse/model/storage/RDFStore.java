package com.github.ivanpost24.solidfuse.model.storage;

import com.github.ivanpost24.solidfuse.exceptions.SerializationException;
import com.github.ivanpost24.solidfuse.exceptions.SolidFuseException;
import com.github.ivanpost24.solidfuse.model.SolidHttpMetadata;
import com.github.ivanpost24.solidfuse.model.resource.SolidRDFSource;
import org.apache.jena.rdf.model.Model;
import org.apache.jena.riot.RDFDataMgr;
import org.apache.jena.riot.RDFFormat;
import org.apache.jena.riot.RiotException;

import java.io.OutputStream;
import java.time.Instant;
import java.util.Optional;

/**
 * <p>An interface for stores which contain RDF sources.</p>
 *
 * <p>Because Solid resources are generally stored on the Internet, all stores have an expiration system which
 * indicates when the resource needs to be fetched from the server again. All stores should automatically refresh
 * expired sources when performing operations.</p>
 */
public interface RDFStore {

    /**
     * Record for results of {@link #fetch(SolidRDFSource)}.
     * @param model model representing the fetched RDF source
     * @param metadata metadata extracted from HTTP response headers
     */
    record FetchResponse(Model model, SolidHttpMetadata metadata) {}

    /**
     * Returns {@code true} if this store contains the given RDF source.
     * @param resource RDF source to test for containment
     * @return {@code true} if this store contains the given RDF source, {@code false} otherwise
     */
    boolean contains(SolidRDFSource resource);

    /**
     * Registers the given RDF source to this store.
     * @param resource RDF source to register
     */
    void register(SolidRDFSource resource);

    /**
     * Fetches HTTP header metadata for the given RDF source if it is in this store.
     * @param resource RDF source for which to retrieve metadata
     * @return {@link SolidHttpMetadata} for this resource wrapped in an optional, or empty if this store does not
     *         contain the given resource
     * @throws SolidFuseException something bad happened when retrieving the metadata
     */
    Optional<SolidHttpMetadata> fetchHttpMetadata(SolidRDFSource resource) throws SolidFuseException;

    /**
     * Fetches the given RDF source from this store.
     * @param resource RDF source to retrieve
     * @return a {@link FetchResponse} containing the resource's data
     * @throws SolidFuseException something bad happened when retrieving the resource
     */
    Optional<FetchResponse> fetch(SolidRDFSource resource) throws SolidFuseException;

    /**
     * Serializes the data for the given RDF source using the given format into the given {@link OutputStream}.
     * @param resource RDF source to serialize
     * @param format format with which to serialize the named graph
     * @param out {@link OutputStream} to which the serialization will be written
     * @return {@code true} if the resource was successfully written, or {@code false} if the resource was not in the
     *         store
     * @throws SolidFuseException something bad happened when retrieving or serializing the resource
     */
    default boolean serialize(SolidRDFSource resource, RDFFormat format, OutputStream out) throws SolidFuseException {
        try {
            return fetch(resource).map(fetchResponse -> {
                if (fetchResponse.model().supportsTransactions()) {
                    fetchResponse.model().executeInTxn(() -> RDFDataMgr.write(out, fetchResponse.model(), format));
                } else {
                    RDFDataMgr.write(out, fetchResponse.model(), format);
                }
                return true;
            }).orElse(false);
        } catch (RiotException e) {
            throw new SerializationException(e);
        }
    }

    /**
     * <p>Removes the given RDF source from this store.</p>
     *
     * <p>If the resource is not in the store, then nothing happens.</p>
     * @param resource RDF source to remove
     */
    void remove(SolidRDFSource resource);

    /**
     * Gets the time at which this store's copy of the given RDF source was last updated.
     * @param resource RDF source for which to retrieve the last updated time
     * @return an {@link Instant} representing the time the resource was last updated in this store wrapped in an
     *         optional, or empty if this store does not contain the given resource
     * @throws SolidFuseException something bad happened when retrieving the last-updated time
     */
    Optional<Instant> getLastUpdated(SolidRDFSource resource) throws SolidFuseException;

    /**
     * <p>Checks whether the given RDF source has been marked as expired.</p>
     *
     * <p>Resources marked as expired will be updated the next time they are fetched.</p>
     *
     * <p>If the resource is not in the store, then {@code false} is returned.</p>
     * @param resource RDF source to check for expiration
     * @return {@code true} if the resource has expired, {@code false} otherwise
     */
    boolean hasExpired(SolidRDFSource resource);

    /**
     * <p>Marks the given RDF source as expired.</p>
     *
     * <p>Resources marked as expired will be updated the next time they are fetched.</p>
     *
     * <p>If the resource is not in the store, then nothing happens.</p>
     * @param resource RDF source to mark as expired
     */
    void markAsExpired(SolidRDFSource resource);

}
