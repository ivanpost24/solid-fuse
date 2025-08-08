package com.github.ivanpost24.solidfuse.model.storage;

import com.github.ivanpost24.solidfuse.exceptions.SolidFuseException;
import com.github.ivanpost24.solidfuse.model.resource.SolidNonRDFSource;
import com.github.ivanpost24.solidfuse.model.resource.SolidRDFSource;
import com.github.ivanpost24.solidfuse.model.resource.SolidResource;

import java.io.InputStream;

public abstract class CachedMixedStore extends MixedStore implements CachedRDFStore, CachedNonRDFStore {

    public abstract InputStream getCachedVersion(SolidResource resource) throws SolidFuseException;

    @Override
    public InputStream getCachedVersion(SolidRDFSource resource) throws SolidFuseException {
        return getCachedVersion((SolidResource) resource);
    }

    @Override
    public InputStream getCachedVersion(SolidNonRDFSource resource) throws SolidFuseException {
        return getCachedVersion((SolidResource) resource);
    }

}
