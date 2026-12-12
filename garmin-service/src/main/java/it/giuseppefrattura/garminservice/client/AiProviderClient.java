package it.giuseppefrattura.garminservice.client;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Unified BYOK / local LLM HTTP client supporting OpenAI-compatible (OpenAI, Ollama, LM Studio),
 * Google Gemini, and Anthropic Messages APIs without SDK bloat or secret logging.
 */
@Component
public class AiProviderClient {

    private static final Logger log = LoggerFactory.getLogger(AiProviderClient.class);

    private final RestClient restClient;
    private final String provider;
    private final String baseUrl;
    private final String apiKey;
    private final String model;

    @Autowired
    public AiProviderClient(
            @Value("${garmin.ai.provider:}") String provider,
            @Value("${garmin.ai.base-url:}") String baseUrl,
            @Value("${garmin.ai.api-key:}") String apiKey,
            @Value("${garmin.ai.model:}") String model) {
        this.provider = normalize(provider).toLowerCase(Locale.ROOT);
        this.baseUrl = resolveBaseUrl(this.provider, normalize(baseUrl));
        this.apiKey = normalize(apiKey);
        this.model = resolveModel(this.provider, normalize(model));

        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(5000);
        factory.setReadTimeout(30000);
        this.restClient = RestClient.builder()
                .baseUrl(this.baseUrl)
                .requestFactory(factory)
                .build();
    }

    AiProviderClient(RestClient restClient, String provider, String baseUrl, String apiKey, String model) {
        this.restClient = restClient;
        this.provider = normalize(provider).toLowerCase(Locale.ROOT);
        this.baseUrl = resolveBaseUrl(this.provider, normalize(baseUrl));
        this.apiKey = normalize(apiKey);
        this.model = resolveModel(this.provider, normalize(model));
    }

    public boolean isConfigured() {
        if (provider.isEmpty()) {
            return false;
        }
        if ("ollama".equals(provider) || "openai-compatible".equals(provider)) {
            return !baseUrl.isEmpty();
        }
        return !apiKey.isEmpty();
    }

    public String getProvider() {
        return provider;
    }

    public String getModel() {
        return model;
    }

    public String generate(String systemPrompt, String userPrompt, String imageBase64, String mimeType) {
        if (!isConfigured()) {
            throw new IllegalStateException("AI provider is not configured on server (AI_PROVIDER / AI_API_KEY).");
        }
        return switch (provider) {
            case "gemini" -> callGemini(systemPrompt, userPrompt, imageBase64, mimeType);
            case "anthropic" -> callAnthropic(systemPrompt, userPrompt, imageBase64, mimeType);
            default -> callOpenAiCompatible(systemPrompt, userPrompt, imageBase64, mimeType);
        };
    }

    private String callOpenAiCompatible(String systemPrompt, String userPrompt, String imageBase64, String mimeType) {
        List<Map<String, Object>> messages = new ArrayList<>();
        if (systemPrompt != null && !systemPrompt.isBlank()) {
            messages.add(Map.of("role", "system", "content", systemPrompt));
        }
        if (imageBase64 != null && !imageBase64.isBlank()) {
            String safeMime = (mimeType != null && !mimeType.isBlank()) ? mimeType : "image/jpeg";
            List<Map<String, Object>> parts = List.of(
                    Map.of("type", "text", "text", userPrompt),
                    Map.of("type", "image_url", "image_url", Map.of("url", "data:" + safeMime + ";base64," + imageBase64))
            );
            messages.add(Map.of("role", "user", "content", parts));
        } else {
            messages.add(Map.of("role", "user", "content", userPrompt));
        }

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", model);
        body.put("messages", messages);
        body.put("temperature", 0.3);

        RestClient.RequestBodySpec spec = restClient.post()
                .uri("/chat/completions")
                .contentType(MediaType.APPLICATION_JSON);
        if (!apiKey.isEmpty()) {
            spec.header("Authorization", "Bearer " + apiKey);
        }

        Map<String, Object> response = spec.body(body)
                .retrieve()
                .body(new ParameterizedTypeReference<>() {});

        if (response != null && response.get("choices") instanceof List<?> choices && !choices.isEmpty()) {
            if (choices.get(0) instanceof Map<?, ?> first
                    && first.get("message") instanceof Map<?, ?> msg
                    && msg.get("content") instanceof String text) {
                return text;
            }
        }
        log.warn("Empty completion returned by provider {}", provider);
        throw new IllegalStateException("AI provider returned an empty response.");
    }

    private String callGemini(String systemPrompt, String userPrompt, String imageBase64, String mimeType) {
        List<Map<String, Object>> parts = new ArrayList<>();
        String combined = (systemPrompt != null && !systemPrompt.isBlank())
                ? systemPrompt + "\n\n" + userPrompt : userPrompt;
        parts.add(Map.of("text", combined));
        if (imageBase64 != null && !imageBase64.isBlank()) {
            String safeMime = (mimeType != null && !mimeType.isBlank()) ? mimeType : "image/jpeg";
            parts.add(Map.of("inline_data", Map.of("mime_type", safeMime, "data", imageBase64)));
        }

        Map<String, Object> body = Map.of("contents", List.of(Map.of("parts", parts)));
        Map<String, Object> response = restClient.post()
                .uri("/v1beta/models/{model}:generateContent?key={key}", model, apiKey)
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .body(new ParameterizedTypeReference<>() {});

        if (response != null && response.get("candidates") instanceof List<?> candidates && !candidates.isEmpty()) {
            if (candidates.get(0) instanceof Map<?, ?> c
                    && c.get("content") instanceof Map<?, ?> content
                    && content.get("parts") instanceof List<?> respParts
                    && !respParts.isEmpty()
                    && respParts.get(0) instanceof Map<?, ?> part0
                    && part0.get("text") instanceof String text) {
                return text;
            }
        }
        log.warn("Empty completion returned by Gemini");
        throw new IllegalStateException("Gemini returned an empty response.");
    }

    private String callAnthropic(String systemPrompt, String userPrompt, String imageBase64, String mimeType) {
        List<Map<String, Object>> content = new ArrayList<>();
        if (imageBase64 != null && !imageBase64.isBlank()) {
            String safeMime = (mimeType != null && !mimeType.isBlank()) ? mimeType : "image/jpeg";
            content.add(Map.of(
                    "type", "image",
                    "source", Map.of("type", "base64", "media_type", safeMime, "data", imageBase64)
            ));
        }
        content.add(Map.of("type", "text", "text", userPrompt));

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", model);
        body.put("max_tokens", 1024);
        if (systemPrompt != null && !systemPrompt.isBlank()) {
            body.put("system", systemPrompt);
        }
        body.put("messages", List.of(Map.of("role", "user", "content", content)));

        Map<String, Object> response = restClient.post()
                .uri("/v1/messages")
                .header("x-api-key", apiKey)
                .header("anthropic-version", "2023-06-01")
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .body(new ParameterizedTypeReference<>() {});

        if (response != null && response.get("content") instanceof List<?> blocks && !blocks.isEmpty()) {
            if (blocks.get(0) instanceof Map<?, ?> first && first.get("text") instanceof String text) {
                return text;
            }
        }
        log.warn("Empty completion returned by Anthropic");
        throw new IllegalStateException("Anthropic returned an empty response.");
    }

    private static String normalize(String s) {
        return s != null ? s.trim() : "";
    }

    private static String resolveBaseUrl(String provider, String configured) {
        if (!configured.isEmpty()) {
            return configured;
        }
        return switch (provider) {
            case "gemini" -> "https://generativelanguage.googleapis.com";
            case "anthropic" -> "https://api.anthropic.com";
            case "ollama" -> "http://localhost:11434/v1";
            default -> "https://api.openai.com/v1";
        };
    }

    private static String resolveModel(String provider, String configured) {
        if (!configured.isEmpty()) {
            return configured;
        }
        return switch (provider) {
            case "gemini" -> "gemini-2.5-flash";
            case "anthropic" -> "claude-3-5-sonnet-latest";
            case "ollama" -> "llama3.2";
            default -> "gpt-4o-mini";
        };
    }
}
