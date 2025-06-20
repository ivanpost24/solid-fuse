package com.github.ivanpost24.solidfuse.exceptions;

import com.github.ivanpost24.solidfuse.fuse.FuseEntity;
import com.github.ivanpost24.solidfuse.fuse.FusePath;

/**
 * The FUSE entity corresponding to the provided value is a directory, but a directory was not expected.
 */
public class IsAContainerException extends EntityTypeMismatchException {

    public IsAContainerException(FusePath path) {
        super(path + " is a container");
    }

    public IsAContainerException(FuseEntity entity) {
        this(entity.getFusePath());
    }

}
