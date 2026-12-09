package io.prosperr.assignment.config;

import static org.assertj.core.api.Assertions.assertThat;

import com.sun.net.httpserver.HttpServer;
import io.prosperr.assignment.domain.OwnerChange;
import io.prosperr.assignment.support.TestTimes;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class OwnerChangeWebhookTest {

    @Test
    void postsTheNewOwnerWithTheSecretAndTriesAgainAfterAFailure() throws IOException, InterruptedException {
        BlockingQueue<String> received = new LinkedBlockingQueue<>();
        AtomicInteger calls = new AtomicInteger();
        HttpServer mainApp = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        mainApp.createContext("/hook", exchange -> {
            String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            boolean first = calls.incrementAndGet() == 1;
            if (!first) {
                received.add(exchange.getRequestHeaders().getFirst("X-Webhook-Secret") + " " + body);
            }
            exchange.sendResponseHeaders(first ? 500 : 204, -1);
            exchange.close();
        });
        mainApp.start();
        try {
            OwnerChangeWebhook webhook = new OwnerChangeWebhook(
                    "http://127.0.0.1:" + mainApp.getAddress().getPort() + "/hook", "s3cret");

            webhook.on(new OwnerChange("ACME-1", "acme", "ravi", "re-assigned", TestTimes.MONDAY_10AM));

            assertThat(received.poll(10, TimeUnit.SECONDS))
                    .startsWith("s3cret ")
                    .contains("\"ticket_id\":\"ACME-1\"", "\"agent_id\":\"ravi\"", "\"status\":\"assigned\"");
        } finally {
            mainApp.stop(0);
        }
    }
}
