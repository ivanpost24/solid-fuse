package com.github.ivanpost24.solidfuse.solid;

import com.github.ivanpost24.solidfuse.web.Namespace;
import com.inrupt.client.Headers;
import com.inrupt.rdf.wrapping.commons.ValueMappings;
import com.inrupt.rdf.wrapping.commons.WrapperIRI;
import org.apache.commons.rdf.api.*;

import java.net.URI;
import java.time.Instant;
import java.util.Optional;

/**
 * A {@code SolidModelDescriptionResource} represents a Solid description resource.
 *
 * @see <a href="https://solidproject.org/TR/protocol#auxiliary-resources-description-resource">
 *     The Solid Protocol, §4.3.2: Description Resource</a>
 */
public class SolidModelDescriptionResource extends SolidModelRDFSource {

    /**
     * Creates a new {@code SolidModelDescriptionResource} from the provided URI, dataset, and headers.
     * @param identifier URI of the referenced resource
     * @param dataset dataset containing corresponding container resource data
     * @param headers HTTP headers returned from a HEAD or GET request on the URI
     */
    public SolidModelDescriptionResource(URI identifier, Dataset dataset, Headers headers) {
        super(identifier, dataset, headers);
    }

    /**
     * Creates a new {@code SolidModelDescriptionResource} from the provided URI.
     * @param identifier URI of the referenced description resource
     */
    public SolidModelDescriptionResource(URI identifier) {
        this(identifier, null, null);
    }

    /**
     * Get a description of the provided Solid resource from data in this description resource.
     * @param resource a {@link SolidModelResource}
     * @return a {@link SolidModelDescription} describing the provided resource
     */
    public SolidModelDescription getDescriptionForResource(SolidModelResource resource) {
        return new SolidModelDescription(
                resource,
                new Node(rdf.createIRI(resource.getIdentifier().toString()), getGraph()));
    }

    @Override
    public Optional<URI> getDescriptionUri() {
        return Optional.empty();
    }

    @Override
    public Optional<SolidModelDescription> getDescription() {
        return Optional.empty();
    }

    @Override
    public void assignDescription(SolidModelDescriptionResource description) {

    }

    /**
     * An RDF node for a resource described by this description resource.
     */
    class Node extends WrapperIRI {

        private static final IRI RDF_TYPE = Namespace.rdf.getIri("type");
        private static final IRI POSIX_ATIME = Namespace.stat.getIri("atime");
        private static final IRI POSIX_CTIME = Namespace.stat.getIri("ctime");
        private static final IRI POSIX_MTIME = Namespace.stat.getIri("mtime");
        private static final IRI POSIX_SIZE = Namespace.stat.getIri("size");
        private static final IRI DCTERMS_MODIFIED = Namespace.dcterms.getIri("modified");

        private Node(RDFTerm original, Graph graph) {
            super(original, graph);
        }

        public SolidModelDescriptionResource getResource() {
            return SolidModelDescriptionResource.this;
        }

        public Optional<URI> getRdfType() {
            return Optional.ofNullable(anyOrNull(RDF_TYPE, ValueMappings::iriAsUri));
        }

        public Optional<Integer> getSize() {
            return Optional.ofNullable(anyOrNull(POSIX_SIZE, ValueMappings::literalAsIntegerOrNull));
        }

        public Optional<Instant> getLastAccessTime() {
            Integer result = anyOrNull(POSIX_ATIME, ValueMappings::literalAsIntegerOrNull);
            if (result == null) {
                return Optional.empty();
            }
            return Optional.of(Instant.ofEpochSecond(result));
        }

        public Optional<Instant> getCreationTime() {
            Integer result = anyOrNull(POSIX_CTIME, ValueMappings::literalAsIntegerOrNull);
            if (result == null) {
                return Optional.empty();
            }
            return Optional.of(Instant.ofEpochSecond(result));
        }

        public Optional<Instant> getLastModifiedTime() {
            Integer result = anyOrNull(POSIX_MTIME, ValueMappings::literalAsIntegerOrNull);
            if (result == null) {
                Instant lastModifiedTime = anyOrNull(DCTERMS_MODIFIED, ValueMappings::literalAsInstant);
                if (lastModifiedTime == null) {
                    return Optional.empty();
                }
                return Optional.of(lastModifiedTime);
            }
            return Optional.of(Instant.ofEpochSecond(result));
        }

    }
}
