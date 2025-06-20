package com.github.ivanpost24.solidfuse.fuse;

import com.github.ivanpost24.solidfuse.exceptions.*;
import com.github.ivanpost24.solidfuse.solid.SolidModelDescription;
import com.github.ivanpost24.solidfuse.solid.SolidModelDescriptionResource;
import com.github.ivanpost24.solidfuse.solid.SolidModelResourceReference;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import ru.serce.jnrfuse.struct.FileStat;
import ru.serce.jnrfuse.struct.FuseContext;

import java.lang.ref.WeakReference;
import java.net.URI;
import java.net.URISyntaxException;
import java.time.Instant;
import java.util.Objects;

/**
 * Abstract class for all entities in the FUSE filesystem.
 */
public abstract class FuseEntity implements FuseFilesystemObject {

    private static final Logger logger = LogManager.getLogger(FuseEntity.class);

    private final WeakReference<SolidFuseFilesystem> filesystem;
    private final FusePath fusePath;
    private final URI uri;

    /**
     * Creates a new {@code FuseEntity} object.
     * @param filesystem filesystem which will contain the entity
     * @param path path to the entity as a string
     * @throws InvalidPathException The provided path string is not a valid FUSE path.
     * @throws RelativePathException The provided path string is for a relative path.
     * @see FusePath#FusePath(String)
     */
    public FuseEntity(SolidFuseFilesystem filesystem, String path) throws InvalidPathException, RelativePathException {
        logger.trace("FuseEntity String constructor (path={})", path);
        Objects.requireNonNull(filesystem, "filesystem is null");
        Objects.requireNonNull(path, "path is null");
        URI pathAsUri;
        try {
            pathAsUri = new URI(path);
        } catch (URISyntaxException e) {
            throw new InvalidPathException(path, e);
        }
        this.fusePath = new FusePath(path);
        this.uri = filesystem.getRemoteMountPoint().resolve(URI.create("/").relativize(pathAsUri));
        this.filesystem = new WeakReference<>(filesystem);
    }

    /**
     * Creates a new {@code FuseEntity} object.
     * @param filesystem filesystem which will contain the entity
     * @param uri URI to the entity on the Solid server
     * @throws InvalidPathException The provided path URI cannot be converted to a FUSE path.
     * @throws RelativePathException The provided URI has a relative path.
     * @see FusePath#FusePath(URI)
     */
    public FuseEntity(SolidFuseFilesystem filesystem, URI uri) throws InvalidPathException, RelativePathException {
        logger.trace("FuseEntity URI constructor (uri={})", uri);
        Objects.requireNonNull(filesystem, "filesystem is null");
        this.uri = Objects.requireNonNull(uri, "uri is null");
        this.fusePath = new FusePath(URI.create("/").resolve(filesystem.getRemoteMountPoint().relativize(uri)));
        this.filesystem = new WeakReference<>(filesystem);
    }

    /**
     * Creates a new {@code FuseEntity} object.
     * @param filesystem filesystem which will contain the entity
     * @param path path to the entity
     */
    public FuseEntity(SolidFuseFilesystem filesystem, FusePath path) {
        logger.trace("FuseEntity FusePath constructor (path={})", path);
        Objects.requireNonNull(filesystem, "filesystem is null");
        this.fusePath = Objects.requireNonNull(path, "path is null");
        if (path.isRoot()) {
            this.uri = filesystem.getRemoteMountPoint();
        } else {
            this.uri = filesystem.getRemoteMountPoint().resolve(URI.create("/").relativize(fusePath.asUri()));
        }
        this.filesystem = new WeakReference<>(filesystem);
    }

    @Override
    public SolidFuseFilesystem getFilesystem() {
        return filesystem.get();
    }

    /**
     * Gets a path to the entity on the filesystem.
     * @return a {@link FusePath} object
     */
    public FusePath getFusePath() {
        return fusePath;
    }

    /**
     * Gets the URI of the entity on the Solid server.
     * @return a {@link URI} object
     */
    public URI getSolidUri() {
        return uri;
    }

    /**
     * <p>Checks whether this entity is retrievable from the server.</p>
     *
     * <p>If the check passes, then the method will complete successfully. Otherwise, an exception will be thrown
     * which provides more detail on the problem.</p>
     *
     * @throws SolidFuseException The entity could not be retrieved.
     */
    public void checkRetrievable() throws SolidFuseException {
        getFilesystem().getClient().head(getSolidUri()).close();
    }

    /**
     * <p>Write metadata about this file to the provided {@link FileStat} object.</p>
     *
     * <p>A request to the Solid server will be performed to fetch the data.</p>
     * @param stat {@link FileStat} object to which file metadata will be written
     * @throws SolidFuseException Something went wrong when fetching data.
     */
    public void writeStat(FileStat stat) throws SolidFuseException {
        try (SolidModelResourceReference resource = getFilesystem().getClient().head(getSolidUri())) {
            // FIXME: Handle situations where a description resource is not available more gracefully (e.g., by attempting to access contained resource metadata)
            try (SolidModelDescriptionResource descriptionResource = getFilesystem().getClient().get(resource.getDescriptionUri().orElseThrow(), SolidModelDescriptionResource.class)) {
                resource.assignDescription(descriptionResource);
                writeStat(stat, resource.getDescription().orElseThrow());
            } catch (PermissionDeniedException e) {
                stat.st_mode.set(FileStat.S_IFREG);
            }
        }
    }
    
    protected void writeStat(FileStat stat, SolidModelDescription description) {
        description.getSize().ifPresent(fileSize -> {
            stat.st_size.set(fileSize);
            stat.st_blksize.set(4096);
            stat.st_blocks.set(Math.ceil((double) fileSize / 4096));
        });

        Instant lastModifiedTime = description.getLastModifiedTime().orElse(Instant.now());
        stat.st_mtim.tv_sec.set(lastModifiedTime.getEpochSecond());
        stat.st_mtim.tv_nsec.set(lastModifiedTime.getNano());

        Instant lastAccessTime = description.getLastAccessTime().orElse(lastModifiedTime);
        stat.st_atim.tv_sec.set(lastAccessTime.getEpochSecond());
        stat.st_atim.tv_nsec.set(lastAccessTime.getNano());

        Instant creationTime = description.getCreationTime().orElse(lastModifiedTime);
        stat.st_ctim.tv_sec.set(creationTime.getEpochSecond());
        stat.st_ctim.tv_nsec.set(creationTime.getNano());
        stat.st_birthtime.tv_sec.set(creationTime.getEpochSecond());
        stat.st_birthtime.tv_nsec.set(creationTime.getNano());

        stat.st_mode.set(FileStat.ALL_READ);

        FuseContext context = getFilesystem().getContext();
        stat.st_uid.set(context.uid.get());
        stat.st_gid.set(context.gid.get());

        stat.st_ino.set(getFusePath().hashCode());
    }

    @Override
    public String toString() {
        return String.format("FuseEntity{path=%s, uri=%s}", fusePath, uri);
    }
}
