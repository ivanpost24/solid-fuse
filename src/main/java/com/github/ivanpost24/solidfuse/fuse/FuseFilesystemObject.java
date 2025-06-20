package com.github.ivanpost24.solidfuse.fuse;

/**
 * <p>Interface for all objects which are part of the filesystem.</p>
 *
 * <p>The interface requires a single method {@link FuseFilesystemObject#getFilesystem()} which allows the object to
 * obtain its parent filesystem.</p>
 */
public interface FuseFilesystemObject {

    /**
     * Gets the filesystem of which this object is a member.
     *
     * @return the parent filesystem
     */
    SolidFuseFilesystem getFilesystem();

}
