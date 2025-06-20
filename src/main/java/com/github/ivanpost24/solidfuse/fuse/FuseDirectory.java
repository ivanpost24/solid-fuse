package com.github.ivanpost24.solidfuse.fuse;

import com.github.ivanpost24.solidfuse.exceptions.*;
import com.github.ivanpost24.solidfuse.solid.SolidModelContainer;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import ru.serce.jnrfuse.struct.FileStat;

import java.net.URI;
import java.util.List;

/**
 * A {@code FuseDirectory} object represents a directory on the FUSE filesystem, including the root directory.
 */
public class FuseDirectory extends FuseEntity {

    private static final Logger logger = LogManager.getLogger(FuseDirectory.class);

    /**
     * <p>Creates a new {@code FuseDirectory} object.</p>
     *
     * <p>The path must refer to a container, indicated by a trailing slash.</p>
     * @throws InvalidPathException The provided path string is not a valid FUSE path.
     * @throws NotAContainerException The path does not refer to a container (it does not have a trailing slash).
     * @throws RelativePathException The provided path string is for a relative path.
     * @see FusePath#FusePath(String)
     */
    public FuseDirectory(SolidFuseFilesystem filesystem, String path) throws InvalidPathException, NotAContainerException, RelativePathException {
        super(filesystem, path);
        logger.trace("FuseDirectory constructor (path={})", path);
        if (!getFusePath().isContainer()) {
            throw new NotAContainerException(this);
        }
    }

    /**
     * <p>Creates a new {@code FuseDirectory} object.</p>
     *
     * <p>The URI must refer to a container, indicated by a trailing slash.</p>
     *
     * @throws InvalidPathException The provided path URI cannot be converted to a FUSE path.
     * @throws NotAContainerException The URI does not refer to a container (it does not have a trailing slash).
     * @throws RelativePathException The provided URI has a relative path.
     * @see FusePath#FusePath(URI)
     */
    public FuseDirectory(SolidFuseFilesystem filesystem, URI uri) throws NotAContainerException, InvalidPathException, RelativePathException {
        super(filesystem, uri);
        logger.trace("FuseDirectory constructor (uri={})", uri);
        if (!getFusePath().isContainer()) {
            throw new NotAContainerException(this);
        }
    }

    /**
     * <p>Creates a new {@code FuseDirectory} object.</p>
     *
     * <p>The path must refer to a container (the result of {@link FusePath#isContainer()} must be
     * {@code true}).</p>
     *
     * @throws NotAContainerException The path does not refer to a container.
     */
    public FuseDirectory(SolidFuseFilesystem filesystem, FusePath path) throws NotAContainerException {
        super(filesystem, path);
        logger.trace("FuseDirectory constructor (path={})", path);
        if (!getFusePath().isContainer()) {
            throw new NotAContainerException(this);
        }
    }

    /**
     * <p>Creates a new {@code FuseDirectory} object from the existing {@link FuseEntity} object.</p>
     *
     * <p>The entity must be a container.</p>
     *
     * @throws NotAContainerException The entity is not a container.
     */
    public FuseDirectory(FuseEntity entity) throws NotAContainerException {
        super(entity.getFilesystem(), entity.getFusePath());
        logger.trace("FuseDirectory constructor (entity={})", entity);
        if (!getFusePath().isContainer()) {
            throw new NotAContainerException(this);
        }
    }

    /**
     * Reads the directory.
     *
     * @return a {@link List} of {@link FuseGenericEntity} objects which refer to this directory's contents
     * @throws SolidFuseException Something went wrong while reading the directory.
     */
    public List<FuseGenericEntity> read() throws SolidFuseException {
        try (SolidModelContainer container = retrieveContainer()) {
            logger.debug("({}) Successfully obtained container", getFusePath());
            return container.getResources().stream()
                    .map(resource -> {
                        try {
                            return new FuseGenericEntity(getFilesystem(), resource.getIdentifier());
                        } catch (SolidFuseException e) {
                            throw new WrapperRuntimeException(e);
                        }
                    })
                    .peek(entity ->
                            logger.debug("({}) Discovered {}", getFusePath(), entity.getFusePath()))
                    .toList();
        } catch (WrapperRuntimeException e) {
            throw (SolidFuseException) e.unwrap();
        }
    }

    /**
     * Retrieves this Solid container from the server.
     * @return a {@link SolidModelContainer}
     * @throws SolidFuseException Something went wrong while retrieving the Solid container.
     */
    public SolidModelContainer retrieveContainer() throws SolidFuseException {
        final SolidModelContainer result = getFilesystem().getClient().get(getSolidUri(), SolidModelContainer.class);
        if (!result.isContainer()) {
            throw new NotAContainerException(this);
        }
        return result;
    }

    @Override
    public void writeStat(FileStat stat) throws SolidFuseException {
        super.writeStat(stat);
        stat.st_mode.set(stat.st_mode.longValue() | FileStat.S_IFDIR | FileStat.S_IXUGO);
    }

    @Override
    public String toString() {
        return String.format("FuseDirectory{path=%s, uri=%s}", getFusePath(), getSolidUri());
    }

}
