package com.github.ivanpost24.solidfuse.fuse;

import com.github.ivanpost24.solidfuse.exceptions.*;
import com.github.ivanpost24.solidfuse.model.SolidContext;
import com.github.ivanpost24.solidfuse.model.resource.SolidResource;
import io.mikael.urlbuilder.UrlBuilder;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.net.URI;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * A class which keeps track of paths to Solid resources in the FUSE filesystem.
 */
public class SolidFuseResourceRegistry {

    private static final Logger log = LogManager.getLogger(SolidFuseResourceRegistry.class);
    private final URI remoteRoot;
    private final SolidContext context;

    private final Map<FusePath, SolidResource> resources = new ConcurrentHashMap<>();
    private final Set<FusePath> knownInvalidPaths = new HashSet<>();

    /**
     * Creates a new SolidFuseResourceRegistry
     * @param root URI which is the remote mount point
     * @param context a Solid context in which this registry will create resources
     */
    public SolidFuseResourceRegistry(URI root, SolidContext context) {
        this.remoteRoot = root;
        this.context = context;
    }

    /**
     * Get the Solid resource at the given path.
     * @param path {@code FusePath} to the resource
     * @return a {@code SolidResource}
     * @throws SolidFuseException if something goes wrong while fetching the resource
     */
    public SolidResource get(FusePath path) throws SolidFuseException {
        if (knownInvalidPaths.contains(path)) {
            throw new NoSuchEntityException("path " + path + " is known to not exist");
        }
        final Optional<SolidResource> localResource = getLocal(path);
        if (localResource.isPresent()) {
            return localResource.get();
        } else {
            if (!path.isRoot()) {
                get(path.getParent()).updateIfNecessary();
            }
            URI identifier = remoteRoot.resolve(URI.create("/").relativize(path.asUri()));
            SolidResource resource;
            try {
                try {
                    resource = context.createResource(identifier);
                } catch (SolidFuseException e) {
                    identifier = UrlBuilder.fromUri(identifier).withPath(identifier.getPath() + "/").toUri();
                    resource = context.createResource(identifier);
                }
            } catch (NoSuchEntityException | PermissionDeniedException e) {
                log.debug("Path {} determined to not exist", path);
                knownInvalidPaths.add(path);
                throw e;
            }
            register(path, resource);
            return resource;
        }
//        if (localResource.isEmpty()) {
//            if (!resources.containsKey(FusePath.ROOT)) {
//                register(FusePath.ROOT, context.createResource(remoteRoot));
//                if (path.isRoot()) {
//                    return resources.get(FusePath.ROOT);
//                }
//            }
//            final Queue<FusePath> searchPaths = new LinkedList<>();
//            searchPaths.add(path);
//            do {
//                searchPaths.add(searchPaths.peek().getParent());
//            } while (!searchPaths.peek().isRoot() && !resources.containsKey(searchPaths.peek()));
//            while (searchPaths.size() > 1) {
//                FusePath searchPath = searchPaths.poll();
//                SolidResource parentErased = resources.get(searchPath);
//                if (parentErased instanceof SolidContainerResource parent) {
//                    final FusePath childPath = Objects.requireNonNull(searchPaths.peek());
//                    URI childUri = parent.getContentUris().stream()
//                            .filter(uri -> {
//                                String[] components = uri.getPath().split("/");
//                                return components[components.length - 1].equals(childPath.getName());
//                            })
//                            .findAny()
//                            .orElseThrow(() -> new NoSuchEntityException(searchPaths.peek()));
//                    register(childPath, context.createResource(childUri));
//                } else {
//                    throw new NotAContainerException(searchPath);
//                }
//            }
//            return Objects.requireNonNull(resources.get(path));
//        } else {
//            return localResource.get();
//        }
    }

    /**
     * Gets the local path for the given remote URI.
     * @param uri uri to calculate the path of
     * @return a {@code FusePath}
     * @throws InvalidPathException the given URI is not under the remote root (this is a requirement for Solid
     *                              resources)
     */
    public FusePath uriToPath(URI uri) throws InvalidPathException {
        final URI pathUri = URI.create("/").resolve(remoteRoot.relativize(uri));
        if (pathUri.equals(uri)) {
            throw new InvalidPathException(String.format("URI %s is not under the root %s", uri, remoteRoot));
        }
        try {
            return new FusePath(pathUri.getPath());
        } catch (RelativePathException | InvalidPathException e) {
            throw new RuntimeException(e);
        }
    }

    private void register(FusePath path, SolidResource resource) {
        log.debug("Registering resource {} for path {}", resource, path);
        resources.put(path, resource);
    }

    private void unregister(FusePath path) {
        resources.remove(path);
    }

    /**
     * Get a resource that already exists in the registry which exists at the given path.
     * @param path path to the resource
     * @return a {@code SolidResource} wrapped in an optional
     */
    public Optional<SolidResource> getLocal(FusePath path) {
        return Optional.ofNullable(resources.get(path));
    }

}
