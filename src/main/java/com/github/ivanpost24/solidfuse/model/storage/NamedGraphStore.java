package com.github.ivanpost24.solidfuse.model.storage;

import com.github.ivanpost24.solidfuse.client.SolidClient;
import com.github.ivanpost24.solidfuse.exceptions.SerializationException;
import com.github.ivanpost24.solidfuse.exceptions.SolidFuseException;
import com.github.ivanpost24.solidfuse.exceptions.WrapperRuntimeException;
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

    private final SolidClient client;

    /**
     * Creates a new {@code NamedGraphStore}.
     * @param client a Solid client, which will be used to fetch resources
     */
    public NamedGraphStore(SolidClient client) {
        this.client = client;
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
    public boolean serialize(SolidRDFSource resource, RDFFormat format, OutputStream out) throws SolidFuseException {
        log.trace("{}.serialize(resource={} format={} out={})", this, resource.getIdentifier(), format, out);
        try {
            return fetch(resource).map(response -> {
                dataset.executeRead(() -> RDFDataMgr.write(out, response.model(), format));
                return true;
            }).orElse(false);
        } catch (RiotException e) {
            throw new SerializationException(e);
        }
    }

    @Override
    public Optional<Instant> getLastUpdated(SolidRDFSource resource) {
        log.trace("{}.getLastUpdated(resource={})", this, resource);
        return getLastUpdated(resource.getIdentifier().toString());
    }

    private Optional<Instant> getLastUpdated(String identifier) {
        log.trace("{}.getLastUpdated(identifier={})", this, identifier);
        return dataset.calculateRead(() -> dataset.getDefaultModel().getGraph().find(
                        NodeFactory.createURI(identifier),
                        NodeFactory.createURI(Namespace.dcterms.getString("modified")),
                        null
                )
                .nextOptional()
                .map(triple -> Instant.parse(triple.getObject().getLiteralLexicalForm())));
    }

    @Override
    public boolean contains(SolidRDFSource resource) {
        log.trace("{}.contains(resource={})", this, resource);
        return sources.containsKey(resource.getIdentifier());
    }

    @Override
    public Optional<SolidHttpMetadata> fetchHttpMetadata(SolidRDFSource resource) throws SolidFuseException {
        log.trace("{}.fetchHttpMetadata(resource={})", this, resource);
        if (!contains(resource)) {
            return Optional.empty();
        }
        if (hasExpired(resource)) {
            SolidHttpMetadata metadata = SolidHttpMetadata.parse(client.head(resource));
            metadataCache.put(resource, metadata);
            return Optional.of(metadata);
        }
        return Optional.ofNullable(metadataCache.get(resource));
    }

    @Override
    public Optional<RDFStore.FetchResponse> fetch(SolidRDFSource resource) throws SolidFuseException {
        log.trace("{}.fetch(resource={})", this, resource);
        if (!contains(resource)) {
            return Optional.empty();
        }
        if (hasExpired(resource)) {
            SolidClient.Response<Model> response = client.get(resource);
            SolidHttpMetadata metadata = SolidHttpMetadata.parse(response.headers());
            update(resource, response.data(), metadata);
            expiredSources.remove(resource);
            return Optional.of(new FetchResponse(response.data(), metadata));
        } else {
            Model model = dataset.calculateRead(() -> dataset.getNamedModel(resource.getIdentifier().toString()));
            SolidHttpMetadata metadata = metadataCache.get(resource);
            if (model != null && metadata != null) {
                return Optional.of(new FetchResponse(model, metadata));
            } else {
                return Optional.empty();
            }
        }
    }

    @Override
    public Optional<Model> getCachedVersion(SolidRDFSource resource) {
        log.trace("{}.getCachedVersion(resource={})", this, resource);
        return Optional.ofNullable(dataset.getNamedModel(resource.getIdentifier().toString()));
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
        final Map<SolidRDFSource, RDFStore.FetchResponse> needToUpdate = new HashMap<>();
        try {
            return dataset.calculate(() -> {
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
                                        response = client.get(resource);
                                        needToUpdate.put(resource,
                                                new FetchResponse(response.data(),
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
        } catch (WrapperRuntimeException e) {
            throw (SolidFuseException) e.unwrap();
        } finally {
            dataset.executeWrite(() -> needToUpdate.forEach((resource, response) ->
                    update(resource, response.model(), response.metadata())));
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
     * @throws SolidFuseException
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

    private void update(SolidRDFSource resource, Model model, SolidHttpMetadata metadata) {
        log.trace("{}.update(resource={}, model={}, metadata={})", this, resource, model, metadata);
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

}
