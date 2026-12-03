package vn.rikkei.helpdesk.ai;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import vn.rikkei.helpdesk.common.BusinessException;

@Component
class LlmClient {
    private static final Logger log = LoggerFactory.getLogger(LlmClient.class);
    private final ObjectMapper mapper;
    private final String baseUrl;
    private final String key;
    private final String model;
    private final Duration timeout;
    private final HttpClient http;

    LlmClient(ObjectMapper mapper, @Value("${llm.base-url}") String baseUrl,
              @Value("${llm.api-key}") String key, @Value("${llm.model}") String model,
              @Value("${llm.timeout-seconds}") int seconds) {
        this.mapper = mapper;
        this.baseUrl = baseUrl;
        this.key = key;
        this.model = model;
        this.timeout = Duration.ofSeconds(seconds);
        this.http = HttpClient.newBuilder().connectTimeout(timeout).build();
    }

    String model() {
        return model;
    }

    JsonNode complete(String system, TriageRequest input) {
        if (key.isBlank()) throw unavailable("LLM_API_KEY chưa được đặt");
        try {
            var messages = List.of(Map.of("role", "system", "content", system),
                    Map.of("role", "user", "content", mapper.writeValueAsString(input)));
            String json = mapper.writeValueAsString(Map.of("model", model, "temperature", 0.2, "messages", messages));
            HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl.replaceFirst("/+$", "") + "/chat/completions"))
                    .timeout(timeout)
                    .header("Authorization", "Bearer " + key)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(json)).build();

            boolean retried429 = false;
            boolean retriedJson = false;
            while (true) {
                var response = send(request);
                if (response.statusCode() == 429 && !retried429) {
                    retried429 = true;
                    Thread.sleep(retryMillis(response));
                    continue;
                }
                if (response.statusCode() < 200 || response.statusCode() >= 300) {
                    throw unavailable("HTTP " + response.statusCode());
                }
                JsonNode result = parse(response.body());
                if (result != null) return result;
                if (retriedJson) {
                    throw new BusinessException(HttpStatus.BAD_GATEWAY, "AI_BAD_OUTPUT",
                            "AI trả kết quả không hợp lệ");
                }
                retriedJson = true;
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw unavailable("InterruptedException");
        } catch (IOException | IllegalArgumentException e) {
            throw unavailable(e.getClass().getSimpleName());
        }
    }

    private HttpResponse<String> send(HttpRequest request) throws InterruptedException {
        // Giới hạn cả thời gian đọc body nếu máy chủ đã gửi header rồi dừng.
        var pending = http.sendAsync(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        try {
            return pending.get(timeout.toMillis(), TimeUnit.MILLISECONDS);
        } catch (ExecutionException e) {
            throw unavailable(e.getCause().getClass().getSimpleName());
        } catch (TimeoutException e) {
            throw unavailable("TimeoutException");
        } finally {
            if (!pending.isDone()) pending.cancel(true);
        }
    }

    private long retryMillis(HttpResponse<?> response) {
        String value = response.headers().firstValue("Retry-After").orElse("1");
        try {
            return Math.min(3, Math.max(0, Long.parseLong(value))) * 1000;
        } catch (NumberFormatException e) {
            return 1000;
        }
    }

    private JsonNode parse(String body) {
        try {
            String content = mapper.readTree(body).path("choices").path(0).path("message")
                    .path("content").asText("").strip();
            int start = content.indexOf('{');
            if (start < 0 || content.startsWith("[")) return null;
            // Jackson đọc đối tượng đầu tiên và bỏ phần văn bản theo sau.
            JsonNode result = mapper.readTree(content.substring(start));
            return result.isObject() ? result : null;
        } catch (JsonProcessingException e) {
            return null;
        }
    }

    private BusinessException unavailable(String reason) {
        log.warn("AI_UNAVAILABLE - {}", reason);
        return new BusinessException(HttpStatus.SERVICE_UNAVAILABLE, "AI_UNAVAILABLE",
                "Dịch vụ AI tạm thời không phản hồi");
    }
}
