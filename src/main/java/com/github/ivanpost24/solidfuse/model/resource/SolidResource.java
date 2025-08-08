package com.github.ivanpost24.solidfuse.model.resource;

import com.github.ivanpost24.solidfuse.exceptions.SolidFuseException;
import com.github.ivanpost24.solidfuse.exceptions.WrapperRuntimeException;
import com.github.ivanpost24.solidfuse.model.SolidContext;
import com.github.ivanpost24.solidfuse.model.SolidDescription;
import com.github.ivanpost24.solidfuse.model.SolidHttpMetadata;
import com.github.ivanpost24.solidfuse.model.storage.FetchResponse;
import jnr.ffi.Pointer;
import org.apache.jena.graph.Node;
import org.apache.jena.graph.NodeFactory;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.*;
import java.lang.ref.WeakReference;
import java.net.URI;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Future;

/**
 * <p>Base class for all Solid resource representations.</p>
 *
 * <p>All Solid resources have a URI identifier representing its location on the Internet.</p>
 */
public sealed abstract class SolidResource permits SolidRDFSource, SolidNonRDFSource {

    private static final Logger log = LogManager.getLogger(SolidResource.class);
    private final WeakReference<SolidContext> context;

    private final URI identifier;

    /**
     * Creates a new representation of a Solid resource.
     * @param context a Solid context for this resource
     * @param identifier URI indicating this resource's location on the Internet
     */
    public SolidResource(SolidContext context, URI identifier) {
        this.context = new WeakReference<>(context);
        this.identifier = identifier;
    }

    /**
     * Gets this resource's context.
     * @return this resource's {@link SolidContext}
     */
    public SolidContext getContext() {
        return context.get();
    }

    /**
     * Gets this resource's URI, which represents its location on the Internet.
     * @return this resource's URI
     */
    public URI getIdentifier() {
        return identifier;
    }

    public Node asNode() {
        return NodeFactory.createURI(identifier.toString());
    }

    public abstract SolidHttpMetadata fetchHttpMetadata() throws SolidFuseException;

    public abstract void updateIfNecessary() throws SolidFuseException;

    public abstract FetchResponse.Full fetch() throws SolidFuseException;

    public abstract FetchResponse fetch(long offset, long length) throws SolidFuseException;

    /**
     * Writes the contents of this resource to the provided C buffer.
     * @param buffer a C buffer
     * @param offset offset from which data will be copied from the resource, in bytes
     * @param length the maximum number of bytes to transfer
     * @return actual number of bytes transferred. If the number of bytes transferred exceeds {@link Integer#MAX_VALUE},
     *         then the behavior is undefined.
     * @throws SolidFuseException something went wrong when retrieving the resource
     */
    public synchronized int read(Pointer buffer, long offset, long length) throws SolidFuseException {
        try (PipedOutputStream out = new PipedOutputStream(); PipedInputStream reader = new PipedInputStream(out)) {
            log.debug("{}: Reading (RDF) (offset = {}, length = {})...", getIdentifier(), offset, length);
            FetchResponse response = fetch(offset, length);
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
                    case FetchResponse.Full _ -> {
                        reader.skipNBytes(offset);
                        nextOffset = 0;
                    }
                    case FetchResponse.Partial partialResponse -> {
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

    /**
     * Get the provided property of this resource from the context's metadata store.
     *
     * @param property URI for the property type
     * @return value of the property wrapped in an optional, if it could be found
     * @throws SolidFuseException something went wrong when getting the property
     */
    public Optional<Node> getProperty(URI property) throws SolidFuseException {
        return getContext().getMetadataStore().getProperty(this, property);
    }

    /**
     * Get a reference to this resource's description resource.
     * @return a reference to a description of the provided resource
     */
    public SolidDescription getDescription() {
        return getContext().getMetadataStore().getDescription(this);
    }

    @Override
    public int hashCode() {
        return Objects.hash(getContext(), identifier);
    }

    @Override
    public boolean equals(Object o) {
        if (!(o instanceof SolidResource resource)) return false;
        return Objects.equals(getContext(), resource.getContext()) && Objects.equals(identifier, resource.identifier);
    }

    @Override
    public String toString() {
        return getClass().getTypeName() + "{identifier=" + identifier + "}";
    }

}
