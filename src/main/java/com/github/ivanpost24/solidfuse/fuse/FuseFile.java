package com.github.ivanpost24.solidfuse.fuse;

import com.github.ivanpost24.solidfuse.exceptions.*;
import com.github.ivanpost24.solidfuse.solid.SolidModelNonRDFSource;
import jnr.ffi.Pointer;
import ru.serce.jnrfuse.struct.FileStat;

import java.io.IOException;
import java.net.URI;
import java.nio.ByteBuffer;

/**
 * A {@code FuseFile} object represents a file on the FUSE filesystem.
 */
public class FuseFile extends FuseEntity {

    /**
     * <p>Creates a new {@code FuseFile} object.</p>
     *
     * <p>The path must not refer to a container, indicated by a trailing slash.</p>
     *
     * @throws IsAContainerException The path refers to a container (it has a trailing slash).
     * @throws InvalidPathException The provided path string is not a valid FUSE path.
     * @throws RelativePathException The provided path string is for a relative path.
     * @see FusePath#FusePath(String)
     */
    public FuseFile(SolidFuseFilesystem filesystem, String path) throws InvalidPathException, IsAContainerException, RelativePathException {
        super(filesystem, path);
        if (getFusePath().isContainer()) {
            throw new IsAContainerException(this);
        }
    }

    /**
     * <p>Creates a new {@code FuseFile} object.</p>
     *
     * <p>The URI must not refer to a container, indicated by a trailing slash.</p>
     *
     * @throws IsAContainerException The URI refers to a container (it has a trailing slash).
     * @throws InvalidPathException The provided path URI cannot be converted to a FUSE path.
     * @throws RelativePathException The provided URI has a relative path.
     * @see FusePath#FusePath(URI)
     */
    public FuseFile(SolidFuseFilesystem filesystem, URI uri) throws IsAContainerException, InvalidPathException, RelativePathException {
        super(filesystem, uri);
        if (getFusePath().isContainer()) {
            throw new IsAContainerException(this);
        }
    }

    /**
     * <p>Creates a new {@code FuseFile} object.</p>
     *
     * <p>The path must not refer to a container (the result of {@link FusePath#isContainer()} must be
     * {@code false}).</p>
     *
     * @throws IsAContainerException The path refers to a container.
     */
    public FuseFile(SolidFuseFilesystem filesystem, FusePath path) throws IsAContainerException {
        super(filesystem, path);
        if (getFusePath().isContainer()) {
            throw new IsAContainerException(this);
        }
    }

    /**
     * <p>Creates a new {@code FuseFile} object from the existing {@link FuseEntity} object.</p>
     *
     * <p>The entity must not be a container.</p>
     *
     * @throws IsAContainerException The entity is a container.
     */
    public FuseFile(FuseEntity entity) throws IsAContainerException {
        super(entity.getFilesystem(), entity.getFusePath());
        if (getFusePath().isContainer()) {
            throw new IsAContainerException(this);
        }
    }

    @Override
    public void writeStat(FileStat stat) throws SolidFuseException {
        super.writeStat(stat);
        stat.st_mode.set(stat.st_mode.longValue() | FileStat.S_IFREG);
    }

    /**
     * <p>Reads up to {@code size} bytes from the file starting at {@code offset} into the provided C buffer.</p>
     *
     * <p>If there are fewer than {@code size} bytes in the file starting from {@code offset}, the remainder of the
     * file will be read.</p>
     *
     * @param buffer C buffer to which file data will be written
     * @param size maximum number of bytes to read from the file
     * @param offset byte index at which reading will start
     * @return total number of bytes read (always less than or equal to {@code size})
     * @throws SolidFuseException Something went wrong while reading data from the file.
     */
    public int read(Pointer buffer, long size, long offset) throws SolidFuseException {
        final ByteBuffer data;
        try (SolidModelNonRDFSource resource = retrieveResource()) {
            data = ByteBuffer.wrap(resource.getEntity().readAllBytes());
        } catch (IOException e) {
            throw new SolidFuseException(e);
        }
        int totalBytesRead = (int) Math.min(data.limit() - offset, size);
        byte[] temp = new byte[totalBytesRead];
        synchronized (this) {
            data.get(temp, (int) offset, totalBytesRead);
            buffer.put(0, temp, 0, totalBytesRead);
        }
        return totalBytesRead;
    }

    /**
     * Retrieves the Solid resource corresponding to this file.
     * @return A {@link SolidModelNonRDFSource} containing the resource's data
     * @throws SolidFuseException Something went wrong while retrieving the resource.
     */
    public SolidModelNonRDFSource retrieveResource() throws SolidFuseException {
        final SolidModelNonRDFSource result = getFilesystem().getClient().get(getSolidUri(), SolidModelNonRDFSource.class);
        if (result.isContainer()) {
            throw new IsAContainerException(this);
        }
        return result;
    }

    @Override
    public String toString() {
        return String.format("FuseFile{path=%s, uri=%s}", getFusePath(), getSolidUri());
    }

}
