package com.github.ivanpost24.solidfuse.model.resource;

import com.github.ivanpost24.solidfuse.exceptions.InvalidResourceException;
import com.github.ivanpost24.solidfuse.exceptions.SolidFuseException;
import com.github.ivanpost24.solidfuse.exceptions.WrapperRuntimeException;
import com.github.ivanpost24.solidfuse.model.SolidContext;
import com.github.ivanpost24.solidfuse.model.storage.RDFStore;
import jnr.ffi.Pointer;
import org.apache.jena.rdf.model.Model;
import org.apache.jena.riot.RDFFormat;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.EOFException;
import java.io.IOException;
import java.io.PipedInputStream;
import java.io.PipedOutputStream;
import java.net.URI;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Future;

/**
 * Represents an RDF source stored on a Solid server.
 */
public non-sealed class SolidRDFSource extends SolidResource {

    private static final Logger log = LogManager.getLogger(SolidRDFSource.class);

    private RDFStore store;

    /**
     * Creates a new {@code SolidRDFSource}.
     * @param context a Solid context for this resource
     * @param identifier URI indicating this resource's location on the Internet
     * @param store an {@link RDFStore} which provides the data. If {@code null}, then use the current context's
     *              remote-only store.
     */
    public SolidRDFSource(SolidContext context, URI identifier, RDFStore store) {
        super(context, identifier);
        if (store == null) {
            this.store = getContext().getRemoteOnlyStore();
        } else {
            this.store = store;
        }
        this.store.register(this);
    }

    /**
     * Retrieves a Jena model for this resource from this resource's store.
     * @return a {@link Model} for this resource
     * @throws SolidFuseException something went wrong when fetching the resource
     */
    public Model getModel() throws SolidFuseException {
        return store.fetch(this).map(RDFStore.FetchResponse::model).orElseThrow(() ->
                new InvalidResourceException("Resource " + getIdentifier() + " not in its own store. " +
                        "This is probably an implementation error."));
    }

    /**
     * Gets this resource's store.
     * @return an {@link RDFStore}
     */
    public RDFStore getStore() {
        return store;
    }

    /**
     * <p>Sets this resource's store.</p>
     *
     * <p>This method automatically removes this resource from the old store and registers with the new one.</p>
     * @param store a new {@link RDFStore}. If {@code null}, then use the current context's remote-only store.
     */
    public void setStore(RDFStore store) {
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
            Future<?> writeFuture = getContext().getExecutorService().submit(() -> {
                try (out) {
                    store.serialize(this, RDFFormat.TURTLE_PRETTY, out);
                } catch (SolidFuseException e) {
                    throw new WrapperRuntimeException(e);
                } catch (IOException e) {
                    throw new WrapperRuntimeException(new SolidFuseException(e));
                }
            });
            final byte[] buf = new byte[4096];
            int bytesRead;
            long currentOffset;
            long nextOffset = 0;
            reader.skipNBytes(offset);
            while ((bytesRead = reader.read(buf)) != -1) {
                currentOffset = nextOffset;
                nextOffset = Math.min(currentOffset + bytesRead, length);
                buffer.put(currentOffset, buf, 0, (int) (nextOffset - currentOffset));
            }
            writeFuture.get();
            return (int) nextOffset;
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
