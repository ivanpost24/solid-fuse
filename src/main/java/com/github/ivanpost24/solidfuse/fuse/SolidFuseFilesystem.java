package com.github.ivanpost24.solidfuse.fuse;

import com.github.ivanpost24.solidfuse.client.SolidClient;
import com.github.ivanpost24.solidfuse.exceptions.*;
import com.github.ivanpost24.solidfuse.model.SolidContext;
import com.github.ivanpost24.solidfuse.model.SolidDescription;
import com.github.ivanpost24.solidfuse.model.resource.SolidContainerResource;
import com.github.ivanpost24.solidfuse.model.resource.SolidResource;
import com.github.ivanpost24.solidfuse.util.UniqueNumberGenerator;
import jnr.constants.platform.Errno;
import jnr.constants.platform.OpenFlags;
import jnr.ffi.Pointer;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.eclipse.jetty.util.component.LifeCycle;
import ru.serce.jnrfuse.FuseFillDir;
import ru.serce.jnrfuse.FuseStubFS;
import ru.serce.jnrfuse.struct.FileStat;
import ru.serce.jnrfuse.struct.FuseContext;
import ru.serce.jnrfuse.struct.FuseFileInfo;

import java.net.URI;
import java.time.Instant;
import java.util.Optional;
import java.util.concurrent.ExecutorService;
import java.util.function.Function;

/**
 * A FUSE filesystem which presents data from a Solid container.
 */
public final class SolidFuseFilesystem extends FuseStubFS {

    private static final UniqueNumberGenerator uniqueNumberGenerator = UniqueNumberGenerator.getInstance();
    private static final Logger log = LogManager.getLogger(SolidFuseFilesystem.class);

    private final SolidContext context;
    private final SolidFuseResourceRegistry registry;
    private final ExecutorService executor;

    /**
     * Creates a new {@code SolidFuseFilesystem} which presents the contents of the Solid container at the provided URI.
     */
    public SolidFuseFilesystem(URI root, SolidClient client) {
        this.context = new SolidContext(client);
        this.registry = new SolidFuseResourceRegistry(root, this.context);
        this.executor = client.getExecutorService();

        executor.submit(() -> LifeCycle.start(this.context));
    }

    /**
     * Retrieves the Solid context associated with this filesystem.
     * @return a {@link com.github.ivanpost24.solidfuse.model.SolidContext}
     */
    public SolidContext getSolidContext() {
        return context;
    }

    // MARK: Generic operations

    @Override
    public int getattr(String path, FileStat stat) {
        log.trace("getattr {}", path);
        return withPath(path, fusePath -> {
           try {
               final SolidResource resource = registry.get(fusePath);
               final SolidDescription description = context.getMetadataStore().getDescription(resource);

               if (!(resource instanceof SolidContainerResource)) {
                   description.getSize().ifPresent(size -> {
                       log.debug("{}: st_size = {}", fusePath, size);
                       stat.st_size.set(size);
                       stat.st_blksize.set(4096);
                       stat.st_blocks.set(Math.ceil((double) size / 4096));
                   });
               }

               Optional<Instant> lastModified = description.getLastModifiedTime();
               lastModified.ifPresent(mtim -> {
                   log.debug("{}: st_mtim = {}", fusePath, mtim);
                   stat.st_mtim.tv_sec.set(mtim.getEpochSecond());
                   stat.st_mtim.tv_nsec.set(mtim.getNano());
               });
               description.getLastAccessTime().or(() -> lastModified).ifPresent(atim -> {
                   log.debug("{}: st_atim = {}", fusePath, atim);
                   stat.st_atim.tv_sec.set(atim.getEpochSecond());
                   stat.st_atim.tv_nsec.set(atim.getNano());
               });
               description.getCreationTime().or(() -> lastModified).ifPresent(ctim -> {
                   log.debug("{}: st_ctim = st_birthtime = {}", fusePath, ctim);
                   stat.st_ctim.tv_sec.set(ctim.getEpochSecond());
                   stat.st_ctim.tv_nsec.set(ctim.getNano());

                   stat.st_birthtime.tv_sec.set(ctim.getEpochSecond());
                   stat.st_birthtime.tv_nsec.set(ctim.getNano());
               });

               if (resource instanceof SolidContainerResource) {
                   stat.st_mode.set(FileStat.S_IFDIR | FileStat.S_IRUSR | FileStat.S_IXUSR);
               } else {
                   stat.st_mode.set(FileStat.S_IFREG | FileStat.S_IRUSR);
               }

               FuseContext fuseContext = getContext();
               stat.st_uid.set(fuseContext.uid.longValue());
               stat.st_gid.set(fuseContext.gid.longValue());

               stat.st_ino.set(fusePath.hashCode());

               log.debug("Finished writing stat for {}", fusePath);

               return 0;
           } catch (PermissionDeniedException e) {
               return error(Errno.EACCES, e);
           } catch (NoSuchEntityException e) {
               return error(Errno.ENOENT, e);
           } catch (SolidFuseException e) {
               return error(Errno.EIO, e);
           }
        });
    }

    // MARK: File operations

    @Override
    public int open(String path, FuseFileInfo fi) {
        log.trace("open {}", path);
        if ((fi.flags.intValue() & OpenFlags.O_DIRECTORY.intValue()) != 0) {
            return opendir(path, fi);
        }
        if ((fi.flags.intValue() & OpenFlags.O_WRONLY.intValue()) != 0
                || (fi.flags.intValue() & OpenFlags.O_RDWR.intValue()) != 0) {
            return error(Errno.EROFS, "This file system is read-only");
        }

        return withPath(path, fusePath -> {
            try {
                final SolidResource resource = registry.get(fusePath);

                log.debug("open {}: type of resource is {}", path, resource.getClass().getTypeName());
                if (resource instanceof SolidContainerResource) {
                    return error(Errno.EISDIR, fusePath + " is a directory");
                }

                return 0;
            } catch (PermissionDeniedException e) {
                return error(Errno.EACCES, e);
            } catch (NoSuchEntityException e) {
                return error(Errno.ENOENT, e);
            } catch (SolidFuseException e) {
                return error(Errno.EIO, e);
            }
        });
    }

    @Override
    public int read(String path, Pointer buf, long size, long offset, FuseFileInfo fi) {
        log.trace("read {}", path);
        return withPath(path, fusePath -> {
            try {
                final SolidResource resource = registry.get(fusePath);
                log.debug("read {}: type of resource is {}", path, resource.getClass().getTypeName());
                if (resource instanceof SolidContainerResource) {
                    return error(Errno.EISDIR, "read not allowed on directories; use readdir instead");
                }

                return resource.read(buf, offset, size);
            } catch (NoSuchEntityException e) {
                return error(Errno.ESTALE, String.format("%s no longer available (%s)", fusePath, e.getMessage()), e);
            } catch (PermissionDeniedException e) {
                return error(Errno.ESTALE, String.format("Permission revoked to read %s (%s)", fusePath, e.getMessage()), e);
            } catch (SolidFuseException e) {
                return error(Errno.EIO, e);
            }
        });
    }

    // MARK: Directory operations

    @Override
    public int opendir(String path, FuseFileInfo fi) {
        log.trace("opendir {}", path);
        if ((fi.flags.intValue() & OpenFlags.O_WRONLY.intValue()) != 0
                || (fi.flags.intValue() & OpenFlags.O_RDWR.intValue()) != 0) {
            return error(Errno.EROFS, "This file system is read-only");
        }
        return withPath(path, fusePath -> {
            try {
                final SolidResource resource = registry.get(fusePath);

                if (!(resource instanceof SolidContainerResource)) {
                    return error(Errno.ENOTDIR, fusePath + " is not a directory");
                }

                return 0;
            } catch (PermissionDeniedException e) {
                return error(Errno.EACCES, e);
            } catch (NoSuchEntityException e) {
                return error(Errno.ENOENT, e);
            } catch (SolidFuseException e) {
                return error(Errno.EIO, e);
            }
        });
    }

    @Override
    public int readdir(String path, Pointer buf, FuseFillDir filter, long offset, FuseFileInfo fi) {
        log.trace("readdir {}", path);
        return withPath(path, fusePath -> {
            try {
                final SolidResource resource = registry.get(fusePath);
                if (!(resource instanceof SolidContainerResource container)) {
                    return error(Errno.ENOTDIR, fusePath + " is not a directory");
                }

                int result = filter.apply(buf, ".", null, 1L);
                log.debug(". is in directory {}", fusePath);
                if (result != 0) {
                    return 0;
                }
                String previousName = "..";
                String name;
                for (URI current : container.getContentUris()) {
                    name = registry.uriToPath(current).getName();
                    result = filter.apply(
                            buf,
                            previousName,
                            null,
                            uniqueNumberGenerator.getUniqueLong(name) << 1
                    );
                    log.debug("{} is in directory {}", previousName, fusePath);
                    if (result != 0) {
                        return 0;
                    }
                    previousName = name;
                }

                filter.apply(buf, previousName, null, 0L);
                log.debug("{} is in directory {}", previousName, fusePath);
            } catch (NoSuchEntityException e) {
                return error(Errno.ESTALE, String.format("%s no longer available (%s)", fusePath, e.getMessage()), e);
            } catch (PermissionDeniedException e) {
                return error(Errno.ESTALE, String.format("Permission revoked to read %s (%s)", fusePath, e.getMessage()), e);
            } catch (SolidFuseException e) {
                return error(Errno.EIO, e);
            }
            return 0;
        });
    }

    // MARK: Helper methods

    private int withPath(String path, Function<FusePath, Integer> function) {
        try {
            final FusePath fusePath;
            try {
                fusePath = new FusePath(path);
            } catch (RelativePathException e) {
                return error(Errno.EACCES, String.format("%s is relative", path), e);
            } catch (InvalidPathException e) {
                return error(Errno.EINVAL, String.format("%s is not a valid path", path), e);
            }
            return function.apply(fusePath);
        } catch (Throwable e) {
            return error(Errno.EIO, "An uncaught exception occurred", e);
        }
    }

    private int error(Errno errno, String msg) {
        log.error("{}: {}", errno.name(), msg);
        return -errno.value();
    }

    private int error(Errno errno, Throwable exc) {
        return error(errno, exc.getMessage(), exc);
    }

    private int error(Errno errno, String msg, Throwable exc) {
        log.error("{}: {}", errno.name(), msg, exc);
        return -errno.value();
    }

}
