package it.giuseppefrattura.garminservice.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import it.giuseppefrattura.garminservice.client.AiProviderClient;
import it.giuseppefrattura.garminservice.model.AiChatMessage;
import it.giuseppefrattura.garminservice.model.BodyMeasurement;
import it.giuseppefrattura.garminservice.repository.AiChatMessageRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Conversational AI fitness & nutrition coach plus meal photo macro estimator.
 */
@Service
public class AiCoachService {

    private static final Set<String> VALID_MODES = Set.of("GENERAL", "NUTRITION", "TRAINING");

    private final AiProviderClient aiClient;
    private final AiChatMessageRepository chatRepository;
    private final NutritionDiaryService nutritionService;
    private final NutritionAdvancedService nutritionAdvancedService;
    private final BodyMeasurementService measurementService;
    private final StrengthWorkoutService workoutService;
    private final SupplementService supplementService;
    private final ObjectMapper objectMapper;

    public AiCoachService(
            AiProviderClient aiClient,
            AiChatMessageRepository chatRepository,
            NutritionDiaryService nutritionService,
            NutritionAdvancedService nutritionAdvancedService,
            BodyMeasurementService measurementService,
            StrengthWorkoutService workoutService,
            SupplementService supplementService,
            ObjectMapper objectMapper) {
        this.aiClient = aiClient;
        this.chatRepository = chatRepository;
        this.nutritionService = nutritionService;
        this.nutritionAdvancedService = nutritionAdvancedService;
        this.measurementService = measurementService;
        this.workoutService = workoutService;
        this.supplementService = supplementService;
        this.objectMapper = objectMapper;
    }

    public Map<String, Object> getStatus() {
        Map<String, Object> status = new LinkedHashMap<>();
        String provider = aiClient.getProvider();
        status.put("configured", aiClient.isConfigured());
        status.put("provider", (provider == null || provider.isEmpty()) ? null : provider);
        status.put("model", aiClient.isConfigured() ? aiClient.getModel() : null);
        return status;
    }

    @Transactional(readOnly = true)
    public List<AiChatMessage> getHistory() {
        List<AiChatMessage> recent = new java.util.ArrayList<>(chatRepository.findTop30ByOrderByCreatedAtDescIdDesc());
        Collections.reverse(recent);
        return recent;
    }

    @Transactional
    public void clearHistory() {
        chatRepository.deleteAll();
    }

    @Transactional
    public Map<String, Object> chat(String message, String coachMode) {
        if (message == null || message.trim().isEmpty()) {
            throw new IllegalArgumentException("Message is required.");
        }
        String trimmedMsg = message.trim();
        if (trimmedMsg.length() > 2000) {
            throw new IllegalArgumentException("Message cannot exceed 2000 characters.");
        }
        String mode = (coachMode != null && !coachMode.isBlank())
                ? coachMode.trim().toUpperCase(Locale.ROOT) : "GENERAL";
        if (!VALID_MODES.contains(mode)) {
            mode = "GENERAL";
        }
        if (!aiClient.isConfigured()) {
            throw new IllegalStateException("AI Coach non configurato: imposta AI_PROVIDER e AI_API_KEY (o AI_BASE_URL per Ollama locale).");
        }

        String contextSummary = buildLiveContextSummary();
        String systemPrompt = switch (mode) {
            case "NUTRITION" -> "Sei un coach nutrizionale sportivo preciso e pratico. Rispondi in italiano basandoti sui dati reali dell'utente:\n" + contextSummary;
            case "TRAINING" -> "Sei un preparatore atletico e coach di forza/endurance. Rispondi in italiano basandoti sui dati reali dell'utente:\n" + contextSummary;
            default -> "Sei un personal trainer e nutrition coach self-hosted. Rispondi in italiano in modo chiaro e azionabile usando i dati reali dell'utente:\n" + contextSummary;
        };

        String reply = aiClient.generate(systemPrompt, trimmedMsg, null, null);

        AiChatMessage userEntry = new AiChatMessage();
        userEntry.setRole("USER");
        userEntry.setCoachMode(mode);
        userEntry.setContent(trimmedMsg.length() > 4000 ? trimmedMsg.substring(0, 4000) : trimmedMsg);
        chatRepository.save(userEntry);

        AiChatMessage assistantEntry = new AiChatMessage();
        assistantEntry.setRole("ASSISTANT");
        assistantEntry.setCoachMode(mode);
        assistantEntry.setContent(reply.length() > 4000 ? reply.substring(0, 4000) : reply);
        chatRepository.save(assistantEntry);

        return Map.of(
                "reply", reply,
                "coachMode", mode,
                "provider", aiClient.getProvider(),
                "model", aiClient.getModel()
        );
    }

    public Map<String, Object> analyzeMealPhoto(String imageBase64, String mimeType, String hint) {
        if (imageBase64 == null || imageBase64.isBlank()) {
            throw new IllegalArgumentException("Image payload is required.");
        }
        if (!aiClient.isConfigured()) {
            throw new IllegalStateException("AI Coach non configurato: imposta AI_PROVIDER e AI_API_KEY per analizzare foto.");
        }

        String cleanBase64 = imageBase64.contains(",") ? imageBase64.substring(imageBase64.indexOf(',') + 1).trim() : imageBase64.trim();
        String systemPrompt = "Sei un nutrizionista. Analizza la foto del pasto e restituisci SOLO un oggetto JSON valido (nessun markdown o testo extra) "
                + "con chiavi esatte: foodName (string), servingGrams (number), caloriesKcal (number), proteinG (number), carbsG (number), fatG (number), notes (string).";
        String userPrompt = (hint != null && !hint.isBlank())
                ? "Contesto utente: " + hint.trim() + ". Stima porzione e macronutrienti."
                : "Stima alimento, porzione in grammi e macronutrienti visibili nel piatto.";

        String rawReply = aiClient.generate(systemPrompt, userPrompt, cleanBase64, mimeType);
        return parseMealJson(rawReply);
    }

    @SuppressWarnings("unchecked")
    private String buildLiveContextSummary() {
        StringBuilder sb = new StringBuilder();
        try {
            Map<String, Object> daily = nutritionService.getDailySummary(LocalDate.now());
            sb.append("- Diario oggi (").append(daily.get("date")).append("): ")
                    .append("totals=").append(daily.get("totals"))
                    .append(", remaining=").append(daily.get("remaining")).append("\n");
        } catch (Exception ignored) {}

        try {
            Map<String, Object> tdee = nutritionAdvancedService.getAdaptiveTdee(28);
            sb.append("- TDEE adattivo 28gg: estimatedTdeeKcal=").append(tdee.get("estimatedTdeeKcal"))
                    .append(", avgDailyCalories=").append(tdee.get("avgDailyCalories"))
                    .append(", weightChangeKg=").append(tdee.get("weightChangeKg")).append("\n");
        } catch (Exception ignored) {}

        try {
            List<BodyMeasurement> meas = measurementService.getAllOrderedByDate();
            if (!meas.isEmpty()) {
                BodyMeasurement last = meas.get(meas.size() - 1);
                sb.append("- Ultima misurazione corporea (").append(last.getMeasurementDate()).append("): ")
                        .append("peso=").append(last.getWeightKg()).append("kg, addome=").append(last.getAbdomenCm()).append("cm\n");
            }
        } catch (Exception ignored) {}

        try {
            Map<String, Object> supp = supplementService.getDailyOverview(LocalDate.now());
            sb.append("- Integratori oggi: stats=").append(supp.get("stats")).append("\n");
        } catch (Exception ignored) {}

        try {
            var lastWorkout = workoutService.getLastStrengthWorkout();
            if (lastWorkout != null && !lastWorkout.isError() && lastWorkout.data() != null) {
                var data = lastWorkout.data();
                sb.append("- Ultimo allenamento forza: ").append(data.activityName())
                        .append(" il ").append(data.startTimeLocal()).append("\n");
            }
        } catch (Exception ignored) {}

        return sb.length() == 0 ? "Nessun dato recente ancora registrato." : sb.toString();
    }

    private Map<String, Object> parseMealJson(String raw) {
        String cleaned = raw.trim();
        int firstBrace = cleaned.indexOf('{');
        int lastBrace = cleaned.lastIndexOf('}');
        if (firstBrace >= 0 && lastBrace > firstBrace) {
            cleaned = cleaned.substring(firstBrace, lastBrace + 1);
        }
        try {
            Map<String, Object> parsed = objectMapper.readValue(cleaned, new TypeReference<>() {});
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("foodName", parsed.getOrDefault("foodName", "Pasto stimato da foto"));
            out.put("servingGrams", toNum(parsed.get("servingGrams"), 250.0));
            out.put("caloriesKcal", toNum(parsed.get("caloriesKcal"), 0.0));
            out.put("proteinG", toNum(parsed.get("proteinG"), 0.0));
            out.put("carbsG", toNum(parsed.get("carbsG"), 0.0));
            out.put("fatG", toNum(parsed.get("fatG"), 0.0));
            out.put("notes", parsed.getOrDefault("notes", "Stima AI da immagine"));
            return out;
        } catch (Exception ex) {
            Map<String, Object> fallback = new LinkedHashMap<>();
            fallback.put("foodName", "Pasto stimato da foto");
            fallback.put("servingGrams", 250.0);
            fallback.put("caloriesKcal", 0.0);
            fallback.put("proteinG", 0.0);
            fallback.put("carbsG", 0.0);
            fallback.put("fatG", 0.0);
            fallback.put("notes", raw.length() > 350 ? raw.substring(0, 350) : raw);
            return fallback;
        }
    }

    private static double toNum(Object v, double def) {
        if (v instanceof Number n) return Math.round(n.doubleValue() * 10.0) / 10.0;
        if (v instanceof String s) {
            try { return Math.round(Double.parseDouble(s.trim()) * 10.0) / 10.0; } catch (Exception ignored) {}
        }
        return def;
    }
}
