package io.prosperr.assignment.config;

import io.prosperr.assignment.domain.OwnerChange;
import jakarta.annotation.PreDestroy;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import tools.jackson.databind.json.JsonMapper;

/**
 * Tells the main app when a ticket changes hands, if {@code OWNER_CHANGE_WEBHOOK_URL} is set. Sent after the change is
 * saved, one at a time in order, off the request's thread. Three tries, then it's logged and dropped: the main app can
 * always ask {@code GET /tickets/{id}}.
 */
@Component
public class OwnerChangeWebhook {

    private static final Logger LOG = LoggerFactory.getLogger(OwnerChangeWebhook.class);
    private static final int TRIES = 3;
    private static final Duration TIMEOUT = Duration.ofSeconds(5);

    private final String url;
    private final String secret;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(TIMEOUT).build();
    private final JsonMapper json = JsonMapper.builder().build();
    private final ExecutorService sender = Executors.newSingleThreadExecutor();

    public OwnerChangeWebhook(
            @Value("${assignment.owner-change-webhook-url:}") String url,
            @Value("${assignment.owner-change-webhook-secret:}") String secret) {
        this.url = url.strip();
        this.secret = secret.strip();
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void on(OwnerChange change) {
        if (!url.isEmpty()) {
            sender.execute(() -> send(change));
        }
    }

    private void send(OwnerChange change) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("ticket_id", change.ticketId());
        body.put("client_id", change.clientId());
        body.put("agent_id", change.agentId());
        body.put("status", change.agentId() == null ? "in_queue" : "assigned");
        body.put("reason", change.reason());
        body.put("changed_at", change.at().toString());
        try {
            HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(url))
                    .timeout(TIMEOUT)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body)));
            if (!secret.isEmpty()) {
                request.header("X-Webhook-Secret", secret);
            }
            deliver(request.build(), change.ticketId());
        } catch (IllegalArgumentException badUrl) {
            LOG.warn("OWNER_CHANGE_WEBHOOK_URL isn't a usable address: {}", badUrl.getMessage());
        } catch (InterruptedException stopping) {
            Thread.currentThread().interrupt();
        }
    }

    private void deliver(HttpRequest request, String ticketId) throws InterruptedException {
        String problem = "";
        for (int attempt = 1; attempt <= TRIES; attempt++) {
            try {
                int status = http.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
                if (status < 300) {
                    return;
                }
                problem = "HTTP " + status;
            } catch (IOException e) {
                problem = e.toString();
            }
            if (attempt < TRIES) {
                Thread.sleep(attempt * 500L);
            }
        }
        LOG.warn("Couldn't tell the main app that {} changed hands: {}", ticketId, problem);
    }

    @PreDestroy
    void stop() throws InterruptedException {
        sender.shutdown();
        sender.awaitTermination(TIMEOUT.toSeconds(), TimeUnit.SECONDS);
    }
}
