package com.github.ivanpost24.solidfuse.exceptions;

import com.github.ivanpost24.solidfuse.fuse.FuseEntity;
import com.github.ivanpost24.solidfuse.fuse.FusePath;

/**
 * The FUSE entity corresponding to the provided value is not a directory, but a directory was expected.
 */
public class NotAContainerException extends EntityTypeMismatchException {

    public NotAContainerException(FusePath path) {
        super(path + " is not a container");
    }

    public NotAContainerException(FuseEntity entity) {
        this(entity.getFusePath());
    }

}
