package com.twd.doccenter.module.workflow.ai;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import com.twd.doccenter.config.properties.AiReviewProperties;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AiReviewModelClientTest {
    private HttpServer server;

    @AfterEach
    void stopServer() {
        if (server != null) server.stop(0);
    }

    @Test
    void callsChatCompletionsAndParsesStructuredResult() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/chat/completions", exchange -> {
            assertThat(exchange.getRequestHeaders().getFirst("Authorization")).isEqualTo("Bearer unit-test-key");
            String request = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            assertThat(request).contains("json_object", "unit test prompt");
            byte[] body = "{\"choices\":[{\"message\":{\"content\":\"{\\\"summary\\\":\\\"摘要\\\",\\\"hints\\\":[]}\"}}]}"
                    .getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
        var result = client().review("unit test prompt", 12L, 34L);
        assertThat(result.getSummary()).isEqualTo("摘要");
        assertThat(result.getHints()).isEmpty();
    }

    @Test
    void convertsRateLimitAndMalformedResponsesToSafeErrors() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/chat/completions", exchange -> {
            byte[] body = "{}".getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(429, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
        assertThatThrownBy(() -> client().review("prompt", 12L, 34L))
                .isInstanceOf(AiReviewException.class).hasMessageContaining("繁忙");
    }

    @Test
    void rejectsEmptyModelContentWithoutReturningSupplierPayload() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/chat/completions", exchange -> {
            byte[] body = "{\"choices\":[]}".getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
        assertThatThrownBy(() -> client().review("prompt", 12L, 34L))
                .isInstanceOf(AiReviewException.class).hasMessageContaining("未返回有效");
    }

    private AiReviewModelClient client() {
        AiReviewProperties properties = new AiReviewProperties();
        properties.setEnabled(true);
        properties.setEndpoint("http://127.0.0.1:" + server.getAddress().getPort() + "/chat/completions");
        properties.setApiKey("unit-test-key");
        properties.setModel("unit-test-model");
        properties.setConnectTimeoutSeconds(2);
        properties.setReadTimeoutSeconds(3);
        return new AiReviewModelClient(properties, new ObjectMapper());
    }
}
