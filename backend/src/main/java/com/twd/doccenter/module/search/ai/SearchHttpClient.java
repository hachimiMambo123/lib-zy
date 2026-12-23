package com.twd.doccenter.module.search.ai;

import com.fasterxml.jackson.databind.*;
import com.twd.doccenter.config.properties.AiSearchProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import java.net.URI;
import java.net.http.*;
import java.nio.ByteBuffer;
import java.time.Duration;
import java.io.ByteArrayOutputStream;
import java.util.*;
import java.util.concurrent.*;

@Component
@RequiredArgsConstructor
@Slf4j
public class SearchHttpClient {
    private final AiSearchProperties properties;
    private final ObjectMapper json;
    private final HttpClient client = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();
    public static URI validateEndpoint(String value, boolean cloud) {
        try {
            URI uri = URI.create(value);
            String host = uri.getHost();
            boolean local = List.of("localhost","127.0.0.1","[::1]","::1").contains(host == null ? "" : host);
            if (host == null || uri.getUserInfo()!=null || uri.getFragment()!=null || cloud && uri.getQuery()!=null
                    || !("https".equals(uri.getScheme()) || "http".equals(uri.getScheme()) && (!cloud || local)))
                throw new IllegalArgumentException();
            return uri;
        } catch (Exception ex) { throw new SearchProviderException("invalid_endpoint"); }
    }
    public JsonNode send(String endpoint, String method, Object body, String key, boolean cloud) {
        long started = System.nanoTime();
        String provider = cloud ? "cloud" : "qdrant";
        String result = "provider_unavailable";
        try {
            URI uri = validateEndpoint(endpoint,cloud);
            HttpRequest.Builder request = HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(properties.getTimeoutSeconds()))
                    .header("Content-Type","application/json");
            if (key != null && !key.isBlank()) request.header(cloud ? "Authorization" : "api-key",cloud ? "Bearer " + key : key);
            request.method(method, body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofByteArray(json.writeValueAsBytes(body)));
            HttpResponse<byte[]> response = client.send(request.build(), info -> new LimitedSubscriber());
            if (response.statusCode()==404 && !cloud) {
                result = "missing";
                return json.createObjectNode().put("missing",true);
            }
            if (response.statusCode()<200 || response.statusCode()>=300) throw new SearchProviderException("provider_http_error");
            result = "success";
            return json.readTree(response.body());
        } catch (SearchProviderException ex) {
            result = ex.getMessage();
            throw ex;
        }
        catch (Exception ex) {
            if (ex instanceof InterruptedException) Thread.currentThread().interrupt();
            throw new SearchProviderException("provider_unavailable");
        } finally {
            log.info("智能检索外部请求 provider={} elapsedMs={} result={}", provider,
                    (System.nanoTime() - started) / 1_000_000, result);
        }
    }
    private static class LimitedSubscriber implements HttpResponse.BodySubscriber<byte[]> {
        private final CompletableFuture<byte[]> result = new CompletableFuture<>();
        private final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        private Flow.Subscription subscription;
        public CompletionStage<byte[]> getBody() { return result; }
        public void onSubscribe(Flow.Subscription s) { subscription=s; s.request(1); }
        public void onNext(List<ByteBuffer> buffers) {
            for (ByteBuffer buffer : buffers) {
                if (bytes.size()+buffer.remaining()>2*1024*1024) {
                    subscription.cancel(); result.completeExceptionally(new SearchProviderException("response_too_large")); return;
                }
                byte[] part=new byte[buffer.remaining()]; buffer.get(part); bytes.writeBytes(part);
            }
            subscription.request(1);
        }
        public void onError(Throwable ex) { result.completeExceptionally(new SearchProviderException("provider_unavailable")); }
        public void onComplete() { result.complete(bytes.toByteArray()); }
    }
}
