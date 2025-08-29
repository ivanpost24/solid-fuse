package com.github.ivanpost24.solidfuse.client;

import com.github.ivanpost24.solidfuse.exceptions.*;
import com.github.ivanpost24.solidfuse.model.resource.SolidRDFSource;
import com.github.ivanpost24.solidfuse.model.resource.SolidResource;
import com.github.ivanpost24.solidfuse.web.HttpException;
import org.apache.jena.rdf.model.Model;
import org.apache.jena.rdf.model.ModelFactory;
import org.apache.jena.riot.Lang;
import org.apache.jena.riot.RDFDataMgr;
import org.apache.jena.riot.RiotException;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.eclipse.jetty.client.ContentResponse;
import org.eclipse.jetty.client.HttpClient;
import org.eclipse.jetty.client.InputStreamResponseListener;
import org.eclipse.jetty.client.Request;
import org.eclipse.jetty.http.HttpFields;
import org.eclipse.jetty.http.HttpHeader;
import org.eclipse.jetty.http.HttpMethod;
import org.eclipse.jetty.http.HttpStatus;
import org.eclipse.jetty.util.annotation.ManagedObject;
import org.eclipse.jetty.util.component.ContainerLifeCycle;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * <p>A client for interacting with Solid resources on the Internet.</p>
 *
 * <p>This class allows communication between Solid-FUSE and a compliant Solid server. Currently, only unauthenticated
 * read requests are supported.</p>
 *
 * <p>This class implements {@link org.eclipse.jetty.util.component.LifeCycle}, so it may be used as a bean
 * on a Jetty server.</p>
 */
@ManagedObject("The Solid client")
public class SolidClient extends ContainerLifeCycle {

    private static final Logger log = LogManager.getLogger(SolidClient.class);
    private static final Pattern BYTE_RANGE_PATTERN = Pattern.compile("bytes (\\d+)-(\\d+)/(\\d+|\\*)");

    public static final class Response<RT> {

        private final RT data;
        private final HttpFields headers;
        private final Range range;

        public Response(RT data, HttpFields headers) {
            this(data, headers, null);
        }

        public Response(RT data, HttpFields headers, Range range) {
            this.data = data;
            this.headers = headers;
            this.range = range;
        }

        public RT data() {
            return data;
        }

        public HttpFields headers() {
            return headers;
        }

        public Optional<Range> range() {
            return Optional.ofNullable(range);
        }

        public boolean isPartial() {
            return range != null;
        }

    }

    public record Range(long start, long end, OptionalLong fullLength) {

        public static Range full(long length) {
            return new Range(0, length - 1, OptionalLong.of(length));
        }

        public long length() {
            return end - start + 1;
        }

    }

    private final HttpClient httpClient;

//    private final SolidOidcAuthenticator authenticator;
//    private SolidOidcAuthenticatedSession session = null;

    private final ExecutorService executorService;

    /**
     * Creates a new SolidClient.
     * @param executor executor service to which HTTP requests and response listeners are submitted
     */
    public SolidClient(ExecutorService executor) {
        this.httpClient = new HttpClient();
        this.executorService = executor;
        httpClient.setExecutor(this.executorService);
        addManaged(httpClient);
//        this.authenticator = new SolidOidcAuthenticator(clientMetadata, this.httpClient, this.executorService);
//        this.authenticator.configure(servletContextHandler);
//        this.authenticator.addAuthenticationCompleteHandler(this::setSession);
    }

//    public SolidClient(OIDCClientMetadata clientMetadata, ServletContextHandler servletContextHandler) {
//        this.httpClient = new HttpClient();
//        this.executorService = Executors.newCachedThreadPool();
//        this.executorService.submit(() -> LifeCycle.start(this.httpClient));
//        this.authenticator = new SolidOidcAuthenticator(clientMetadata, this.httpClient, this.executorService);
//        this.authenticator.configure(servletContextHandler);
//        this.authenticator.addAuthenticationCompleteHandler(this::setSession);
//    }
//
//    public SolidOidcAuthenticator getAuthenticator() {
//        return authenticator;
//    }
//
//    private synchronized void setSession(SolidOidcAuthenticatedSession session) {
//        this.session = session;
//    }

    /**
     * Gets the client's executor service.
     * @return an executor service
     */
    public ExecutorService getExecutorService() {
        return executorService;
    }

    /**
     * Performs a HEAD request on the resource located at the given URI.
     * @param identifier target URI for the request
     * @return HTTP headers from a successful response
     * @throws SolidFuseException the Solid server returned an error status code (4xx-5xx), or an error occurred while
     *                            awaiting a response or processing the server's response
     */
    public HttpFields head(URI identifier) throws SolidFuseException {
        try {
            log.debug("HEAD {}", identifier);
            ContentResponse response = httpClient.newRequest(identifier)
                    .method(HttpMethod.HEAD)
                    .send();

            log.debug("HEAD {} -> {} {}", identifier, response.getStatus(), response.getReason());
            return switch (response.getStatus()) {
                case HttpStatus.OK_200 -> response.getHeaders();
                case HttpStatus.NOT_FOUND_404, HttpStatus.GONE_410 ->
                    throw new NoSuchEntityException(identifier,
                            new HttpException(response.getStatus(), response.getContentAsString()));
                case HttpStatus.UNAUTHORIZED_401, HttpStatus.FORBIDDEN_403 ->
                    throw new PermissionDeniedException(identifier,
                            new HttpException(response.getStatus(), response.getContentAsString()));
                default -> throw new HttpException(response.getStatus(), response.getContentAsString());
            };
        } catch (InterruptedException | TimeoutException | ExecutionException e) {
            throw new SolidFuseNetworkException(e);
        }
    }

    /**
     * Performs a HEAD request on the given resource.
     * @param resource target resource for the request
     * @return HTTP headers from a successful response
     * @throws SolidFuseException the Solid server returned an error status code (4xx-5xx), or an error occurred while
     *                            awaiting a response or processing the server's response
     */
    public HttpFields head(SolidResource resource) throws SolidFuseException {
        return head(resource.getIdentifier());
    }

    /**
     * Retrieves the given RDF source from the Solid server.
     * @param resource target RDF source for the request
     * @return a successful response
     * @throws SolidFuseException the Solid server returned an error status code (4xx-5xx), or an error occurred while
     *                            awaiting a response or processing the server's response
     */
    public SolidClient.Response<Model> getModel(SolidRDFSource resource) throws SolidFuseException {
        InputStreamResponseListener listener = new InputStreamResponseListener();
        try {
            Request request = httpClient.newRequest(resource.getIdentifier())
                    .method(HttpMethod.GET)
                    .accept("text/turtle");
            log.debug("{}\n{}", request, request.getHeaders().asString());
            request.send(listener);
            org.eclipse.jetty.client.Response response = listener.get(5, TimeUnit.SECONDS);

            log.debug("{} -> {}\n{}", request, response, response.getHeaders().asString());
            return switch (response.getStatus()) {
                case HttpStatus.OK_200 -> {
                    Model model = ModelFactory.createDefaultModel();
                    try (InputStream in = listener.getInputStream()) {
                        RDFDataMgr.read(model, in, resource.getIdentifier().toString(), Lang.TURTLE);
                    } catch (RiotException e) {
                        throw new InvalidResourceException("RDF source at " +  resource.getIdentifier() + " is invalid", e);
                    }
                    log.debug("GET {} -> {}", resource.getIdentifier(), model);
                    yield new Response<>(model, response.getHeaders());
                }
                case HttpStatus.NOT_FOUND_404, HttpStatus.GONE_410 ->
                        throw new NoSuchEntityException(resource.getIdentifier(),
                                new HttpException(response.getStatus(), response.getReason()));
                case HttpStatus.UNAUTHORIZED_401, HttpStatus.FORBIDDEN_403 ->
                        throw new PermissionDeniedException(resource.getIdentifier(),
                                new HttpException(response.getStatus(), response.getReason()));
                default -> throw new HttpException(response.getStatus(), response.getReason());
            };
        } catch (IOException | InterruptedException | TimeoutException | ExecutionException e) {
            throw new SolidFuseNetworkException(e);
        }
    }

    /**
     * Retrieves the given non-RDF source from the Solid server.
     * @param resource target non-RDF source for the request
     * @return a successful response
     * @throws SolidFuseException the Solid server returned an error status code (4xx-5xx), or an error occurred while
     *                            awaiting a response or processing the server's response
     */
    public SolidClient.Response<InputStream> get(SolidResource resource) throws SolidFuseException {
        InputStreamResponseListener listener = new InputStreamResponseListener();
        try {
            Request request = httpClient.newRequest(resource.getIdentifier())
                    .method(HttpMethod.GET);
            log.debug("{}\n{}", request, request.getHeaders().asString());
            request.send(listener);
            org.eclipse.jetty.client.Response response = listener.get(5, TimeUnit.SECONDS);

            log.debug("{} -> {} {}\n{}",
                    request, response.getStatus(), response.getReason(), response.getHeaders().asString());
            return switch (response.getStatus()) {
                case HttpStatus.OK_200 -> new Response<>(listener.getInputStream(), response.getHeaders());
                case HttpStatus.NOT_FOUND_404, HttpStatus.GONE_410 ->
                        throw new NoSuchEntityException(resource.getIdentifier(),
                                new HttpException(response.getStatus(), response.getReason()));
                case HttpStatus.UNAUTHORIZED_401, HttpStatus.FORBIDDEN_403 ->
                        throw new PermissionDeniedException(resource.getIdentifier(),
                                new HttpException(response.getStatus(), response.getReason()));
                default -> throw new HttpException(response.getStatus(), response.getReason());
            };
        } catch (IOException | InterruptedException | TimeoutException | ExecutionException e) {
            throw new SolidFuseNetworkException(e);
        }
    }

    /**
     * Retrieves the given non-RDF source from the Solid server.
     * @param resource target non-RDF source for the request
     * @return a successful response
     * @throws SolidFuseException the Solid server returned an error status code (4xx-5xx), or an error occurred while
     *                            awaiting a response or processing the server's response
     */
    public SolidClient.Response<InputStream> get(SolidResource resource, long offset, long length) throws SolidFuseException {
        InputStreamResponseListener listener = new InputStreamResponseListener();
        try {
            Request request = httpClient.newRequest(resource.getIdentifier())
                    .method(HttpMethod.GET)
                    .headers(headers ->
                            headers.put(HttpHeader.RANGE, String.format("bytes=%d-%d", offset, offset + length - 1)));
            log.debug("{}\n{}", request, request.getHeaders().asString());
            request.send(listener);
            org.eclipse.jetty.client.Response response = listener.get(5, TimeUnit.SECONDS);
            log.debug("{} -> {} {}\n{}",
                    request, response.getStatus(), response.getReason(), response.getHeaders().asString());
            return switch (response.getStatus()) {
                case HttpStatus.PARTIAL_CONTENT_206 ->
                        new Response<>(listener.getInputStream(), response.getHeaders(),
                                parseContentRange(response.getHeaders().get(HttpHeader.CONTENT_RANGE)));
                case HttpStatus.OK_200 -> new Response<>(listener.getInputStream(), response.getHeaders());
                case HttpStatus.NOT_FOUND_404, HttpStatus.GONE_410 ->
                        throw new NoSuchEntityException(resource.getIdentifier(),
                                new HttpException(response.getStatus(), response.getReason()));
                case HttpStatus.UNAUTHORIZED_401, HttpStatus.FORBIDDEN_403 ->
                        throw new PermissionDeniedException(resource.getIdentifier(),
                                new HttpException(response.getStatus(), response.getReason()));
                default -> throw new HttpException(response.getStatus(), response.getReason());
            };
        } catch (IOException | InterruptedException | TimeoutException | ExecutionException e) {
            throw new SolidFuseNetworkException(e);
        }
    }

    private static Range parseContentRange(String contentRange) throws ParseException {
        Matcher matcher = BYTE_RANGE_PATTERN.matcher(contentRange);
        if (!matcher.find()) {
            throw new ParseException("Invalid Content-Range header in response: " + contentRange);
        }

        long start = Long.parseUnsignedLong(matcher.group(1));
        long end = Long.parseUnsignedLong(matcher.group(2));
        String fullLengthString = matcher.group(3);
        if ("*".contains(fullLengthString)) {
            return new Range(start, end, OptionalLong.empty());
        }
        long fullLength = Long.parseUnsignedLong(matcher.group(3));
        return new Range(start, end, OptionalLong.of(fullLength));
    }

}
