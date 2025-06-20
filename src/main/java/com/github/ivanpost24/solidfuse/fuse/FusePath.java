package com.github.ivanpost24.solidfuse.fuse;

import com.github.ivanpost24.solidfuse.exceptions.InvalidPathException;
import com.github.ivanpost24.solidfuse.exceptions.RelativePathException;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.net.URI;
import java.util.*;

/**
 * <p>A {@code FusePath} represents an absolute path to a FUSE entity.</p>
 *
 * <p>FUSE paths are largely identical to POSIX paths with a few exceptions. Paths cannot be relative, which means
 * they must start with a slash. Paths corresponding to containers/directories always end with a trailing slash. All
 * paths are normalized; any dot or dot-dot elements are resolved automatically.</p>
 */
public final class FusePath {

    private static final Logger logger = LogManager.getLogger(FusePath.class);

    private final String[] components;
    private final boolean isContainer;

    /**
     * Creates a new {@code FusePath} from a string.
     * @param path path to a FUSE entity represented as a string
     * @throws InvalidPathException The provided string does not represent a valid path.
     * @throws RelativePathException The provided string is for a relative path.
     */
    public FusePath(String path) throws InvalidPathException, RelativePathException {
        logger.trace("FusePath constructor (path={})", path);
        Objects.requireNonNull(path);
        if (!path.startsWith("/")) {
            throw new RelativePathException(path);
        }

        List<String> componentList;
        if (path.endsWith("/")) {
            if (path.equals("/")) {
                componentList = new ArrayList<>();
            } else {
                componentList = new ArrayList<>(Arrays.asList(path.substring(1, path.length() - 1).split("/")));
            }
            this.isContainer = true;
        } else {
            componentList = new ArrayList<>(Arrays.asList(path.substring(1).split("/")));
            this.isContainer = false;
        }

        String current;
        for (ListIterator<String> it = componentList.listIterator(); it.hasNext();) {
            current = it.next();
            if (".".equals(current)) {
                it.remove();
            } else if ("..".equals(current)) {
                it.remove();
                if (!it.hasPrevious()) {
                    throw new InvalidPathException(path + " is not inside the root directory");
                }
                it.previous();
                it.remove();
            }
        }

        this.components = componentList.toArray(new String[0]);
        logger.trace("exiting FusePath constructor, constructed {}", this);
    }

    /**
     * Creates a new {@code FusePath} from the path component of a URI.
     * @param uri URI with a path component. If the URI is not normalized, normalization will be performed
     *            automatically.
     * @throws InvalidPathException The provided URI does not have a valid path component (usually due to dot-dot
     *                              path components which cause the path refer to an entity which is not a child of the
     *                              root).
     * @throws RelativePathException The provided URI has a relative path.
     */
    public FusePath(URI uri) throws InvalidPathException, RelativePathException {
        this(uri.normalize().getPath());
    }

    /**
     * Returns {@code true} if this path refers to a container (has a trailing slash).
     * @return {@code true} if this path refers to a container, {@code false} otherwise
     */
    public boolean isContainer() {
        return isContainer;
    }

    /**
     * Returns {@code true} if this path refers to the root ({@code /}).
     * @return {@code true} if this path refers to the root, {@code false} otherwise.
     */
    public boolean isRoot() {
        return components.length == 0;
    }

    /**
     * <p>Gets the name component of the path.</p>
     *
     * <p>If the path refers to a container/directory, the name will have a trailing slash.</p>
     *
     * <p>
     * Example:
     * {@snippet :
     * FusePath path = new FusePath("/path/to/file.txt");
     * assert path.getName().equals("file.txt");
     * path = new FusePath("/path/to/container/");
     * assert path.getName().equals("container/");
     * }
     * </p>
     *
     * @return name component of the path
     *
     */
    public String getName() {
        return components[components.length - 1] + (isContainer ? "/" : "");
    }

    /**
     * <p>Gets the stem component of the path.</p>
     *
     * <p>
     * Example:
     * {@snippet :
     * FusePath path = new FusePath("/path/to/file.txt");
     * assert path.getStem().equals("file");
     * FusePath path = new FusePath("/path/to/archive.tar.gz");
     * assert path.getStem().equals("archive.tar");
     * path = new FusePath("/path/to/container/");
     * assert path.getStem().equals("container");
     * }
     *
     * @return stem component of the path
     */
    public String getStem() {
        String[] parts = getName().split("\\.");
        return String.join(".", Arrays.copyOf(parts, parts.length - 1));
    }

    /**
     * <p>Gets the suffix component of the path.</p>
     *
     * <p>The dot is included as the first character of the suffix, and the trailing slash is not included if the
     * path refers to a container. If the path has no suffix or the suffix is empty, an empty string is returned.</p>
     *
     * <p>
     * Example:
     * {@snippet :
     * FusePath path = new FusePath("/path/to/file.txt");
     * assert path.getSuffix().equals(".txt");
     * FusePath path = new FusePath("/path/to/archive.tar.gz");
     * assert path.getSuffix().equals(".gz");
     * path = new FusePath("/path/to/container/");
     * assert path.getSuffix().isEmpty();
     * }
     *
     * @return suffix component of the path if it exists, otherwise an empty string
     */
    public String getSuffix() {
        String[] parts = getName().split("\\.");
        if (parts.length > 1 && !parts[parts.length - 1].isEmpty()) {
            return "." + parts[parts.length - 1];
        } else {
            return "";
        }
    }

    /**
     * <p>Gets the path of the parent container to the path referred to by this entity.</p>
     *
     * <p>The parent of the root is itself.</p>
     *
     * @return path of the parent container to the path referred to by this entity
     */
    public FusePath getParent() {
        if (isRoot()) {
            return this;
        }
        return new FusePath(true, Arrays.copyOf(components, components.length - 1));
    }

    /**
     * <p>Returns a new {@code FusePath} object which is the same as this path except the name is replaced with the
     * provided name.</p>
     *
     * <p>If the original path refers to a container, the new path will also refer to a container.</p>
     *
     * <p>The name must not contain slashes. If the name is dot or dot-dot, the path will automatically be
     * normalized to remove it.</p>
     * @param name new name
     * @return same path but with the new name
     */
    public FusePath withName(String name) {
        Objects.requireNonNull(name);
        if (".".equals(name)) {
            return this.getParent();
        } else if ("..".equals(name)) {
            return this.getParent().getParent();
        }
        if (name.contains("/")) {
            throw new IllegalArgumentException("name cannot contain a slash");
        }
        String[] newComponents = Arrays.copyOf(components, components.length);
        newComponents[newComponents.length - 1] = name;
        return new FusePath(isContainer, newComponents);
    }

    /**
     * <p>Returns a new {@code FusePath} object which is the same as this path except the stem is replaced with the
     * provided stem.</p>
     *
     * <p>The stem must not contain slashes.</p>
     * @param stem new stem
     * @return same path but with the new stem
     */
    public FusePath withStem(String stem) {
        if (stem == null) {
            stem = "";
        }
        String[] newComponents = Arrays.copyOf(components, components.length);
        newComponents[newComponents.length - 1] = stem + getSuffix();
        return new FusePath(isContainer, newComponents);
    }
    /**
     * <p>Returns a new {@code FusePath} object which is the same as this path except the suffix is replaced with the
     * provided suffix.</p>
     *
     * <p>The suffix must not contain slashes.</p>
     * @param suffix new suffix
     * @return same path but with the new suffix
     */
    public FusePath withSuffix(String suffix) {
        if (suffix == null || !(suffix.isEmpty() || suffix.startsWith("."))) {
            suffix = "." + suffix;
        }
        String[] newComponents = Arrays.copyOf(components, components.length);
        newComponents[newComponents.length - 1] = getStem() + suffix;
        return new FusePath(isContainer, newComponents);
    }

    /**
     * <p>Returns a {@code FusePath} object which is the same as this path except the path represents a container
     * (i.e., the path has a trailing slash).</p>
     *
     * <p>If this path already refers to a container, {@code this} is returned instead of a new path object.</p>
     *
     * @return same path but it represents a container
     */
    public FusePath asContainer() {
        if (isContainer) {
            return this;
        }
        return  new FusePath(true, components);
    }

    /**
     * <p>Returns a {@code FusePath} object which is the same as this path except the path represents non-container
     * entity (i.e., the path does not have a trailing slash).</p>
     *
     * <p>If this path already refers to a non-container entity, {@code this} is returned instead of a new path
     * object.</p>
     *
     * @return same path but it represents a non-container entity
     * @throws InvalidPathException The path is the root, which cannot be converted into a non-container path.
     */
    public FusePath asNonContainer() throws InvalidPathException {
        if (!isContainer) {
            return this;
        }
        if (isRoot()) {
            throw new InvalidPathException("Root container path / cannot be converted into a non-container path");
        }
        return new FusePath(false, components);
    }

    /**
     * <p>Returns a new {@code FusePath} object with the relative path represented by {@code subpath} appended to the
     * end of this path.</p>
     *
     * <p>The provided path must be a valid relative path.</p>
     *
     * @param subpath string containing a relative a path
     * @return new {@code FusePath} object with {@code subpath} appended.
     */
    public FusePath subpath(String subpath) throws InvalidPathException {
        if (!isContainer) {
            throw new IllegalStateException("Cannot create subpath of a non-container path");
        }
        if (subpath.startsWith("/")) {
            throw new IllegalArgumentException("subpath cannot start with a slash");
        }

        List<String> newComponentList = new ArrayList<>(Arrays.asList(components));
        boolean newIsContainer;
        if (subpath.endsWith("/")) {
            newComponentList.addAll(Arrays.asList(subpath.substring(0, subpath.length() - 1).split("/")));
            newIsContainer = true;
        } else {
            newComponentList.addAll(Arrays.asList(subpath.split("/")));
            newIsContainer = false;
        }

        String current;
        for (ListIterator<String> it = newComponentList.listIterator(components.length); it.hasNext();) {
            current = it.next();
            if (".".equals(current)) {
                it.remove();
            } else if ("..".equals(current)) {
                it.remove();
                if (!it.hasPrevious()) {
                    throw new InvalidPathException(this + subpath + " is not inside the root directory");
                }
                it.previous();
                it.remove();
            }
        }

        return new FusePath(newIsContainer, newComponentList.toArray(new String[0]));
    }

    /**
     * Returns a {@link URI} whose path component is this path.
     * @return an equivalent {@link URI} representing the path
     */
    public URI asUri() {
        return URI.create(toString());
    }

    @Override
    public String toString() {
        if (isRoot()) {
            return "/";
        }
        return "/" + String.join("/", components) + (isContainer ? "/" : "");
    }

    @Override
    public boolean equals(Object o) {
        if (!(o instanceof FusePath fusePath)) return false;
        return isContainer == fusePath.isContainer && Objects.deepEquals(components, fusePath.components);
    }

    @Override
    public int hashCode() {
        return Objects.hash(isContainer, Arrays.deepHashCode(components));
    }

    private FusePath(boolean isContainer, String... components) {
        logger.trace("FusePath constructor (isContainer={}, components={})",
                isContainer, Arrays.toString(components));
        this.components = components;
        this.isContainer = isContainer;
    }

}
