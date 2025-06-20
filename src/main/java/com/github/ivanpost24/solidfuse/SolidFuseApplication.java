package com.github.ivanpost24.solidfuse;

import com.github.ivanpost24.solidfuse.solid.SolidClient;
import com.github.ivanpost24.solidfuse.fuse.SolidFuseFilesystem;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.nio.file.Paths;

/**
 * A {@code SolidFuseApplication} controls the lifecycle of a Solid-FUSE filesystem.
 */
public class SolidFuseApplication {

    private static final Logger logger = LogManager.getLogger(SolidFuseApplication.class);

    public static void main(String[] args) throws Exception {
        SolidClient client = new SolidClient();
        SolidFuseFilesystem filesystem = new SolidFuseFilesystem("http://localhost:3000/ipost/", client);
        logger.info("Mounting filesystem");
        filesystem.mount(Paths.get("/tmp/mntm"), true, false);
    }

}
