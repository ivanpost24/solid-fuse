package com.github.ivanpost24.solidfuse.model.storage;

import com.github.ivanpost24.solidfuse.client.SolidClient;
import com.github.ivanpost24.solidfuse.exceptions.SolidFuseException;
import com.github.ivanpost24.solidfuse.model.SolidHttpMetadata;
import com.github.ivanpost24.solidfuse.model.resource.SolidNonRDFSource;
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
import java.util.Optional;

/**
 * Store for Solid resources that will always fetch data using the provided Solid client.
 */
public class RemoteOnlyStore implements RDFStore, NonRDFStore {

    private static final Logger log = LogManager.getLogger(RemoteOnlyStore.class);

    private final SolidClient client;
    private final Map<URI, Instant> lastRetrieved = new HashMap<>();

    /**
     * Creates a new {@code RemoteOnlyStore}.
     * @param client a Solid client, which will be used to fetch resources
     */
    public RemoteOnlyStore(SolidClient client) {
        this.client = client;
    }

    @Override
    public boolean contains(SolidRDFSource resource) {
        return contains((SolidResource) resource);
    }

    @Override
    public boolean contains(SolidNonRDFSource resource) {
        return contains((SolidResource) resource);
    }

    private boolean contains(SolidResource resource) {
        log.trace("{}.contains(resource={})", this, resource);
        return lastRetrieved.containsKey(resource.getIdentifier());
    }

    @Override
    public Optional<Instant> getLastUpdated(SolidRDFSource resource) {
        return getLastUpdated((SolidResource) resource);
    }

    @Override
    public Optional<Instant> getLastUpdated(SolidNonRDFSource resource) {
        return getLastUpdated((SolidResource) resource);
    }

    private Optional<Instant> getLastUpdated(SolidResource resource) {
        log.trace("{}.getLastUpdated(resource={})", this, resource);
        return Optional.ofNullable(lastRetrieved.get(resource.getIdentifier()));
    }

    @Override
    public Optional<SolidHttpMetadata> fetchHttpMetadata(SolidRDFSource resource) throws SolidFuseException {
        return fetchHttpMetadata((SolidResource) resource);
    }

    @Override
    public Optional<SolidHttpMetadata> fetchHttpMetadata(SolidNonRDFSource resource) throws SolidFuseException {
        return fetchHttpMetadata((SolidResource) resource);
    }

    private Optional<SolidHttpMetadata> fetchHttpMetadata(SolidResource resource) throws SolidFuseException {
        log.trace("{}.fetchHttpMetadata(resource={})", this, resource);
        if (!contains(resource)) {
            return Optional.empty();
        }
        return Optional.of(SolidHttpMetadata.parse(client.head(resource)));
    }

    @Override
    public Optional<RDFStore.FetchResponse> fetch(SolidRDFSource resource) throws SolidFuseException {
        log.trace("{}.fetch(resource={})", this, resource);
        if (!contains(resource)) {
            return Optional.empty();
        }
        SolidClient.Response<Model> response = client.get(resource);
        return Optional.of(new RDFStore.FetchResponse(response.data(), SolidHttpMetadata.parse(response.headers())));
    }

    @Override
    public Optional<NonRDFStore.FullFetchResponse> fetch(SolidNonRDFSource resource) throws SolidFuseException {
        log.trace("{}.fetch(resource={})", this, resource);
        if (!contains(resource)) {
            return Optional.empty();
        }
        SolidClient.Response<InputStream> response = client.get(resource);
        return Optional.of(new FullFetchResponse(response.data(), SolidHttpMetadata.parse(response.headers())));
    }

    @Override
    public Optional<NonRDFStore.FetchResponse> fetch(SolidNonRDFSource resource, long offset, long length) throws SolidFuseException {
        log.trace("{}.fetch(resource={}, offset={}, length={})", this, resource, offset, length);
        if (!contains(resource)) {
            return Optional.empty();
        }
        SolidClient.Response<InputStream> response = client.get(resource, offset, length);
        if (response.range().isPresent()) {
            SolidClient.Range range = response.range().get();
            return Optional.of(new PartialFetchResponse(response.data(), SolidHttpMetadata.parse(response.headers()),
                    range.start(), range.length()));
        } else {
            return Optional.of(new FullFetchResponse(response.data(), SolidHttpMetadata.parse(response.headers())));
        }
    }

    public void register(SolidRDFSource resource) {
        register((SolidResource) resource);
    }

    public void register(SolidNonRDFSource resource) {
        register((SolidResource) resource);
    }

    private void register(SolidResource resource) {
        log.trace("{}.register(resource={})", this, resource);
        lastRetrieved.put(resource.getIdentifier(), Instant.now());
    }

    @Override
    public void remove(SolidRDFSource resource) {
        remove((SolidResource) resource);
    }

    @Override
    public void remove(SolidNonRDFSource resource) {
        remove((SolidResource) resource);
    }

    private void remove(SolidResource resource) {
        log.trace("{}.remove(resource={})", this, resource);
        lastRetrieved.remove(resource.getIdentifier());
    }

    @Override
    public boolean hasExpired(SolidRDFSource resource) {
        log.trace("{}.hasExpired(resource={})", this, resource);
        return true;
    }

    @Override
    public boolean hasExpired(SolidNonRDFSource resource) {
        log.trace("{}.hasExpired(resource={})", this, resource);
        return true;
    }

    @Override
    public void markAsExpired(SolidRDFSource resource) {
        // This is intentionally empty; all resources expire immediately
        log.trace("{}.markAsExpired(resource={})", this, resource);
    }

    @Override
    public void markAsExpired(SolidNonRDFSource resource) {
        // This is intentionally empty; all resources expire immediately
        log.trace("{}.markAsExpired(resource={})", this, resource);
    }

}
