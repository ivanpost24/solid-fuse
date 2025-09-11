package com.github.ivanpost24.solidfuse.model;

import com.github.ivanpost24.solidfuse.client.SolidClient;
import com.github.ivanpost24.solidfuse.exceptions.SolidFuseException;
import com.github.ivanpost24.solidfuse.model.resource.SolidContainerResource;
import com.github.ivanpost24.solidfuse.model.resource.SolidNonRDFSource;
import com.github.ivanpost24.solidfuse.model.resource.SolidRDFSource;
import com.github.ivanpost24.solidfuse.model.resource.SolidResource;
import com.github.ivanpost24.solidfuse.model.storage.RemoteOnlyStore;
import com.github.ivanpost24.solidfuse.web.Namespace;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.eclipse.jetty.ee10.servlet.ServletContextHandler;
import org.eclipse.jetty.util.component.ContainerLifeCycle;

import java.net.URI;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;

/**
 * <p>A context for keeping track of Solid resources and fetching resources from a Solid server.</p>
 *
 * <p>A Solid context maintains a collection of all resources created through it. Resource objects which have already
 * been created will be reused, preserving all their type information.</p>
 */
public class SolidContext extends ContainerLifeCycle {

    private static final Logger log = LogManager.getLogger(SolidContext.class);
    private final SolidClient client;
    private final SolidMetadataStore metadataStore;
    private final RemoteOnlyStore remoteOnlyStore;
    private final ExecutorService executor;

    private final Map<URI, SolidResource> resources = new ConcurrentHashMap<>();

    /**
     * Creates a new Solid context.
     * @param client Solid client to use for making requests
     */
    public SolidContext(SolidClient client) {
        this.client = client;
        addManaged(this.client);
        this.metadataStore = new SolidMetadataStore(this);
        this.remoteOnlyStore = new RemoteOnlyStore(this);
        this.executor = client.getExecutorService();
    }

    /**
     * <p>Creates a {@link SolidResource} object for the Solid resource at the given URI, or fetches an existing one
     * if this resource already has a corresponding object.</p>
     *
     * <p>The exact type of the returned object will depend on metadata provided by the Solid server. RDF sources will
     * have type {@link SolidRDFSource}, non-RDF sources will have type {@link SolidNonRDFSource}, and container
     * resources will have type {@link SolidContainerResource}.</p>
     * @param identifier URI indicating this resource's location on the Internet
     * @return a {@link SolidResource} object
     * @throws SolidFuseException something went wrong when fetching the resource
     */
    public SolidResource createResource(URI identifier) throws SolidFuseException {
        if (resources.containsKey(identifier)) {
            return resources.get(identifier);
        }
        SolidHttpMetadata metadata = SolidHttpMetadata.parse(identifier, client.head(identifier));
        final List<URI> types = metadata.getRdfTypes();
        final String contentType = metadata.getContentType().orElse("");
        final SolidResource resource;
        if (types.contains(Namespace.ldp.getUri("Container"))
                || types.contains(Namespace.ldp.getUri("BasicContainer"))) {
            resource = new SolidContainerResource(this, identifier, metadataStore.getContainerStore());
        } else if (types.contains(Namespace.ldp.getUri("RDFSource"))
                || contentType.startsWith("text/turtle")
                || contentType.startsWith("application/ld+json")
                || contentType.startsWith("application/rdf+xml")
                || contentType.startsWith("text/n3")
                || contentType.startsWith("application/trig")) {
            resource = new SolidRDFSource(this, identifier, null);
        } else {
            resource = new SolidNonRDFSource(this, identifier, null);
        }
        log.debug("Resource {} DAO created with type {}", identifier, resource.getClass().getTypeName());
        return resource;
    }

    /**
     * Gets a {@link SolidResource} object which is already known to this context.
     * @param identifier URI indicating this resource's location on the Internet
     * @return a {@link SolidResource} object for the resource if it was registered wrapped in an optional, or empty if
     *         no resource with that identifier has been registered
     */
    public Optional<SolidResource> getRegisteredResource(URI identifier) {
        return Optional.ofNullable(resources.get(identifier));
    }

    /**
     * Gets this context's {@link SolidClient}.
     * @return this context's {@link SolidClient}
     */
    public SolidClient getClient() {
        return client;
    }

    /**
     * Gets this context's {@link SolidMetadataStore}.
     * @return this context's {@link SolidMetadataStore}
     */
    public SolidMetadataStore getMetadataStore() {
        return metadataStore;
    }

    /**
     * Gets this context's {@link RemoteOnlyStore}.
     * @return this context's {@link RemoteOnlyStore}
     */
    public RemoteOnlyStore getRemoteOnlyStore() {
        return remoteOnlyStore;
    }

    /**
     * Gets this context's {@link ExecutorService}.
     * @return this context's {@link ExecutorService}
     */
    public ExecutorService getExecutorService() {
        return executor;
    }

}
