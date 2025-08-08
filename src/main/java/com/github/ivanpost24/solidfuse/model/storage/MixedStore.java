package com.github.ivanpost24.solidfuse.model.storage;

import com.github.ivanpost24.solidfuse.exceptions.SolidFuseException;
import com.github.ivanpost24.solidfuse.model.SolidHttpMetadata;
import com.github.ivanpost24.solidfuse.model.resource.SolidNonRDFSource;
import com.github.ivanpost24.solidfuse.model.resource.SolidRDFSource;
import com.github.ivanpost24.solidfuse.model.resource.SolidResource;

import java.time.Instant;

public abstract class MixedStore implements RDFStore, NonRDFStore {

    public abstract boolean contains(SolidResource resource);

    public abstract void register(SolidResource resource);

    public abstract SolidHttpMetadata fetchHttpMetadata(SolidResource resource) throws SolidFuseException;

    public abstract FetchResponse.Full fetch(SolidResource resource) throws SolidFuseException;

    public abstract FetchResponse fetch(SolidResource resource, long offset, long length) throws SolidFuseException;

    public abstract void remove(SolidResource resource);

    public abstract Instant getLastUpdated(SolidResource resource) throws SolidFuseException;

    public abstract boolean hasExpired(SolidResource resource);

    public abstract void markAsExpired(SolidResource resource);

    @Override
    public boolean contains(SolidRDFSource resource) {
        return contains((SolidResource) resource);
    }

    @Override
    public void register(SolidRDFSource resource) {
        register((SolidResource) resource);
    }

    @Override
    public SolidHttpMetadata fetchHttpMetadata(SolidRDFSource resource) throws SolidFuseException {
        return fetchHttpMetadata((SolidResource) resource);
    }

    @Override
    public FetchResponse.Full fetch(SolidRDFSource resource) throws SolidFuseException {
        return fetch((SolidResource) resource);
    }

    @Override
    public FetchResponse fetch(SolidRDFSource resource, long offset, long length) throws SolidFuseException {
        return fetch((SolidResource) resource, offset, length);
    }

    @Override
    public void remove(SolidRDFSource resource) {
        remove((SolidResource) resource);
    }

    @Override
    public Instant getLastUpdated(SolidRDFSource resource) throws SolidFuseException {
        return getLastUpdated((SolidResource) resource);
    }

    @Override
    public boolean hasExpired(SolidRDFSource resource) {
        return hasExpired((SolidResource) resource);
    }

    @Override
    public void markAsExpired(SolidRDFSource resource) {
        markAsExpired((SolidResource) resource);
    }

    @Override
    public boolean contains(SolidNonRDFSource resource) {
        return contains((SolidResource) resource);
    }

    @Override
    public void register(SolidNonRDFSource resource) {
        register((SolidResource) resource);
    }

    @Override
    public SolidHttpMetadata fetchHttpMetadata(SolidNonRDFSource resource) throws SolidFuseException {
        return fetchHttpMetadata((SolidResource) resource);
    }

    @Override
    public FetchResponse.Full fetch(SolidNonRDFSource resource) throws SolidFuseException {
        return fetch((SolidResource) resource);
    }

    @Override
    public FetchResponse fetch(SolidNonRDFSource resource, long offset, long length) throws SolidFuseException {
        return fetch((SolidResource) resource, offset, length);
    }

    @Override
    public void remove(SolidNonRDFSource resource) {
        remove((SolidResource) resource);
    }

    @Override
    public Instant getLastUpdated(SolidNonRDFSource resource) throws SolidFuseException {
        return getLastUpdated((SolidResource) resource);
    }

    @Override
    public boolean hasExpired(SolidNonRDFSource resource) {
        return hasExpired((SolidResource) resource);
    }

    @Override
    public void markAsExpired(SolidNonRDFSource resource) {
        markAsExpired((SolidResource) resource);
    }
}
