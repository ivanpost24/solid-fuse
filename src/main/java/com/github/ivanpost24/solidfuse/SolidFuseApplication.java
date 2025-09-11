package com.github.ivanpost24.solidfuse;

import com.github.ivanpost24.solidfuse.client.SolidClient;
import com.github.ivanpost24.solidfuse.fuse.SolidFuseFilesystem;
import com.nimbusds.openid.connect.sdk.rp.OIDCClientMetadata;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.eclipse.jetty.ee10.servlet.ServletContextHandler;
import org.eclipse.jetty.server.HttpConfiguration;
import org.eclipse.jetty.server.HttpConnectionFactory;
import org.eclipse.jetty.server.Server;
import org.eclipse.jetty.server.ServerConnector;

import java.net.URI;
import java.nio.file.Paths;
import java.util.concurrent.Executors;

/**
 * A {@code SolidFuseApplication} controls the lifecycle of a Solid-FUSE filesystem.
 */
public class SolidFuseApplication {

    private static final int HTTP_PORT = 8080;

    private static final Logger logger = LogManager.getLogger(SolidFuseApplication.class);

    public static void main(String[] args) throws Exception {
        Server server = new Server();

        HttpConfiguration httpConfiguration = new HttpConfiguration();

        ServerConnector http = new ServerConnector(server, new HttpConnectionFactory(httpConfiguration));
        http.setPort(HTTP_PORT);
        server.addConnector(http);

        ServletContextHandler context = new ServletContextHandler();
        server.setHandler(context);

        OIDCClientMetadata clientMetadata = new OIDCClientMetadata();
        clientMetadata.setURI(new URI("http", null, "localhost", HTTP_PORT, "/", null, null));
        clientMetadata.setName("Solid-FUSE");
        clientMetadata.setDefaultMaxAge(3600);

        final SolidClient client = new SolidClient(
                context, URI.create("http://localhost:3000/"), clientMetadata, Executors.newCachedThreadPool());

        SolidFuseFilesystem filesystem = new SolidFuseFilesystem(URI.create("http://localhost:3000/ipost/"), client);
        logger.info("Mounting filesystem");
        filesystem.mount(Paths.get("/tmp/mntm"), true, false);
    }

}
