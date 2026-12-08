package com.liuzhihang.doc.view.utils;

import com.intellij.openapi.diagnostic.Logger;
import com.intellij.openapi.progress.ProcessCanceledException;
import com.intellij.openapi.progress.ProgressManager;
import com.intellij.openapi.progress.ProgressIndicator;
import com.intellij.util.concurrency.AppExecutorUtil;
import com.intellij.util.net.JdkProxyProvider;
import com.liuzhihang.doc.view.DocViewBundle;
import org.apache.commons.lang3.StringUtils;
import org.apache.http.Header;
import org.apache.http.HttpHost;
import org.apache.http.HttpResponse;
import org.apache.http.HttpStatus;
import org.apache.http.NameValuePair;
import org.apache.http.client.config.RequestConfig;
import org.apache.http.client.methods.HttpEntityEnclosingRequestBase;
import org.apache.http.client.methods.HttpGet;
import org.apache.http.client.methods.HttpPost;
import org.apache.http.client.methods.HttpPut;
import org.apache.http.client.methods.HttpRequestBase;
import org.apache.http.client.utils.URIBuilder;
import org.apache.http.entity.StringEntity;
import org.apache.http.impl.client.HttpClientBuilder;
import org.apache.http.util.EntityUtils;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.MalformedURLException;
import java.net.Proxy;
import java.net.URI;
import java.net.URLEncoder;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

/** HTTP requests for platform integrations, translation providers and model endpoints. */
public final class HttpUtils {
    private static final Logger LOGGER = Logger.getInstance(HttpUtils.class);
    private static final int TRANSLATION_TIMEOUT_MS = 1000;
    private static final long TOTAL_REQUEST_TIMEOUT_NANOS = TimeUnit.SECONDS.toNanos(30);
    private static final RequestConfig REQUEST_CONFIG = RequestConfig.custom()
            .setConnectTimeout(10_000)
            .setConnectionRequestTimeout(10_000)
            .setSocketTimeout(30_000)
            .build();

    private HttpUtils() { }

    public static String get(String url) throws Exception {
        return get(url, null, null);
    }

    public static String get(String url, List<NameValuePair> parameters, List<Header> headers) throws Exception {
        return executePlatform(new HttpGet(uri(url, parameters)), headers);
    }

    public static String post(String url, String json) throws Exception {
        return post(url, json, null);
    }

    public static String post(String url, String json, List<Header> headers) throws Exception {
        return sendPlatformJson(new HttpPost(uri(url, null)), json, headers);
    }

    public static String put(String url, String json, List<Header> headers) throws Exception {
        return sendPlatformJson(new HttpPut(uri(url, null)), json, headers);
    }

    private static String sendPlatformJson(HttpEntityEnclosingRequestBase request, String json, List<Header> headers)
            throws Exception {
        request.setEntity(new StringEntity(json, StandardCharsets.UTF_8));
        request.setHeader("Charset", "UTF-8");
        request.setHeader("Content-Type", "application/json");
        return executePlatform(request, headers);
    }

    private static URI uri(String url, List<NameValuePair> parameters) throws Exception {
        ProgressManager.checkCanceled();
        try {
            URIBuilder builder = new URIBuilder(url);
            if (parameters != null && !parameters.isEmpty()) {
                builder.setParameters(parameters);
            }
            URI uri = builder.build();
            boolean supportedScheme = "http".equalsIgnoreCase(uri.getScheme())
                    || "https".equalsIgnoreCase(uri.getScheme());
            if (uri.getHost() == null || !supportedScheme) {
                throw new IllegalArgumentException();
            }
            return uri;
        } catch (URISyntaxException | IllegalArgumentException exception) {
            throw new Exception(DocViewBundle.message("notify.http.invalid.url"));
        }
    }

    private static String executePlatform(HttpRequestBase request, List<Header> headers) throws Exception {
        ProgressManager.checkCanceled();
        ProgressIndicator indicator = ProgressManager.getInstance().getProgressIndicator();
        long startedAt = System.nanoTime();
        // Socket timeout only limits idle reads: a server can otherwise keep this
        // request alive forever by sending occasional chunks. Abort the socket for
        // both cancellation and a complete-request deadline, including body reads.
        ScheduledFuture<?> watchdog = AppExecutorUtil.getAppScheduledExecutorService().scheduleWithFixedDelay(() -> {
            if ((indicator != null && indicator.isCanceled()) || deadlineReached(startedAt)) {
                request.abort();
            }
        }, 100, 100, TimeUnit.MILLISECONDS);
        try {
            if (headers != null) {
                headers.forEach(request::addHeader);
            }
            var client = HttpClientBuilder.create().setDefaultRequestConfig(REQUEST_CONFIG)
                    .disableAutomaticRetries().disableRedirectHandling();
            String body = execute(client, request, response -> {
                ProgressManager.checkCanceled();
                int code = response.getStatusLine().getStatusCode();
                if (code < HttpStatus.SC_OK || code >= HttpStatus.SC_MULTIPLE_CHOICES) {
                    throw new HttpStatusException(code);
                }
                return readBody(response);
            });
            ProgressManager.checkCanceled();
            if (deadlineReached(startedAt)) {
                throw new IOException();
            }
            return body;
        } catch (HttpStatusException exception) {
            throw new HttpStatusException(exception.getStatusCode());
        } catch (ProcessCanceledException exception) {
            throw exception;
        } catch (IOException | IllegalArgumentException exception) {
            // abort() unblocks execute()/EntityUtils with IOException. Preserve
            // cancellation as control flow instead of converting it to upload failure.
            if (indicator != null && indicator.isCanceled()) {
                throw new ProcessCanceledException();
            }
            // Transport exceptions can contain a URL, credentials or remote response text.
            throw new Exception(DocViewBundle.message("notify.http.network"));
        } finally {
            watchdog.cancel(false);
            request.releaseConnection();
        }
    }

    private static boolean deadlineReached(long startedAt) {
        return System.nanoTime() - startedAt >= TOTAL_REQUEST_TIMEOUT_NANOS;
    }

    public static String getTranslation(String url) {
        return getTranslation(url, TRANSLATION_TIMEOUT_MS);
    }

    public static String getTranslation(String url, int timeout) {
        return getTranslation(url, timeout, timeout);
    }

    public static String getTranslation(String url, int connectTimeout, int socketTimeout) {
        if (StringUtils.isBlank(url)) {
            return null;
        }
        try {
            return execute(translationClient(url, connectTimeout, socketTimeout), new HttpGet(url),
                    response -> response.getEntity() == null ? null : readBody(response));
        } catch (Exception e) {
            logTranslationFailure(e);
            return null;
        }
    }

    public static String getTranslation(String url, Map<String, Object> params, int timeout) {
        if (StringUtils.isBlank(url)) {
            return null;
        }
        String query = params.entrySet().stream()
                .map(e -> e.getKey() + "=" + encode(String.valueOf(e.getValue())))
                .collect(Collectors.joining("&"));
        return getTranslation(url + (url.contains("?") ? "&" : "?") + query, timeout);
    }

    public static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    public static String postTranslation(String url, Map<String, String> headers, String body) {
        return postTranslation(url, headers, body, TRANSLATION_TIMEOUT_MS);
    }

    public static String postTranslation(String url, Map<String, String> headers, String body, int timeout) {
        if (StringUtils.isBlank(url)) {
            return null;
        }
        try {
            return postResponse(url, headers, body, timeout).body();
        } catch (IOException e) {
            logTranslationFailure(e);
            return null;
        }
    }

    public static String postTranslationJson(String url, Map<String, String> headers, String body) {
        return postTranslationJson(url, headers, body, TRANSLATION_TIMEOUT_MS);
    }

    public static String postTranslationJson(String url, Map<String, String> headers, String body, int timeout) {
        var jsonHeaders = headers == null ? new HashMap<String, String>() : new HashMap<>(headers);
        jsonHeaders.put("Content-Type", "application/json;charset=utf-8");
        return postTranslation(url, jsonHeaders, body, timeout);
    }

    public record PostResponse(int status, String body) {}

    /** Model providers inspect the status and error body themselves. */
    public static PostResponse postResponse(String url, Map<String, String> headers, String body, int timeout)
            throws IOException {
        var client = translationClient(url, timeout, timeout);
        HttpPost request = new HttpPost(url);
        if (headers != null) {
            headers.forEach(request::addHeader);
        }
        request.setEntity(new StringEntity(body, StandardCharsets.UTF_8));
        return execute(client, request, response -> new PostResponse(response.getStatusLine().getStatusCode(),
                readBody(response)));
    }

    private static HttpClientBuilder translationClient(String url, int connectTimeout, int socketTimeout)
            throws MalformedURLException {
        var config = RequestConfig.custom().setConnectTimeout(connectTimeout).setSocketTimeout(socketTimeout);
        URI target;
        try {
            target = new URI(url);
        } catch (URISyntaxException e) {
            throw new MalformedURLException("Invalid translation URL");
        }
        if (target.getHost() == null || !("http".equalsIgnoreCase(target.getScheme())
                || "https".equalsIgnoreCase(target.getScheme()))) {
            throw new MalformedURLException("Invalid translation URL");
        }
        if (!isLoopback(target.getHost())) {
            List<Proxy> proxies = JdkProxyProvider.getInstance().getProxySelector().select(target);
            if (proxies != null) {
                for (Proxy proxy : proxies) {
                    if (proxy != null && proxy.type() != Proxy.Type.DIRECT) {
                        var address = (InetSocketAddress) proxy.address();
                        config.setProxy(new HttpHost(address.getHostName(), address.getPort()));
                    }
                }
            }
        }
        return HttpClientBuilder.create().setDefaultRequestConfig(config.build());
    }

    public static boolean isLoopback(String host) {
        return host != null && ("localhost".equalsIgnoreCase(host) || "[::1]".equals(host)
            || "[0:0:0:0:0:0:0:1]".equals(host) || host.matches("127(?:\\.\\d{1,3}){3}"));
    }

    private static void logTranslationFailure(Exception error) {
        LOGGER.warn("Translation HTTP request failed: " + error.getClass().getSimpleName());
    }

    @FunctionalInterface
    private interface ResponseReader<T, E extends Exception> {
        T read(HttpResponse response) throws E;
    }

    private static <T, E extends Exception> T execute(HttpClientBuilder builder, HttpRequestBase request,
                                                      ResponseReader<T, E> reader) throws IOException, E {
        try (var client = builder.build(); var response = client.execute(request)) {
            return reader.read(response);
        }
    }

    private static String readBody(HttpResponse response) throws IOException {
        return response.getEntity() == null ? "" : EntityUtils.toString(response.getEntity(), StandardCharsets.UTF_8);
    }

    public static final class HttpStatusException extends Exception {
        private final int statusCode;

        private HttpStatusException(int statusCode) {
            super(DocViewBundle.message("notify.http.status", statusCode));
            this.statusCode = statusCode;
        }

        public int getStatusCode() { return statusCode; }
    }
}
