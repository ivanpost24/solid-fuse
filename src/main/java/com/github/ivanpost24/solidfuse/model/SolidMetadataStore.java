package com.github.ivanpost24.solidfuse.model;

import com.github.ivanpost24.solidfuse.exceptions.SolidFuseException;
import com.github.ivanpost24.solidfuse.model.resource.SolidContainerResource;
import com.github.ivanpost24.solidfuse.model.resource.SolidRDFSource;
import com.github.ivanpost24.solidfuse.model.resource.SolidResource;
import com.github.ivanpost24.solidfuse.model.storage.NamedGraphStore;
import org.apache.commons.lang3.function.FailableFunction;
import org.apache.jena.graph.Node;
import org.apache.jena.graph.Triple;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.net.URI;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

public class SolidMetadataStore {

    private static final Logger log = LogManager.getLogger(SolidMetadataStore.class);
    private final NamedGraphStore containerResources;
    private final NamedGraphStore descriptionResources;

    public SolidMetadataStore(SolidContext context) {
        this.containerResources = new NamedGraphStore(context);
        this.descriptionResources = new NamedGraphStore(context);
    }

    public NamedGraphStore getContainerStore() {
        return containerResources;
    }

    public NamedGraphStore getDescriptionStore() {
        return descriptionResources;
    }

    public void remove(SolidContainerResource resource) {
        containerResources.remove(resource);
    }

    public void remove(SolidRDFSource resource) {
        if (resource instanceof SolidContainerResource container) {
            remove(container);
        }
        descriptionResources.remove(resource);
    }

    public <RT> RT findAndThen(Node subject,
                               Node predicate,
                               Node object,
                               FailableFunction<? super Stream<Triple>, ? extends RT, ? extends SolidFuseException> function) throws SolidFuseException {
        return containerResources.findAndThen(subject, predicate, object, containerTriples ->
                descriptionResources.findAndThen(subject, predicate, object, descriptionTriples ->
                        function.apply(Stream.concat(containerTriples, descriptionTriples))));
    }

    public List<Triple> findAll(Node subject, Node predicate, Node object) throws SolidFuseException {
        List<Triple> result = containerResources.findAll(subject, predicate, object);
        result.addAll(descriptionResources.findAll(subject, predicate, object));
        return result;
    }

    public Optional<Triple> findAny(Node subject, Node predicate, Node object) throws SolidFuseException {
        Optional<Triple> result = containerResources.findAny(subject, predicate, object);
        if (result.isEmpty()) {
            return descriptionResources.findAny(subject, predicate, object);
        } else {
            return result;
        }
    }

    public Optional<Node> getProperty(SolidResource resource, URI property) throws SolidFuseException {
        Optional<Node> result = containerResources.getProperty(resource, property);
        if (result.isEmpty()) {
            return descriptionResources.getProperty(resource, property);
        } else {
            return result;
        }
    }

    public SolidDescription getDescription(SolidResource resource) {
        return new SolidDescription(this, resource);
    }

}
