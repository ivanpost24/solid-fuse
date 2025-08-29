package com.github.ivanpost24.solidfuse.model.storage;

import com.github.ivanpost24.solidfuse.client.SolidClient;
import com.github.ivanpost24.solidfuse.exceptions.NoSuchEntityException;
import com.github.ivanpost24.solidfuse.exceptions.SolidFuseException;
import com.github.ivanpost24.solidfuse.model.SolidContext;
import com.github.ivanpost24.solidfuse.model.SolidHttpMetadata;
import com.github.ivanpost24.solidfuse.model.resource.SolidRDFSource;
import com.github.ivanpost24.solidfuse.model.resource.SolidResource;
import org.apache.jena.rdf.model.Model;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.InputStream;
import java.net.URI;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

/**
 * Store for Solid resources that will always fetch data using the provided Solid client.
 */
public class RemoteOnlyStore extends MixedStore {

    private static final Logger log = LogManager.getLogger(RemoteOnlyStore.class);

    private final SolidContext context;
    private final Map<URI, Instant> lastRetrieved = new HashMap<>();

    /**
     * Creates a new {@code RemoteOnlyStore}.
     */
    public RemoteOnlyStore(SolidContext context) {
        this.context = context;
    }

    @Override
    public SolidContext getContext() {
        return context;
    }

    @Override
    public boolean contains(SolidResource resource) {
        log.trace("{}.contains(resource={})", this, resource);
        return lastRetrieved.containsKey(resource.getIdentifier());
    }

    @Override
    public Instant getLastUpdated(SolidResource resource) throws NoSuchEntityException {
        log.trace("{}.getLastUpdated(resource={})", this, resource);
        checkContains(resource);
        return lastRetrieved.get(resource.getIdentifier());
    }

    @Override
    public SolidHttpMetadata fetchHttpMetadata(SolidResource resource) throws SolidFuseException {
        log.trace("{}.fetchHttpMetadata(resource={})", this, resource);
        checkContains(resource);
        return SolidHttpMetadata.parse(resource.getIdentifier(), context.getClient().head(resource));
    }

    @Override
    public ModelFetchResponse fetchModel(SolidRDFSource resource) throws SolidFuseException {
        log.trace("{}.fetch(resource={})", this, resource);
        checkContains(resource);
        SolidClient.Response<Model> response = context.getClient().getModel(resource);
        return new ModelFetchResponse(response.data(),
                SolidHttpMetadata.parse(resource.getIdentifier(), response.headers()));
    }

    @Override
    public FetchResponse.Full fetch(SolidResource resource) throws SolidFuseException {
        log.trace("{}.fetch(resource={})", this, resource);
        checkContains(resource);
        SolidClient.Response<InputStream> response = context.getClient().get(resource);
        return new FetchResponse.Full(response.data(),
                SolidHttpMetadata.parse(resource.getIdentifier(), response.headers()));
    }

    @Override
    public FetchResponse fetch(SolidResource resource, long offset, long length) throws SolidFuseException {
        log.trace("{}.fetch(resource={}, offset={}, length={})", this, resource, offset, length);
        checkContains(resource);
        SolidClient.Response<InputStream> response = context.getClient().get(resource, offset, length);
        if (response.range().isPresent()) {
            SolidClient.Range range = response.range().get();
            return new FetchResponse.Partial(response.data(),
                    SolidHttpMetadata.parse(resource.getIdentifier(), response.headers()),
                    range.start(), range.length());
        } else {
            return new FetchResponse.Full(response.data(),
                    SolidHttpMetadata.parse(resource.getIdentifier(), response.headers()));
        }
    }

    @Override
    public void register(SolidResource resource) {
        log.trace("{}.register(resource={})", this, resource);
        lastRetrieved.put(resource.getIdentifier(), Instant.now());
    }

    public void remove(SolidResource resource) {
        log.trace("{}.remove(resource={})", this, resource);
        lastRetrieved.remove(resource.getIdentifier());
    }

    @Override
    public boolean hasExpired(SolidResource resource) {
        log.trace("{}.hasExpired(resource={})", this, resource);
        return true;
    }

    @Override
    public void markAsExpired(SolidResource resource) {
        // This is intentionally empty; all resources expire immediately
        log.trace("{}.markAsExpired(resource={})", this, resource);
    }

    private void checkContains(SolidResource resource) throws NoSuchEntityException {
        if (!contains(resource)) {
            throw new NoSuchEntityException(this + " does not contain " + resource);
        }
    }

}
