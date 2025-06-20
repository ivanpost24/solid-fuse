package com.github.ivanpost24.solidfuse.exceptions;

import java.net.URI;

/**
 * The provided path is a relative path, but the path was expected to be absolute.
 */
public class RelativePathException extends SolidFuseException {

    public RelativePathException(String path) {
        super("Path " + path + " is not absolute");
    }

    public RelativePathException(URI path) {
        super("Path " + path + " is not absolute");
    }

    public RelativePathException(String path, Throwable cause) {
        super("URI " + path + " is not absolute", cause);
    }

    public RelativePathException(URI path, Throwable cause) {
        super("URI " + path + " is not absolute", cause);
    }

}
