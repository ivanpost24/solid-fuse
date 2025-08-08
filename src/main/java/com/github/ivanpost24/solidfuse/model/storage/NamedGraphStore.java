package com.github.ivanpost24.solidfuse.model.storage;

import com.github.ivanpost24.solidfuse.client.SolidClient;
import com.github.ivanpost24.solidfuse.exceptions.NoSuchEntityException;
import com.github.ivanpost24.solidfuse.exceptions.SerializationException;
import com.github.ivanpost24.solidfuse.exceptions.SolidFuseException;
import com.github.ivanpost24.solidfuse.exceptions.WrapperRuntimeException;
import com.github.ivanpost24.solidfuse.model.SolidContext;
import com.github.ivanpost24.solidfuse.model.SolidHttpMetadata;
import com.github.ivanpost24.solidfuse.model.resource.SolidRDFSource;
import com.github.ivanpost24.solidfuse.model.resource.SolidResource;
import com.github.ivanpost24.solidfuse.web.Namespace;
import org.apache.commons.lang3.function.FailableFunction;
import org.apache.jena.datatypes.xsd.XSDDatatype;
import org.apache.jena.graph.Node;
import org.apache.jena.graph.NodeFactory;
import org.apache.jena.graph.Triple;
import org.apache.jena.query.Dataset;
import org.apache.jena.query.DatasetFactory;
import org.apache.jena.rdf.model.*;
import org.apache.jena.riot.RDFDataMgr;
import org.apache.jena.riot.RDFFormat;
import org.apache.jena.riot.RiotException;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.OutputStream;
import java.net.URI;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.stream.Stream;

/**
 * <p>A {@link CachedRDFStore} which uses an RDF named graph (a.k.a. quadstore) to store all information.</p>
 *
 * <p>This store is designed to enable queries across all RDF sources stored in it at once.</p>
 */
public class NamedGraphStore implements CachedRDFStore {

    private static final Logger log = LogManager.getLogger(NamedGraphStore.class);

    private final Dataset dataset = DatasetFactory.createTxnMem();
    private final Map<SolidRDFSource, SolidHttpMetadata> metadataCache = new ConcurrentHashMap<>();
    private final ConcurrentMap<URI, SolidRDFSource> sources = new ConcurrentHashMap<>();
    private final Set<SolidRDFSource> expiredSources = Collections.newSetFromMap(new ConcurrentHashMap<>());

    private final SolidContext context;

    /**
     * Creates a new {@code NamedGraphStore}.
     */
    public NamedGraphStore(SolidContext context) {
        this.context = context;
    }

    @Override
    public SolidContext getContext() {
        return context;
    }

    /**
     * Serializes the entire named graph using the given format into the given {@link OutputStream}.
     * @param format format with which to serialize the named graph
     * @param out {@link OutputStream} to which the serialization will be written
     * @throws SerializationException an error occurred while serializing the named graph
     */
    public void serialize(RDFFormat format, OutputStream out) throws SerializationException {
        log.trace("{}.serialize(format={}, out={})",  this, format, out);
        try {
            dataset.executeRead(() -> RDFDataMgr.write(out, dataset, format));
        } catch (RiotException e) {
            throw new SerializationException(e);
        }
    }

    @Override
    public void serialize(SolidRDFSource resource, RDFFormat format, OutputStream out) throws SolidFuseException {
        log.trace("{}.serialize(resource={} format={} out={})", this, resource.getIdentifier(), format, out);
        try {
            ModelFetchResponse response = fetchModel(resource);
            dataset.executeRead(() -> RDFDataMgr.write(out, response.model(), format));
        } catch (RiotException e) {
            throw new SerializationException(e);
        }
    }

    @Override
    public Instant getLastUpdated(SolidRDFSource resource) throws SolidFuseException {
        log.trace("{}.getLastUpdated(resource={})", this, resource);
        checkContains(resource);
        String identifier = resource.getIdentifier().toString();
        return dataset.calculateRead(() -> dataset.getDefaultModel().getGraph().find(
                                NodeFactory.createURI(identifier),
                                NodeFactory.createURI(Namespace.dcterms.getString("modified")),
                                null
                        )
                        .nextOptional()
                        .map(triple -> Instant.parse(triple.getObject().getLiteralLexicalForm())))
                .orElseThrow(() -> new IllegalStateException("No last updated found for identifier " + identifier));
    }

    @Override
    public boolean contains(SolidRDFSource resource) {
        log.trace("{}.contains(resource={})", this, resource);
        return sources.containsKey(resource.getIdentifier());
    }

    @Override
    public SolidHttpMetadata fetchHttpMetadata(SolidRDFSource resource) throws SolidFuseException {
        log.trace("{}.fetchHttpMetadata(resource={})", this, resource);
        checkContains(resource);
        if (hasExpired(resource)) {
            SolidHttpMetadata metadata = SolidHttpMetadata.parse(context.getClient().head(resource));
            metadataCache.put(resource, metadata);
            return metadata;
        }
        return Objects.requireNonNull(metadataCache.get(resource));
    }

    @Override
    public FetchResponse.Full fetch(SolidRDFSource resource) throws SolidFuseException {
        return CachedRDFStore.super.fetch(resource);
    }

    @Override
    public ModelFetchResponse fetchModel(SolidRDFSource resource) throws SolidFuseException {
        log.trace("{}.fetch(resource={})", this, resource);
        checkContains(resource);
        if (hasExpired(resource)) {
            SolidClient.Response<Model> response = context.getClient().getModel(resource);
            SolidHttpMetadata metadata = SolidHttpMetadata.parse(response.headers());
            update(resource, response.data(), metadata);
            expiredSources.remove(resource);
            return new ModelFetchResponse(response.data(), metadata);
        } else {
            Model model = dataset.calculateRead(() -> dataset.getNamedModel(resource.getIdentifier().toString()));
            SolidHttpMetadata metadata = metadataCache.get(resource);
            if (model != null && metadata != null) {
                return new ModelFetchResponse(model, metadata);
            } else {
                if (model != null) {
                    throw new IllegalStateException("Missing metadata for resource " + resource.getIdentifier());
                } else if (metadata != null) {
                    throw new IllegalStateException("Missing model for resource " + resource.getIdentifier());
                } else {
                    throw new IllegalStateException(
                            "Missing model and metadata for resource " + resource.getIdentifier());
                }
            }
        }
    }

    @Override
    public Model getCachedModel(SolidRDFSource resource) throws NoSuchEntityException {
        log.trace("{}.getCachedVersion(resource={})", this, resource);
        checkContains(resource);
        return dataset.getNamedModel(resource.getIdentifier().toString());
    }

    @Override
    public void register(SolidRDFSource resource) {
        log.trace("{}.register(resource={})", this, resource);
        if (!contains(resource)) {
            Model model = ModelFactory.createDefaultModel();
            dataset.addNamedModel(resource.getIdentifier().toString(), model);
            sources.put(resource.getIdentifier(), resource);
            markAsExpired(resource);
        }
    }

    @Override
    public void remove(SolidRDFSource resource) {
        log.trace("{}.remove(resource={})", this, resource);
        dataset.executeWrite(() -> {
            final String name = resource.getIdentifier().toString();
            dataset.removeNamedModel(name);
            dataset.getDefaultModel().removeAll(
                    ResourceFactory.createResource(name),
                    ResourceFactory.createProperty(Namespace.dcterms.getString("modified")),
                    null
            );
            sources.remove(resource.getIdentifier());
            expiredSources.remove(resource);
        });
    }

    /**
     * Finds triples in any of the resources in this store that match the provided pattern, and performs the provided
     * operation on them in a transaction.
     * @param subject subject pattern node
     * @param predicate predicate pattern node
     * @param object object pattern node
     * @param function operation to perform on matched triples
     * @return result from the operation
     * @param <RT> type of the operation's result
     * @throws SolidFuseException something went wrong while performing the query or operation
     */
    public <RT> RT findAndThen(Node subject,
                               Node predicate,
                               Node object,
                               FailableFunction<? super Stream<Triple>,
                                       ? extends RT,
                                       ? extends SolidFuseException> function) throws SolidFuseException {
        log.trace("{}.findAndThen(subject={}, predicate={}, object={}, function={})",
                this, subject, predicate, object, function);
        final Map<SolidRDFSource, ModelFetchResponse> needToUpdate = new HashMap<>();
        try {
            RT result = dataset.calculate(() -> {
                log.debug("Executing query [ {} {} {} ]",
                        subject == null ? "?" : subject,
                        predicate == null ? "?" : predicate,
                        object == null ? "?" : object);
                try (Stream<Triple> stream = dataset.asDatasetGraph().stream(Node.ANY, subject, predicate, object)
                        .flatMap(quad -> {
                            log.debug("Got {}", quad);
                            URI identifier = URI.create(quad.getGraph().getURI());
                            if (sources.containsKey(identifier)) {
                                final SolidRDFSource resource = sources.get(identifier);
                                if (hasExpired(resource)) {
                                    log.debug("{} expired; fetching again", identifier);
                                    final SolidClient.Response<Model> response;
                                    try {
                                        response = context.getClient().getModel(resource);
                                        needToUpdate.put(resource,
                                                new ModelFetchResponse(response.data(),
                                                        SolidHttpMetadata.parse(response.headers())));
                                    } catch (SolidFuseException e) {
                                        throw new WrapperRuntimeException(e);
                                    }
                                    return response.data().getGraph().stream(subject, predicate, object);
                                }
                            }
                            return Stream.of(quad.asTriple());
                        })) {
                    return function.apply(stream);
                } catch (SolidFuseException e) {
                    throw new WrapperRuntimeException(e);
                }
            });
            writeUpdates(needToUpdate);
            return result;
        } catch (WrapperRuntimeException e) {
            try {
                writeUpdates(needToUpdate);
            } catch (Exception e1) {
                log.error(e1.getMessage(), e1);
            }
            throw (SolidFuseException) e.unwrap();
        }
    }

    /**
     * Finds triples in any of the resources in this store that match the provided pattern and returns them in a list.
     * @param subject subject pattern node
     * @param predicate predicate pattern node
     * @param object object pattern node
     * @return list of matched triples
     * @throws SolidFuseException something went wrong while performing the query
     */
    public List<Triple> findAll(Node subject, Node predicate, Node object) throws SolidFuseException {
        log.trace("{}.findAll(subject={}, predicate={}, object={})", this, subject, predicate, object);
        return findAndThen(subject, predicate, object, Stream::toList);
    }

    /**
     * Finds a triple in any of the resources in this store that matches the provided pattern.
     * @param subject subject pattern node
     * @param predicate predicate pattern node
     * @param object object pattern node
     * @return a matching triple wrapped in an optional if a match was found, or empty if none matched
     * @throws SolidFuseException something went wrong while performing the query
     */
    public Optional<Triple> findAny(Node subject, Node predicate, Node object) throws SolidFuseException {
        log.trace("{}.findAny(subject={}, predicate={}, object={})", this, subject, predicate, object);
        return findAndThen(subject, predicate, object, Stream::findAny);
    }

    /**
     * Gets the given property of the provided resource based on metadata in this store.
     * @param resource subject resource for which to find the property
     * @param property URI for the property to find
     * @return value of the property if the information was found wrapped in an optional, or empty if not found
     * @throws SolidFuseException something went wrong while performing the query
     */
    public Optional<Node> getProperty(SolidResource resource, URI property) throws SolidFuseException {
        log.trace("{}.getProperty(resource={}, property={})", this, resource, property);
        return findAny(
                NodeFactory.createURI(resource.getIdentifier().toString()),
                NodeFactory.createURI(property.toString()),
                Node.ANY
        )
                .map(Triple::getObject);
    }

    @Override
    public boolean hasExpired(SolidRDFSource resource) {
        log.trace("{}.hasExpired(resource={})", this, resource);
        return expiredSources.contains(resource);
    }

    @Override
    public void markAsExpired(SolidRDFSource resource) {
        log.trace("{}.markAsExpired(resource={})", this, resource);
        expiredSources.add(resource);
    }

    private void checkContains(SolidRDFSource resource) throws NoSuchEntityException {
        if (!contains(resource)) {
            throw new NoSuchEntityException(this + " does not contain resource " + resource.getIdentifier());
        }
    }

    private void update(SolidRDFSource resource, Model model, SolidHttpMetadata metadata) throws NoSuchEntityException {
        log.trace("{}.update(resource={}, model={}, metadata={})", this, resource, model, metadata);
        checkContains(resource);
        if (contains(resource)) {
            dataset.executeWrite(() -> {
                final String name = resource.getIdentifier().toString();
                Resource subject = ResourceFactory.createResource(name);
                Property modified = ResourceFactory.createProperty(Namespace.dcterms.getString("modified"));
                dataset.replaceNamedModel(name, model);
                dataset.getDefaultModel().removeAll(
                        subject,
                        modified,
                        null
                );
                dataset.getDefaultModel().add(
                        subject,
                        modified,
                        Instant.now().toString(),
                        XSDDatatype.XSDdateTimeStamp
                );
                metadataCache.put(resource, metadata);
                expiredSources.remove(resource);
            });
        }
    }

    private void writeUpdates(Map<SolidRDFSource, ModelFetchResponse> needToUpdate) throws SolidFuseException {
        try {
            dataset.executeWrite(() -> needToUpdate.forEach((resource, response) -> {
                try {
                    update(resource, response.model(), response.metadata());
                } catch (NoSuchEntityException e) {
                    throw new WrapperRuntimeException(e);
                }
            }));
        } catch (WrapperRuntimeException e) {
            throw (SolidFuseException) e.unwrap();
        }
    }

}
