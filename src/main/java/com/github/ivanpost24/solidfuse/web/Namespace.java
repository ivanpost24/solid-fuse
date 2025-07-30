package com.github.ivanpost24.solidfuse.web;

import org.apache.jena.graph.Node;
import org.apache.jena.graph.NodeFactory;
import org.apache.jena.iri.IRI;
import org.apache.jena.iri.IRIFactory;

import java.net.URI;

/**
 * Utility class for namespaces used by this application.
 */
public final class Namespace {

    /**
     * The <a href=http://www.w3.org/2001/XMLSchema#>XML schema namespace</a>.
     */
    public static final Namespace xsd = new Namespace("http://www.w3.org/2001/XMLSchema#");

    /**
     * The <a href=http://www.w3.org/1999/02/22-rdf-syntax-ns#>RDF namespace</a>.
     */
    public static final Namespace rdf = new Namespace("http://www.w3.org/1999/02/22-rdf-syntax-ns#");

    /**
     * The <a href=http://www.w3.org/ns/ldp#>Linked Data Platform namespace</a>.
     */
    public static final Namespace ldp = new Namespace("http://www.w3.org/ns/ldp#");

    /**
     * The <a href=http://www.w3.org/ns/solid/terms#>Solid namespace</a>.
     */
    public static final Namespace solid = new Namespace("http://www.w3.org/ns/solid/terms#");

    /**
     * The <a href=http://www.w3.org/ns/pim/space#>Workspace Ontology namespace</a>.
     */
    public static final Namespace pim = new Namespace("http://www.w3.org/ns/pim/space#");

    /**
     * The <a href=http://www.w3.org/ns/auth/acl#>Access Control List namespace</a>.
     */
    public static final Namespace acl = new Namespace("http://www.w3.org/ns/auth/acl#");

    /**
     * The <a href=http://purl.org/dc/terms/>Dublin Core Metadata Terms namespace</a>.
     */
    public static final Namespace dcterms = new Namespace("http://purl.org/dc/terms/");

    /**
     * The <a href=http://www.w3.org/ns/posix/stat#>POSIX {@code struct stat} namespace</a>.
     */
    public static final Namespace stat = new Namespace("http://www.w3.org/ns/posix/stat#");

    /**
     * The <a href=https://www.w3.org/ns/activitystreams#>Activity Streams</a> namespace.
     */
    public static final Namespace as = new Namespace("http://www.w3.org/ns/activitystream#");

    /**
     * The <a href=https://www.w3.org/ns/solid/oidc#>Solid-OIDC</a> namespace.
     */
    public static final Namespace oidc = new Namespace("https://www.w3.org/ns/solid/oidc#");

    private final String namespace;

    /**
     * Create a new {@code Namespace}.
     * @param namespace the namespace prefix
     */
    public Namespace(String namespace) {
        this.namespace = namespace;
    }

    /**
     * Gets the IRI of the provided term in this namespace.
     * @param entity name of the term
     * @return an {@link IRI} of the provided term in this namespace
     */
    public IRI getIri(String entity) {
        return IRIFactory.iriImplementation().create(namespace + entity);
    }

    /**
     * Gets a Jena {@link Node} of the provided term in this namespace.
     * @param entity name of the term
     * @return a {@link Node} of the provided term in this namespace
     */
    public Node getNode(String entity) {
        return NodeFactory.createURI(namespace + entity);
    }

    /**
     * Gets the URI of the provided term in this namespace.
     * @param entity name of the term
     * @return a {@link URI} of the provided term in this namespace
     */
    public URI getUri(String entity) {
        return URI.create(namespace + entity);
    }

    /**
     * Gets an identifier string of the provided term in this namespace.
     * @param entity name of the term
     * @return an identifier string of the provided term in this namespace
     */
    public String getString(String entity) {
        return namespace + entity;
    }

}
