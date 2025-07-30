package com.github.ivanpost24.solidfuse.model.storage;

import com.github.ivanpost24.solidfuse.exceptions.SolidFuseException;
import com.github.ivanpost24.solidfuse.model.resource.SolidNonRDFSource;

import java.io.InputStream;

/**
 * An interface for {@link NonRDFStore}s that cache resource data locally.
 */
public interface CachedNonRDFStore extends NonRDFStore {

    /**
     * Retrieves the cached data for the provided non-RDF source.
     * @param resource resource for which to retrieve the cached version
     * @return cached resource data wrapped in an optional, or empty if there is no cached version
     * @throws SolidFuseException something went wrong while retrieving the cached version of the resource
     */
    InputStream getCachedVersion(SolidNonRDFSource resource) throws SolidFuseException;

}
