package com.github.ivanpost24.solidfuse.model.resource;

import com.github.ivanpost24.solidfuse.exceptions.SolidFuseException;
import com.github.ivanpost24.solidfuse.model.SolidContext;
import com.github.ivanpost24.solidfuse.model.SolidHttpMetadata;
import com.github.ivanpost24.solidfuse.model.storage.FetchResponse;
import com.github.ivanpost24.solidfuse.model.storage.NonRDFStore;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.InputStream;
import java.net.URI;

/**
 * Represents a non-RDF source stored on a Solid server.
 */
public non-sealed class SolidNonRDFSource extends SolidResource {

    private static final Logger log = LogManager.getLogger(SolidNonRDFSource.class);
    private NonRDFStore store;

    /**
     * Creates a new {@code SolidNonRDFSource}.
     * @param context a Solid context for this resource
     * @param identifier URI indicating this resource's location on the Internet
     * @param store a {@link NonRDFStore} which provides the data. If {@code null}, then use the current context's
     *              remote-only store.
     */
    public SolidNonRDFSource(SolidContext context, URI identifier, NonRDFStore store) {
        super(context, identifier);
        if (store == null) {
            this.store = getContext().getRemoteOnlyStore();
        } else {
            this.store = store;
        }
        this.store.register(this);
    }

    /**
     * Retrieves an input stream for this resource from this resource's store.
     * @return an {@link InputStream} for this resource
     * @throws SolidFuseException something went wrong when fetching the resource
     */
    public InputStream getInputStream() throws SolidFuseException {
        return store.fetch(this).data();
    }

    /**
     * Gets this resource's store.
     * @return an {@link NonRDFStore}
     */
    public NonRDFStore getStore() {
        return store;
    }

    /**
     * <p>Sets this resource's store.</p>
     *
     * <p>This method automatically removes this resource from the old store and registers with the new one.</p>
     * @param store a new {@link NonRDFStore}. If {@code null}, then use the current context's remote-only store.
     */
    public void setStore(NonRDFStore store) {
        this.store.remove(this);
        if (store == null) {
            this.store = getContext().getRemoteOnlyStore();
        } else {
            this.store = store;
        }
        this.store.register(this);
    }

    @Override
    public SolidHttpMetadata fetchHttpMetadata() throws SolidFuseException {
        return store.fetchHttpMetadata(this);
    }

    @Override
    public void updateIfNecessary() throws SolidFuseException {
        store.updateIfNecessary(this);
    }

    @Override
    public FetchResponse.Full fetch() throws SolidFuseException {
        return store.fetch(this);
    }

    @Override
    public FetchResponse fetch(long offset, long length) throws SolidFuseException {
        return store.fetch(this, offset, length);
    }

}
