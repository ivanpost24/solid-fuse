package com.github.ivanpost24.solidfuse.model.resource;

import com.github.ivanpost24.solidfuse.exceptions.InvalidResourceException;
import com.github.ivanpost24.solidfuse.exceptions.SolidFuseException;
import com.github.ivanpost24.solidfuse.exceptions.WrapperRuntimeException;
import com.github.ivanpost24.solidfuse.model.SolidContext;
import com.github.ivanpost24.solidfuse.model.storage.RDFStore;
import com.github.ivanpost24.solidfuse.web.Namespace;
import io.mikael.urlbuilder.UrlBuilder;
import org.apache.jena.graph.NodeFactory;
import org.apache.jena.graph.Triple;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Represents a Solid container resource.
 */
public class SolidContainerResource extends SolidRDFSource {

    /**
     * Creates a new {@code SolidContainerResource}.
     * @param context a Solid context for this resource
     * @param identifier URI indicating this resource's location on the Internet
     * @param store an {@link RDFStore} which provides the data. If {@code null}, then use the current context's
     *              remote-only store.
     */
    public SolidContainerResource(SolidContext context, URI identifier, RDFStore store) {
        super(
                context,
                identifier.getPath().endsWith("/")
                        ? identifier
                        : UrlBuilder.fromUri(identifier).withPath(identifier.getPath() + "/").toUri(),
                store
        );
    }

    /**
     * Creates a new {@code SolidContainerResource} from the provided {@link SolidRDFSource}.
     * @param resource {@link SolidRDFSource} to reinterpret
     */
    public SolidContainerResource(SolidRDFSource resource) {
        super(resource.getContext(), resource.getIdentifier(), resource.getStore());
    }

    public Set<URI> getContentUris() throws SolidFuseException {
        try {
            return getModel().getGraph()
                    .stream(NodeFactory.createURI(getIdentifier().toString()),
                            Namespace.ldp.getNode("contains"),
                            null)
                    .map(Triple::getObject)
                    .map(node -> {
                        try {
                            if (!node.isURI()) {
                                throw new InvalidResourceException("Target of ldp:contains is not a URI: " + node);
                            }
                            final URI uri;
                            try {
                                uri = new URI(node.getURI());
                            } catch (URISyntaxException e) {
                                throw new InvalidResourceException("Invalid contained resource URI: " + node, e);
                            }
                            return uri;
                        } catch (SolidFuseException e) {
                            throw new WrapperRuntimeException(e);
                        }
                    })
                    .collect(Collectors.toUnmodifiableSet());
        } catch (WrapperRuntimeException e) {
            throw (SolidFuseException) e.unwrap();
        }
    }

}
