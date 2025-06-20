package com.github.ivanpost24.solidfuse.fuse;

import com.github.ivanpost24.solidfuse.solid.SolidClient;
import com.github.ivanpost24.solidfuse.exceptions.*;
import com.github.ivanpost24.solidfuse.util.UniqueNumberGenerator;
import jnr.constants.platform.OpenFlags;
import jnr.ffi.Pointer;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import ru.serce.jnrfuse.ErrorCodes;
import ru.serce.jnrfuse.FuseFillDir;
import ru.serce.jnrfuse.FuseStubFS;
import ru.serce.jnrfuse.struct.FileStat;
import ru.serce.jnrfuse.struct.FuseFileInfo;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.function.Function;

/**
 * A FUSE filesystem which presents data from a Solid container.
 */
public final class SolidFuseFilesystem extends FuseStubFS {

    private static final UniqueNumberGenerator uniqueNumberGenerator = UniqueNumberGenerator.getInstance();
    private static final Logger logger = LogManager.getLogger(SolidFuseFilesystem.class);

    private final SolidClient client;
    
    private final URI remoteMountPoint;

    /**
     * Creates a new {@code SolidFuseFilesystem} which presents the contents of the Solid container at the provided URI.
     * @param remoteMountPoint string which is convertible to URI
     * @param client a {@link SolidClient} object which the filesystem will use to communicate with the Solid server
     * @throws RelativePathException The provided URI string is relative.
     * @throws URISyntaxException The URI string has incorrect syntax.
     */
    public SolidFuseFilesystem(String remoteMountPoint, SolidClient client) throws RelativePathException, URISyntaxException {
        this(new URI(remoteMountPoint), client);
    }

    /**
     * Creates a new {@code SolidFuseFilesystem} which presents the contents of the Solid container at the provided URI.
     * @param remoteMountPoint URI location of the Solid container
     * @param client a {@link SolidClient} object which the filesystem will use to communicate with the Solid server
     * @throws RelativePathException The provided URI is relative.
     */
    public SolidFuseFilesystem(URI remoteMountPoint, SolidClient client) throws RelativePathException {
        if (!remoteMountPoint.isAbsolute()) {
            throw new RelativePathException(remoteMountPoint);
        }
        this.remoteMountPoint = remoteMountPoint;
        this.client = client;
    }

    /**
     * Gets the URI location of the Solid container being presented.
     *
     * @return {@link URI} location of the Solid container being presented
     */
    public URI getRemoteMountPoint() {
        return remoteMountPoint;
    }

    /**
     * Gets the {@link SolidClient} object which this filesystem uses to communicate with the Solid server.
     * @return a {@link SolidClient} object
     */
    public SolidClient getClient() {
        return client;
    }

    // MARK: Generic operations

    @Override
    public int getattr(String path, FileStat stat) {
        logger.trace("getattr {}", path);
        try {
            return withGenericEntity(path, entity -> {
                try {
                    entity.writeStat(stat);
                } catch (PermissionDeniedException e) {
                    logger.warn("EACCES: Permission denied to get information about {}", entity.getFusePath());
                    return -ErrorCodes.EACCES();
                } catch (NoSuchEntityException e) {
                    logger.warn("ENOENT: {} not found", entity.getFusePath());
                    return -ErrorCodes.ENOENT();
                } catch (SolidFuseException e) {
                    logger.error("EIO: Something bad happened", e);
                    return -ErrorCodes.EIO();
                }
                return 0;
            });
        } catch (RuntimeException e) {
            logger.error("EIO: Uncaught exception", e);
            return -ErrorCodes.EIO();
        } finally {
            logger.trace("exiting getattr {}", path);
        }
    }

    // MARK: File operations

    @Override
    public int open(String path, FuseFileInfo fi) {
        logger.trace("open {}", path);
        try {
            if ((fi.flags.intValue() & OpenFlags.O_DIRECTORY.intValue()) != 0) {
                return opendir(path, fi);
            }
            if ((fi.flags.intValue() & OpenFlags.O_WRONLY.intValue()) != 0
                    || (fi.flags.intValue() & OpenFlags.O_RDWR.intValue()) != 0) {
                logger.warn("EACCES: Write access is disabled for this volume");
                return -ErrorCodes.EACCES();
            }
            return withFile(path, file -> {
                try {
                    file.checkRetrievable();
                    return 0;
                } catch (NoSuchEntityException e) {
                    logger.warn("ENOENT: {} not found", file.getFusePath());
                    return -ErrorCodes.ENOENT();
                } catch (PermissionDeniedException e) {
                    logger.warn("EACCES: Permission denied to open {}", file.getFusePath());
                    return -ErrorCodes.EACCES();
                } catch (SolidFuseException e) {
                    logger.error("EIO: Something bad happened", e);
                    return -ErrorCodes.EIO();
                }
            });
        } catch (RuntimeException e) {
            logger.error("EIO: Uncaught exception", e);
            return -ErrorCodes.EIO();
        } finally {
            logger.trace("exiting open {}", path);
        }
    }

    @Override
    public int read(String path, Pointer buf, long size, long offset, FuseFileInfo fi) {
        logger.trace("read {}", path);
        try {
            return withFile(path, file -> {
                try {
                    return file.read(buf, size, offset);
                } catch (NoSuchEntityException e) {
                    logger.warn("ESTALE: {} no longer available", file.getFusePath());
                    return -ErrorCodes.ESTALE();
                } catch (PermissionDeniedException e) {
                    logger.warn("ESTALE: Permission revoked to read {}", file.getFusePath());
                    return -ErrorCodes.ESTALE();
                } catch (SolidFuseException e) {
                    logger.error("EIO: Something bad happened", e);
                    return -ErrorCodes.EIO();
                }
            });
        } catch (RuntimeException e) {
            logger.error("EIO: Uncaught exception", e);
            return -ErrorCodes.EIO();
        } finally {
            logger.trace("exiting read {}", path);
        }
    }

    @Override
    public int release(String path, FuseFileInfo fi) {
        logger.trace("release {}", path);
        try {
            return super.release(path, fi);
        } catch (RuntimeException e) {
            logger.error("EIO: Uncaught exception", e);
            return -ErrorCodes.EIO();
        } finally {
            logger.trace("exiting release {}", path);
        }
    }

    // MARK: Directory operations

    @Override
    public int opendir(String path, FuseFileInfo fi) {
        logger.trace("opendir {}", path);
        try {
            if ((fi.flags.intValue() & OpenFlags.O_WRONLY.intValue()) != 0
                    || (fi.flags.intValue() & OpenFlags.O_RDWR.intValue()) != 0) {
                logger.warn("EACCES: Write access is disabled for this volume");
                return -ErrorCodes.EACCES();
            }
            return withDirectory(path, directory -> {
                try {
                    directory.checkRetrievable();
                    return 0;
                } catch (NoSuchEntityException e) {
                    logger.warn("ENOENT: {} not found", directory.getFusePath());
                    return -ErrorCodes.ENOENT();
                } catch (PermissionDeniedException e) {
                    logger.warn("EACCES: Permission denied to open {}", directory.getFusePath());
                    return -ErrorCodes.EACCES();
                } catch (SolidFuseException e) {
                    logger.error("EIO: Something bad happened", e);
                    return -ErrorCodes.EIO();
                }
            });
        } catch (RuntimeException e) {
            logger.error("EIO: Uncaught exception", e);
            return -ErrorCodes.EIO();
        } finally {
            logger.trace("exiting opendir {}", path);
        }
    }

    @Override
    public int readdir(String path, Pointer buf, FuseFillDir filter, long offset, FuseFileInfo fi) {
        logger.trace("readdir {}", path);
        try {
            return withDirectory(path, directory -> {
                logger.trace("lambda expression of readdir (directory={})", directory.getFusePath());
                try {
                    int result = filter.apply(buf, ".", null, 1L);
                    logger.debug("Added . to directory {}", directory.getFusePath());
                    if (result != 0) {
                        return 0;
                    }
                    String previousName = "..";

                    for (FuseGenericEntity current : directory.read()) {
                        result = filter.apply(buf, previousName, null, uniqueNumberGenerator.getUniqueLong(current.getFusePath().getName()) << 1);
                        logger.debug("Added {} to directory {}", previousName, directory.getFusePath());
                        if (result != 0) {
                            return 0;
                        }
                        previousName = current.getFusePath().getName();
                    }

                    filter.apply(buf, previousName, null, 0L);
                    return 0;
                } catch (NoSuchEntityException e) {
                    logger.warn("ESTALE: {} no longer available", directory.getFusePath(), e);
                    return -ErrorCodes.ESTALE();
                } catch (PermissionDeniedException e) {
                    logger.warn("ESTALE: Permission revoked to read {}", directory.getFusePath(), e);
                    return -ErrorCodes.ESTALE();
                } catch (SolidFuseException e) {
                    logger.error("EIO: Something bad happened", e);
                    return -ErrorCodes.EIO();
                }
            });
        } catch (RuntimeException e) {
            logger.error("EIO: Uncaught exception", e);
            return -ErrorCodes.EIO();
        } finally {
            logger.trace("exiting readdir {}", path);
        }
    }

    @Override
    public int releasedir(String path, FuseFileInfo fi) {
        logger.trace("releasedir {}", path);
        try {
            return super.releasedir(path, fi);
        } catch (RuntimeException e) {
            logger.error("EIO: Uncaught exception", e);
            return -ErrorCodes.EIO();
        } finally {
            logger.trace("exiting releasedir {}", path);
        }
    }

    private int withGenericEntity(String path, Function<FuseGenericEntity, Integer> procedure) {
        if (path == null) {
            logger.warn("EFAULT: path is null");
            return -ErrorCodes.EFAULT();
        }

        FuseGenericEntity entity;
        try {
            entity = new FuseGenericEntity(this, path);
        } catch (RelativePathException e) {
            logger.warn("EACCES: {} is relative", path);
            return -ErrorCodes.EACCES();
        } catch (InvalidPathException e) {
            logger.warn("EACCES: {} is invalid", path, e);
            return -ErrorCodes.EINVAL();
        }

        int result = procedure.apply(entity);
        if (result != 0 && !entity.getFusePath().isContainer()) {
            entity = new FuseGenericEntity(this, entity.getFusePath().asContainer());
            result = procedure.apply(entity);
        }
        return result;
    }

    private int withFile(String path, Function<FuseFile, Integer> procedure) {
        if (path == null) {
            logger.warn("EFAULT: path is null");
            return -ErrorCodes.EFAULT();
        }

        FusePath fusePath = null;
        FuseFile entity;
        try {
            fusePath = new FusePath(path);
            entity = new FuseFile(this, fusePath);
        } catch (InvalidPathException e) {
            logger.warn("EINVAL: {} is an invalid path", path);
            return -ErrorCodes.EINVAL();
        } catch (RelativePathException e) {
            logger.warn("EACCES: {} is relative", path);
            return -ErrorCodes.EACCES();
        } catch (IsAContainerException e) {
            try {
                entity = new FuseFile(this, fusePath.asNonContainer());
            } catch (InvalidPathException eInner) {
                logger.warn("EACCES: {} is an invalid path", path, eInner);
                return -ErrorCodes.EISDIR();
            } catch (IsAContainerException eInner) {
                eInner.addSuppressed(e);
                throw new RuntimeException(eInner);
            }
        }

        return procedure.apply(entity);
    }

    private int withDirectory(String path, Function<FuseDirectory, Integer> procedure) {
        if (path == null) {
            logger.warn("EFAULT: path is null");
            return -ErrorCodes.EFAULT();
        }

        FusePath fusePath = null;
        FuseDirectory entity;
        try {
            fusePath = new FusePath(path);
            logger.debug("Successfully got directory path");
            entity = new FuseDirectory(this, fusePath);
            logger.debug("Successfully initialized entity " + entity.getFusePath());
        } catch (InvalidPathException e) {
            logger.warn("EINVAL: {} is an invalid path", path);
            return -ErrorCodes.EINVAL();
        } catch (RelativePathException e) {
            logger.warn("EACCES: {} is relative", path);
            return -ErrorCodes.EACCES();
        } catch (NotAContainerException e) {
            try {
                entity = new FuseDirectory(this, fusePath.asContainer());
                logger.debug("Successfully initialized entity " + entity.getFusePath());
            } catch (NotAContainerException eInner) {
                logger.fatal("Revised path was not a container");
                eInner.addSuppressed(e);
                throw new RuntimeException(eInner);
            }
        }
        return procedure.apply(entity);
    }

}
