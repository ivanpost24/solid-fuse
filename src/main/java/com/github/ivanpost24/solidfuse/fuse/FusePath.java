package com.github.ivanpost24.solidfuse.fuse;

import com.github.ivanpost24.solidfuse.exceptions.InvalidPathException;
import com.github.ivanpost24.solidfuse.exceptions.RelativePathException;

import java.net.URI;
import java.util.*;

/**
 * <p>A {@code FusePath} represents an absolute path to a FUSE entity.</p>
 *
 * <p>FUSE paths are identical to absolute POSIX paths. All paths are normalized; any dot or dot-dot elements are
 * resolved automatically. The paths will never end in a trailing slash except for the root.</p>
 */
public final class FusePath {

    /**
     * The root path ({@code /}).
     */
    public static final FusePath ROOT = new FusePath();

    private final String[] components;

    /**
     * Creates a new {@code FusePath} from a string.
     * @param path path to a FUSE entity represented as a string
     * @throws InvalidPathException The provided string does not represent a valid path.
     * @throws RelativePathException The provided string is for a relative path.
     */
    public FusePath(String path) throws InvalidPathException, RelativePathException {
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
        } else {
            componentList = new ArrayList<>(Arrays.asList(path.substring(1).split("/")));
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
     * Creates a new {@code FusePath} from an array of components.
     * @param components components of the uri
     */
    public FusePath(String... components) {
        this.components = components;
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
     * <p>The name will never have a trailing slash.</p>
     *
     * <p>
     * Example:
     * {@snippet :
     * FusePath path = new FusePath("/path/to/file.txt");
     * assert path.getName().equals("file.txt");
     * path = new FusePath("/path/to/container/");
     * assert path.getName().equals("container");
     * }
     * </p>
     *
     * @return name component of the path
     *
     */
    public String getName() {
        return components[components.length - 1];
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
        return new FusePath(Arrays.copyOf(components, components.length - 1));
    }

    /**
     * <p>Returns a new {@code FusePath} object which is the same as this path except the name is replaced with the
     * provided name.</p>
     *
     * <p>The name must not contain slashes. If the name is dot or dot-dot, the path will automatically be
     * normalized to remove it.</p>
     *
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
        return new FusePath(newComponents);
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
        return new FusePath(newComponents);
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
        return new FusePath(newComponents);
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
        if (subpath.startsWith("/")) {
            throw new IllegalArgumentException("subpath cannot start with a slash");
        }

        List<String> newComponentList = new ArrayList<>(Arrays.asList(components));
        if (subpath.endsWith("/")) {
            newComponentList.addAll(Arrays.asList(subpath.substring(0, subpath.length() - 1).split("/")));
        } else {
            newComponentList.addAll(Arrays.asList(subpath.split("/")));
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

        return new FusePath(newComponentList.toArray(new String[0]));
    }

    /**
     * <p>Iterate through parents of this path from the root inward, including the path itself.</p>
     * @return an iterator through parents of the path from the root to the path itself
     */
    public Iterator<FusePath> searchParents() {
        return new ParentSearchIter();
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
        return "/" + String.join("/", components);
    }

    @Override
    public boolean equals(Object o) {
        if (!(o instanceof FusePath fusePath)) return false;
        return Objects.deepEquals(components, fusePath.components);
    }

    @Override
    public int hashCode() {
        return Arrays.deepHashCode(components);
    }

    private final class ParentSearchIter implements Iterator<FusePath> {

        private int length = 0;

        @Override
        public boolean hasNext() {
            return length <= components.length;
        }

        @Override
        public FusePath next() {
            FusePath result = new FusePath(Arrays.copyOf(components, length));
            length++;
            return result;
        }

    }

}
