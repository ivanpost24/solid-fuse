package com.github.ivanpost24.solidfuse.model.storage;

import com.github.ivanpost24.solidfuse.exceptions.SerializationException;
import com.github.ivanpost24.solidfuse.exceptions.SolidFuseException;
import com.github.ivanpost24.solidfuse.model.resource.SolidRDFSource;
import org.apache.jena.rdf.model.Model;
import org.apache.jena.riot.RDFDataMgr;
import org.apache.jena.riot.RDFFormat;
import org.apache.jena.riot.RiotException;

import java.io.OutputStream;
import java.util.Optional;

/**
 * An interface for {@link RDFStore}s that cache resource data locally.
 */
public interface CachedRDFStore extends RDFStore {

    /**
     * Retrieves the cached data for the provided RDF source.
     * @param resource resource for which to retrieve the cached version
     * @return cached resource data wrapped in an optional, or empty if there is no cached version
     * @throws SolidFuseException something went wrong while retrieving the cached version of the resource
     */
    Optional<? extends Model> getCachedVersion(SolidRDFSource resource) throws SolidFuseException;

    /**
     * Serializes the cached data for the given RDF source using the given format into the given {@link OutputStream}.
     * @param resource RDF source for which to serialize the cached version
     * @param format format with which to serialize the named graph
     * @param out {@link OutputStream} to which the serialization will be written
     * @return {@code true} if the resource was successfully written, or {@code false} if the resource was not cached in
     *         the store
     * @throws SolidFuseException something bad happened when retrieving or serializing the resource
     */
    default boolean serializeCachedVersion(SolidRDFSource resource, RDFFormat format, OutputStream out) throws SolidFuseException {
        try {
            return getCachedVersion(resource).map(model -> {
                if (model.supportsTransactions()) {
                    model.executeInTxn(() -> RDFDataMgr.write(out, model, format));
                } else {
                    RDFDataMgr.write(out, model, format);
                }
                return true;
            }).orElse(false);
        } catch (RiotException e) {
            throw new SerializationException(e);
        }
    }

}
