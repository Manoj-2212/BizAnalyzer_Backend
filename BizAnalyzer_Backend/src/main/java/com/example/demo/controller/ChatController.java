package com.example.demo.controller;

import com.example.demo.analytics.AnalyticsService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/chat")
public class ChatController {

    @Value("${groq.api.key}")
    private String groqApiKey;

    @Value("${groq.api.model:llama-3.1-8b-instant}")
    private String groqModel;

    private static final Logger log = LoggerFactory.getLogger(ChatController.class);

    private final AnalyticsService analytics;

    public ChatController(AnalyticsService analytics) {
        this.analytics = analytics;
    }

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(20))
            .build();

    @PostMapping
    public ResponseEntity<Map<String, String>> chat(@RequestBody Map<String, Object> request) {
        try {
            Object rawMessage = request.get("message");
            String message = rawMessage == null ? "" : rawMessage.toString().trim();
            if (message.isEmpty()) {
                return ResponseEntity.badRequest().body(Map.of("error", "Message cannot be empty."));
            }

            ObjectNode payload = objectMapper.createObjectNode();
            payload.put("model", groqModel);
            payload.put("temperature", 0.4);
            payload.put("max_tokens", 1500);
            if (groqModel.contains("gpt-oss")) payload.put("reasoning_effort", "low");
            ArrayNode messages = payload.putArray("messages");

            ObjectNode system = messages.addObject();
            system.put("role", "system");
            system.put("content", "You are an expert AI business assistant for a small-business sales and profit analyzer. "
                    + "Help with sales strategies, inventory, pricing, profit, GST basics and business growth. "
                    + "Give clear, practical, concise answers in plain text or simple markdown lists, without tables. "
                    + "Amounts are in Indian rupees. Use the business figures below when they help, and say so when "
                    + "a question needs data that is not there. Never invent figures. For tax or legal matters, give "
                    + "general information and recommend checking with a qualified professional.\n\n"
                    + "BUSINESS FIGURES\n" + analytics.summary());

            Object rawHistory = request.get("history");
            if (rawHistory instanceof List<?> history) {
                int start = Math.max(0, history.size() - 10);
                for (int i = start; i < history.size(); i++) {
                    Object item = history.get(i);
                    if (!(item instanceof Map<?, ?> entry)) continue;
                    Object roleValue = entry.get("role");
                    Object contentValue = entry.get("content");
                    if (roleValue == null || contentValue == null) continue;
                    String role = roleValue.toString();
                    if (!role.equals("user") && !role.equals("assistant")) continue;
                    String content = contentValue.toString().trim();
                    if (content.isEmpty()) continue;
                    ObjectNode historyMessage = messages.addObject();
                    historyMessage.put("role", role);
                    historyMessage.put("content", content);
                }
            }

            ObjectNode userMessage = messages.addObject();
            userMessage.put("role", "user");
            userMessage.put("content", message);

            HttpRequest groqRequest = HttpRequest.newBuilder()
                    .uri(URI.create("https://api.groq.com/openai/v1/chat/completions"))
                    .timeout(Duration.ofSeconds(60))
                    .header("Authorization", "Bearer " + groqApiKey)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(payload)))
                    .build();

            HttpResponse<String> groqResponse = httpClient.send(
                    groqRequest, HttpResponse.BodyHandlers.ofString());

            JsonNode responseJson = objectMapper.readTree(groqResponse.body());
            if (groqResponse.statusCode() < 200 || groqResponse.statusCode() >= 300) {
                String detail = responseJson.path("error").path("message").asText(
                        "Groq request failed with HTTP " + groqResponse.statusCode());
                return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                        .body(Map.of("error", detail));
            }

            String answer = responseJson.path("choices").path(0)
                    .path("message").path("content").asText("").trim();
            if (answer.isEmpty()) {
                return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                        .body(Map.of("error", "Groq returned an empty response. Please try again."));
            }
            return ResponseEntity.ok(Map.of("response", answer));

        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            return ResponseEntity.status(HttpStatus.GATEWAY_TIMEOUT)
                    .body(Map.of("error", "The AI request was interrupted. Please try again."));
        } catch (Exception ex) {
            log.error("AI assistant request failed", ex);
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                    .body(Map.of("error", "The AI assistant is unavailable right now. Please try again."));
        }
    }
}
