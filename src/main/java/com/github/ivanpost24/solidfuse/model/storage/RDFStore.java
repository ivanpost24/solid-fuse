package com.github.ivanpost24.solidfuse.model.storage;

import com.github.ivanpost24.solidfuse.exceptions.NoSuchEntityException;
import com.github.ivanpost24.solidfuse.exceptions.SerializationException;
import com.github.ivanpost24.solidfuse.exceptions.SolidFuseException;
import com.github.ivanpost24.solidfuse.exceptions.WrapperRuntimeException;
import com.github.ivanpost24.solidfuse.model.SolidContext;
import com.github.ivanpost24.solidfuse.model.SolidHttpMetadata;
import com.github.ivanpost24.solidfuse.model.resource.SolidRDFSource;
import com.github.ivanpost24.solidfuse.util.ExceptionalPipedInputStream;
import org.apache.commons.io.input.BoundedInputStream;
import org.apache.jena.rdf.model.Model;
import org.apache.jena.riot.RDFDataMgr;
import org.apache.jena.riot.RDFFormat;
import org.apache.jena.riot.RiotException;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.PipedOutputStream;
import java.time.Instant;

/**
 * <p>An interface for stores which contain RDF sources.</p>
 *
 * <p>Because Solid resources are generally stored on the Internet, all stores have an expiration system which
 * indicates when the resource needs to be fetched from the server again. All stores should automatically refresh
 * expired sources when performing operations.</p>
 */
public interface RDFStore {

    SolidContext getContext();

    /**
     * Returns {@code true} if this store contains the given RDF source.
     * @param resource RDF source to test for containment
     * @return {@code true} if this store contains the given RDF source, {@code false} otherwise
     */
    boolean contains(SolidRDFSource resource);

    /**
     * Registers the given non-RDF source to this store.
     * @param resource non-RDF source to register
     */
    void register(SolidRDFSource resource);

    /**
     * Fetches HTTP header metadata for the given RDF source if it is in this store.
     * @param resource non-RDF source for which to retrieve metadata
     * @return {@link SolidHttpMetadata} for this resource wrapped in an optional, or empty if this store does not
     *         contain the given resource
     * @throws SolidFuseException something bad happened when retrieving the metadata
     */
    SolidHttpMetadata fetchHttpMetadata(SolidRDFSource resource) throws SolidFuseException;

    default void updateIfNecessary(SolidRDFSource resource) throws SolidFuseException {
        fetchModel(resource);
    }

    /**
     * Fetches the given non-RDF source from this store.
     * @param resource non-RDF source to retrieve
     * @return a {@link RDFStore.ModelFetchResponse} containing the resource's data
     * @throws SolidFuseException something bad happened when retrieving the resource
     */
    default FetchResponse.Full fetch(SolidRDFSource resource) throws SolidFuseException {
        if (!contains(resource)) {
            throw new NoSuchEntityException(this + " does not contain resource " + resource.getIdentifier());
        }
        try (PipedOutputStream out = new PipedOutputStream()) {
            ExceptionalPipedInputStream inputStream = new ExceptionalPipedInputStream(out);
            getContext().getExecutorService().submit(() -> {
                try {
                    serialize(resource, RDFFormat.TURTLE_PRETTY, out);
                } catch (SolidFuseException e) {
                    inputStream.markException(e);
                }
            });
            return new FetchResponse.Full(inputStream, fetchHttpMetadata(resource));
        } catch (WrapperRuntimeException e) {
            throw (SolidFuseException) e.unwrap();
        } catch (IOException e) {
            throw new SolidFuseException(e);
        }
    }

    default FetchResponse fetch(SolidRDFSource resource, long offset, long length) throws SolidFuseException {
        if (!contains(resource)) {
            throw new NoSuchEntityException(this + " does not contain resource " + resource.getIdentifier());
        }
        FetchResponse.Full fetchResponse = fetch(resource);
        try {
            InputStream origin = fetchResponse.data();
            origin.skipNBytes(offset);
            return new FetchResponse.Partial(
                    BoundedInputStream.builder()
                            .setInputStream(origin)
                            .setMaxCount(length)
                            .get(),
                    fetchResponse.metadata(),
                    offset,
                    length
            );
        } catch (IOException e) {
            throw new SolidFuseException(e);
        }
    }

    /**
     * Fetches the given RDF source from this store, reading its data into a model.
     * @param resource RDF source to retrieve
     * @return a {@link ModelFetchResponse} containing the resource's data
     * @throws SolidFuseException something bad happened when retrieving the resource
     */
    ModelFetchResponse fetchModel(SolidRDFSource resource) throws SolidFuseException;

    void remove(SolidRDFSource resource);

    /**
     * Gets the time at which this store's copy of the given non-RDF source was last updated.
     * @param resource non-RDF source for which to retrieve the last updated time
     * @return an {@link Instant} representing the time the resource was last updated in this store wrapped in an
     *         optional, or empty if this store does not contain the given resource
     * @throws SolidFuseException something bad happened when retrieving the last-updated time
     */
    Instant getLastUpdated(SolidRDFSource resource) throws SolidFuseException;

    /**
     * <p>Checks whether the given non-RDF source has been marked as expired.</p>
     *
     * <p>Resources marked as expired will be updated the next time they are fetched.</p>
     *
     * <p>If the resource is not in the store, then {@code false} is returned.</p>
     * @param resource non-RDF source to check for expiration
     * @return {@code true} if the resource has expired, {@code false} otherwise
     */
    boolean hasExpired(SolidRDFSource resource);

    /**
     * <p>Marks the given non-RDF source as expired.</p>
     *
     * <p>Resources marked as expired will be updated the next time they are fetched.</p>
     *
     * <p>If the resource is not in the store, then nothing happens.</p>
     * @param resource non-RDF source to mark as expired
     */
    void markAsExpired(SolidRDFSource resource);

    /**
     * Record for results of {@link #fetchModel(SolidRDFSource)}}.
     * @param model model representing the fetched RDF source
     * @param metadata metadata extracted from HTTP response headers
     */
    record ModelFetchResponse(Model model, SolidHttpMetadata metadata) {}

    /**
     * Serializes the data for the given RDF source using the given format into the given {@link OutputStream}.
     * @param resource RDF source to serialize
     * @param format format with which to serialize the named graph
     * @param out {@link OutputStream} to which the serialization will be written
     * @throws SolidFuseException something bad happened when retrieving or serializing the resource
     */
    default void serialize(SolidRDFSource resource, RDFFormat format, OutputStream out) throws SolidFuseException {
        if (!contains(resource)) {
            throw new NoSuchEntityException(this + " does not contain resource " + resource.getIdentifier());
        }
        try {
            ModelFetchResponse fetchResponse = fetchModel(resource);
            if (fetchResponse.model().supportsTransactions()) {
                fetchResponse.model().executeInTxn(() -> RDFDataMgr.write(out, fetchResponse.model(), format));
            } else {
                RDFDataMgr.write(out, fetchResponse.model(), format);
            }
        } catch (RiotException e) {
            throw new SerializationException(e);
        }
    }

}
