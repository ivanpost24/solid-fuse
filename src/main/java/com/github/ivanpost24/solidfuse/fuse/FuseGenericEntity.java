package com.github.ivanpost24.solidfuse.fuse;

import com.github.ivanpost24.solidfuse.exceptions.InvalidPathException;
import com.github.ivanpost24.solidfuse.exceptions.RelativePathException;
import com.github.ivanpost24.solidfuse.solid.SolidModelDescription;
import ru.serce.jnrfuse.struct.FileStat;

import java.net.URI;

/**
 * A {@code FuseGenericEntity} represents any type of FUSE filesystem entity with the actual type erased.
 */
public class FuseGenericEntity extends FuseEntity {

    public FuseGenericEntity(SolidFuseFilesystem filesystem, String path) throws InvalidPathException, RelativePathException {
        super(filesystem, path);
    }

    public FuseGenericEntity(SolidFuseFilesystem filesystem, URI uri) throws InvalidPathException, RelativePathException {
        super(filesystem, uri);
    }

    public FuseGenericEntity(SolidFuseFilesystem filesystem, FusePath path) {
        super(filesystem, path);
    }

    @Override
    protected void writeStat(FileStat stat, SolidModelDescription description) {
        super.writeStat(stat, description);
        if (description.getDescribedResource().isContainer()) {
            stat.st_mode.set(stat.st_mode.intValue() | FileStat.S_IFDIR | FileStat.S_IXUGO);
        } else {
            stat.st_mode.set(stat.st_mode.intValue() | FileStat.S_IFREG);
        }
    }

    @Override
    public String toString() {
        return String.format("FuseGenericEntity{path=%s, uri=%s}", getFusePath(), getSolidUri());
    }

}
