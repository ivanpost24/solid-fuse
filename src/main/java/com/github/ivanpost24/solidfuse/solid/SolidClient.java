package com.github.ivanpost24.solidfuse.solid;

import com.github.ivanpost24.solidfuse.exceptions.*;
import com.inrupt.client.InruptClientException;
import com.inrupt.client.Request;
import com.inrupt.client.Response;
import com.inrupt.client.solid.*;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.net.URI;
import java.nio.ByteBuffer;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;

/**
 * A {@code SolidClient} allows users to interact with a Solid server.
 */
public final class SolidClient {

    private static final Pattern CONTENT_TYPE_CHARSET_PATTERN = Pattern.compile(
            "charset=\"(.*?)\"",
            Pattern.CASE_INSENSITIVE
    );
    private static final Logger logger = LogManager.getLogger(SolidClient.class);

    private final SolidSyncClient client;

    /**
     * Creates a new {@code SolidClient} object from the default {@link SolidSyncClient}.
     */
    public SolidClient() {
        this.client = SolidSyncClient.getClient();
    }

    /**
     * Creates a new {@code SolidClient} object from the provided {@link SolidSyncClient}.
     * @param client {@link SolidSyncClient} to use
     */
    public SolidClient(SolidSyncClient client) {
        this.client = client;
    }

    /**
     * Performs a HEAD request for the Solid resource at the provided URI.
     * @param uri target {@link URI} of the request
     * @return a {@link SolidModelResourceReference} to the resource with metadata about the resource
     * @throws SolidFuseNetworkException The request was not successful.
     */
    public SolidModelResourceReference head(URI uri) throws SolidFuseNetworkException {
        logger.debug("HEAD {}", uri);
        Request request = Request.newBuilder()
                .uri(uri)
                .HEAD()
                .build();
        final Response<ByteBuffer> response;
        try {
            response = client.send(request, Response.ResponseInfo::body);
            if (response.statusCode() == 401 || response.statusCode() == 403) {
                throw new PermissionDeniedException("Permission denied to access resource " + uri + " (" + response.statusCode() + ")");
            } else if (response.statusCode() == 404 || response.statusCode() == 410) {
                throw new NoSuchEntityException(uri);
            } else if (response.statusCode() / 100 >= 4) {
                Charset charset = response.headers()
                        .firstValue("Content-Type")
                        .map(contentType -> {
                            try {
                                return Charset.forName(CONTENT_TYPE_CHARSET_PATTERN.matcher(contentType).group(1),
                                        StandardCharsets.UTF_8);
                            } catch (IllegalStateException e) {
                                return StandardCharsets.UTF_8;
                            }
                        })
                        .orElse(StandardCharsets.UTF_8);
                throw new SolidFuseNetworkException("HEAD request failed " + uri + " (" + response.statusCode() + "):\n"
                        + charset.decode(response.body()));
            }
        } catch (UnauthorizedException | ForbiddenException e) {
            throw new PermissionDeniedException(uri, e);
        } catch (SolidClientException e) {
            throw new SolidFuseNetworkException(e);
        }
        return new SolidModelResourceReference(response.uri(), response.headers());
    }

    /**
     * Performs a GET request for the Solid resource at the provided URI.
     * @param uri target {@link URI} of the request
     * @param type type of {@link SolidModelResource} to use for the result
     * @return A {@link SolidModelResource} of the type specified in {@code type}
     * @param <T> type of {@link SolidModelResource} to use for the result
     * @throws SolidFuseNetworkException The request was not successful.
     * @throws SolidFuseException Something bad happened while processing the fetched resource.
     */
    public <T extends SolidModelResource> T get(URI uri, Class<T> type) throws SolidFuseException {
        logger.debug("GET {}", uri);
        try {
            return client.read(uri, type);
        } catch (NotFoundException | GoneException e) {
            throw new NoSuchEntityException(uri, e);
        } catch (UnauthorizedException | ForbiddenException e) {
            throw new PermissionDeniedException(uri, e);
        } catch (SolidClientException e) {
            throw new SolidFuseNetworkException(e);
        } catch (DataMappingException e) {
            throw new InvalidResourceException("Resource located at " + uri + "is invalid", e);
        } catch (InruptClientException e) {
            throw new SolidFuseException(e);
        }
    }

}
