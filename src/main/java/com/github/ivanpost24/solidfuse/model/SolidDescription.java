package com.github.ivanpost24.solidfuse.model;

import com.github.ivanpost24.solidfuse.exceptions.SolidFuseException;
import com.github.ivanpost24.solidfuse.exceptions.WrapperRuntimeException;
import com.github.ivanpost24.solidfuse.model.resource.SolidResource;
import com.github.ivanpost24.solidfuse.web.Namespace;
import org.apache.jena.graph.Node;

import java.net.URI;
import java.net.URISyntaxException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.stream.LongStream;
import java.util.stream.Stream;

/**
 * A {@code SolidFuseDescription} stores a description of a Solid resource.
 */
public class SolidDescription {

    private final SolidMetadataStore store;
    private final SolidResource subject;

    public SolidDescription(SolidMetadataStore store, SolidResource subject) {
        this.store = store;
        this.subject = subject;
    }

    /**
     * Gets the subject of this description.
     * @return subject as a {@link SolidResource}
     */
    public SolidResource getSubject() {
        return subject;
    }

    /**
     * Gets the type of the described resource, if present in the description, as a URI.
     * @return a URI for the type of the described resource wrapped in an {@link Optional}, or {@link Optional#empty()}
     *         if not found
     */
    public Optional<URI> getRdfType() throws SolidFuseException {
        return getProperty(Namespace.rdf.getUri("type"))
                .filter(Node::isURI)
                .flatMap(node -> {
                    try {
                        return Stream.of(new URI(node.getURI()));
                    } catch (URISyntaxException e) {
                        return Stream.empty();
                    }
                })
                .findFirst();
    }

    /**
     * Gets the size of the described resource, if present in the description, in bytes.
     * @return size of the described resource in bytes wrapped in an {@link Optional}, or {@link Optional#empty()} if
     *         not found
     */
    public OptionalLong getSize() throws SolidFuseException {
        OptionalLong result = getProperty(Namespace.stat.getUri("size"))
                .filter(Node::isLiteral)
                .filter(node -> node.getLiteralDatatypeURI().equals(Namespace.xsd.getString("integer")))
                .flatMapToLong(node -> {
                    try {
                        return LongStream.of(Long.parseUnsignedLong(node.getLiteralLexicalForm()));
                    } catch (NumberFormatException e) {
                        return LongStream.empty();
                    }
                })
                .findFirst();
        if (result.isEmpty()) {
            return subject.fetchHttpMetadata().getContentLength();
        }
        return result;
    }

    /**
     * Gets the time the described resource was last accessed, if present in the description.
     * @return an {@link Instant} representing the time the described resource was last accessed wrapped in an
     *         {@link Optional}, or {@link Optional#empty()} if not found
     */
    public Optional<Instant> getLastAccessTime() throws SolidFuseException {
        return getProperty(Namespace.stat.getUri("atime"))
                .filter(Node::isLiteral)
                .filter(node ->
                        node.getLiteralDatatypeURI().equals(Namespace.xsd.getString("integer")))
                .flatMap(node -> {
                    try {
                        return Stream.of(Instant.ofEpochSecond(
                                Long.parseUnsignedLong(node.getLiteralLexicalForm())));
                    } catch (NumberFormatException e) {
                        return Stream.empty();
                    }
                })
                .findFirst();
    }

    /**
     * Gets the time the described resource was created, if present in the description.
     * @return an {@link Instant} representing the time the described resource was created wrapped in an
     *         {@link Optional}, or {@link Optional#empty()} if not found
     */
    public Optional<Instant> getCreationTime() throws SolidFuseException {
        return getProperty(Namespace.stat.getUri("ctime"))
                .filter(Node::isLiteral)
                .filter(node ->
                        node.getLiteralDatatypeURI().equals(Namespace.xsd.getString("integer")))
                .flatMap(node -> {
                    try {
                        return Stream.of(Instant.ofEpochSecond(
                                Long.parseUnsignedLong(node.getLiteralLexicalForm())));
                    } catch (NumberFormatException e) {
                        return Stream.empty();
                    }
                })
                .findFirst();
    }

    /**
     * Gets the time the described resource was last modified, if present in the description.
     * @return an {@link Instant} representing the time the described resource was last modified wrapped in an
     *         {@link Optional}, or {@link Optional#empty()} if not found
     */
    public Optional<Instant> getLastModifiedTime() throws SolidFuseException {
        try {
            return getProperty(Namespace.stat.getUri("mtime"))
                    .filter(Node::isLiteral)
                    .filter(node ->
                            node.getLiteralDatatypeURI().equals(Namespace.xsd.getString("integer")))
                    .flatMap(node -> {
                        try {
                            return Stream.of(Instant.ofEpochSecond(
                                    Long.parseUnsignedLong(node.getLiteralLexicalForm())));
                        } catch (NumberFormatException e) {
                            return Stream.empty();
                        }
                    })
                    .findFirst()
                    .or(() -> {
                        try {
                            return getProperty(Namespace.dcterms.getUri("modified"))
                                    .filter(Node::isLiteral)
                                    .filter(node ->
                                            node.getLiteralDatatypeURI().equals(Namespace.xsd.getString("dateTime"))
                                                    || node.getLiteralDatatypeURI().equals(Namespace.xsd.getString("dateTimeStamp"))
                                                    || node.getLiteralDatatypeURI().equals(Namespace.xsd.getString("date")))
                                    .flatMap(node -> {
                                        try {
                                            if (node.getLiteralDatatypeURI().equals(Namespace.xsd.getString("date"))) {
                                                return Stream.of(DateTimeFormatter.ISO_LOCAL_DATE.parse(
                                                        node.getLiteralLexicalForm(), LocalDate::from)
                                                        .atStartOfDay(ZoneId.systemDefault())
                                                        .toInstant());
                                            }
                                            return Stream.of(Instant.parse(node.getLiteralLexicalForm()));
                                        } catch (DateTimeParseException e) {
                                            return Stream.empty();
                                        }
                                    })
                                    .findFirst();
                        } catch (SolidFuseException e) {
                            throw new WrapperRuntimeException(e);
                        }
                    });
        } catch (WrapperRuntimeException e) {
            throw (SolidFuseException) e.unwrap();
        }
    }

    private Stream<Node> getProperty(URI property) throws SolidFuseException {
        return store.getProperty(subject, property).stream();
    }

}
