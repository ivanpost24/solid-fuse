package com.github.ivanpost24.solidfuse.model.resource;

import com.github.ivanpost24.solidfuse.exceptions.InvalidResourceException;
import com.github.ivanpost24.solidfuse.exceptions.SolidFuseException;
import com.github.ivanpost24.solidfuse.exceptions.WrapperRuntimeException;
import com.github.ivanpost24.solidfuse.model.SolidContext;
import com.github.ivanpost24.solidfuse.model.storage.NonRDFStore;
import jnr.ffi.Pointer;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.*;
import java.net.URI;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Future;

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
        return store.fetch(this).map(NonRDFStore.FullFetchResponse::data).orElseThrow(() ->
                new InvalidResourceException("Resource " + getIdentifier() + " not in its own store. " +
                        "This is probably an implementation error."));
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
    public synchronized int read(Pointer buffer, long offset, long length) throws SolidFuseException {
        try (PipedOutputStream out = new PipedOutputStream(); PipedInputStream reader = new PipedInputStream(out)) {
            log.debug("{}: Reading (non-RDF) (offset = {}, length = {})...", getIdentifier(), offset, length);
            NonRDFStore.FetchResponse response = store.fetch(this, offset, length).orElseThrow(() ->
                    new InvalidResourceException("Resource " + getIdentifier() + " not in its own store. " +
                            "This is probably an implementation error."));
            try (InputStream data = response.data()) {
                Future<?> writeFuture = getContext().getExecutorService().submit(() -> {
                    try (out) {
                        data.transferTo(out);
                    } catch (SolidFuseException e) {
                        throw new WrapperRuntimeException(e);
                    } catch (IOException e) {
                        throw new WrapperRuntimeException(new SolidFuseException(e));
                    }
                });

                final byte[] buf = new byte[4096];
                int bytesRead;
                long currentOffset;
                long nextOffset;
                switch (response) {
                    case NonRDFStore.FullFetchResponse _ -> {
                        reader.skipNBytes(offset);
                        nextOffset = 0;
                    }
                    case NonRDFStore.PartialFetchResponse partialResponse -> {
                        reader.skipNBytes(Math.max(offset - partialResponse.offset(), 0));
                        nextOffset = Math.max(partialResponse.offset() - offset, 0);
                    }
                }
                while ((bytesRead = reader.read(buf)) != -1) {
                    currentOffset = nextOffset;
                    nextOffset = Math.min(currentOffset + bytesRead, length);
                    buffer.put(currentOffset, buf, 0, (int) (nextOffset - currentOffset));
                }
                log.debug("{}: Finished reading.", getIdentifier());
                writeFuture.get();
                return (int) nextOffset;
            }
        } catch (EOFException e) {
            return 0;
        } catch (IOException | InterruptedException e) {
            throw new SolidFuseException(e);
        } catch (ExecutionException e) {
            if (e.getCause() instanceof WrapperRuntimeException wrapperException) {
                throw (SolidFuseException) wrapperException.unwrap();
            }
            throw new SolidFuseException(e.getCause());
        }
    }

}
