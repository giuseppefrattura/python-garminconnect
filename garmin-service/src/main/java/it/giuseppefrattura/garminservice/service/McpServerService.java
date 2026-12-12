package it.giuseppefrattura.garminservice.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import it.giuseppefrattura.garminservice.dto.FoodLogEntryRequest;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Model Context Protocol (MCP) JSON-RPC 2.0 server exposing fitness, nutrition,
 * supplement, and body-measurement tools for external AI clients.
 */
@Service
public class McpServerService {

    public static final String PROTOCOL_VERSION = "2024-11-05";

    private final NutritionDiaryService nutritionDiaryService;
    private final NutritionAdvancedService nutritionAdvancedService;
    private final BodyMeasurementService measurementService;
    private final SupplementService supplementService;
    private final StrengthWorkoutService workoutService;
    private final RunningExtrasService runningExtrasService;
    private final ObjectMapper objectMapper;

    public McpServerService(
            NutritionDiaryService nutritionDiaryService,
            NutritionAdvancedService nutritionAdvancedService,
            BodyMeasurementService measurementService,
            SupplementService supplementService,
            StrengthWorkoutService workoutService,
            RunningExtrasService runningExtrasService,
            ObjectMapper objectMapper) {
        this.nutritionDiaryService = nutritionDiaryService;
        this.nutritionAdvancedService = nutritionAdvancedService;
        this.measurementService = measurementService;
        this.supplementService = supplementService;
        this.workoutService = workoutService;
        this.runningExtrasService = runningExtrasService;
        this.objectMapper = objectMapper;
    }

    public List<Map<String, Object>> listTools() {
        return List.of(
                toolDef("get_nutrition_daily", "Get daily calorie, macro, and meal log summary for a date (YYYY-MM-DD).",
                        Map.of("type", "object", "properties", Map.of("date", Map.of("type", "string")))),
                toolDef("log_food_entry", "Log a food item into the daily nutrition diary.",
                        Map.of("type", "object",
                                "required", List.of("mealType", "foodName", "servingGrams", "caloriesKcal"),
                                "properties", Map.of(
                                        "entryDate", Map.of("type", "string"),
                                        "mealType", Map.of("type", "string", "enum", List.of("BREAKFAST", "LUNCH", "DINNER", "SNACK")),
                                        "foodName", Map.of("type", "string"),
                                        "servingGrams", Map.of("type", "number"),
                                        "caloriesKcal", Map.of("type", "number"),
                                        "proteinG", Map.of("type", "number"),
                                        "carbsG", Map.of("type", "number"),
                                        "fatG", Map.of("type", "number")
                                ))),
                toolDef("get_body_measurements", "List chronological body circumference, weight, and blood pressure measurements.",
                        Map.of("type", "object", "properties", Map.of())),
                toolDef("get_supplements_daily", "Get active supplement stack and intake adherence logs for a date.",
                        Map.of("type", "object", "properties", Map.of("date", Map.of("type", "string")))),
                toolDef("get_adaptive_tdee", "Estimate adaptive TDEE from food diary calories and weight trend over N days.",
                        Map.of("type", "object", "properties", Map.of("days", Map.of("type", "integer")))),
                toolDef("get_latest_workouts_summary", "Get the latest synced or manual strength workout and muscle history.",
                        Map.of("type", "object", "properties", Map.of())),
                toolDef("get_running_overview", "Get running shoes mileage, running goals, and VO2 Max history.",
                        Map.of("type", "object", "properties", Map.of()))
        );
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> handleRpc(Map<String, Object> request) {
        if (request == null || !(request.get("method") instanceof String method)) {
            return rpcError(null, -32600, "Invalid Request");
        }
        Object id = request.get("id");
        Map<String, Object> params = request.get("params") instanceof Map<?, ?> p
                ? (Map<String, Object>) p : Map.of();

        return switch (method) {
            case "initialize" -> rpcResult(id, Map.of(
                    "protocolVersion", PROTOCOL_VERSION,
                    "capabilities", Map.of("tools", Map.of("listChanged", false)),
                    "serverInfo", Map.of("name", "garminfit-mcp", "version", "1.0.0")
            ));
            case "ping" -> rpcResult(id, Map.of());
            case "tools/list" -> rpcResult(id, Map.of("tools", listTools()));
            case "tools/call" -> handleToolCall(id, params);
            default -> rpcError(id, -32601, "Method not found: " + method);
        };
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> handleToolCall(Object id, Map<String, Object> params) {
        if (!(params.get("name") instanceof String toolName) || toolName.isBlank()) {
            return rpcError(id, -32602, "Tool name is required.");
        }
        Map<String, Object> args = params.get("arguments") instanceof Map<?, ?> a
                ? (Map<String, Object>) a : Map.of();

        try {
            Object data = executeTool(toolName, args);
            String json = objectMapper.writeValueAsString(data);
            return rpcResult(id, Map.of(
                    "content", List.of(Map.of("type", "text", "text", json)),
                    "isError", false
            ));
        } catch (IllegalArgumentException ex) {
            return rpcError(id, -32602, ex.getMessage());
        } catch (Exception ex) {
            return rpcResult(id, Map.of(
                    "content", List.of(Map.of("type", "text", "text", "Tool error: " + ex.getMessage())),
                    "isError", true
            ));
        }
    }

    private Object executeTool(String toolName, Map<String, Object> args) {
        return switch (toolName) {
            case "get_nutrition_daily" -> nutritionDiaryService.getDailySummary(parseDate(args.get("date")));
            case "log_food_entry" -> {
                LocalDate date = parseDate(args.get("entryDate"));
                FoodLogEntryRequest req = new FoodLogEntryRequest(
                        date != null ? date : LocalDate.now(),
                        stringArg(args.get("mealType")),
                        stringArg(args.get("foodName")),
                        null, null, "MCP",
                        decimalArg(args.get("servingGrams"), new BigDecimal("100")),
                        decimalArg(args.get("caloriesKcal"), BigDecimal.ZERO),
                        decimalArg(args.get("proteinG"), BigDecimal.ZERO),
                        decimalArg(args.get("carbsG"), BigDecimal.ZERO),
                        decimalArg(args.get("fatG"), BigDecimal.ZERO),
                        BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, null, "Logged via MCP"
                );
                yield nutritionDiaryService.addEntry(req);
            }
            case "get_body_measurements" -> measurementService.getAllOrderedByDate();
            case "get_supplements_daily" -> supplementService.getDailyOverview(parseDate(args.get("date")));
            case "get_adaptive_tdee" -> nutritionAdvancedService.getAdaptiveTdee(intArg(args.get("days"), 28));
            case "get_latest_workouts_summary" -> Map.of(
                    "lastWorkout", workoutService.getLastStrengthWorkout(),
                    "weeklyMuscleVolume", workoutService.getWorkoutHistory()
            );
            case "get_running_overview" -> runningExtrasService.getOverview();
            default -> throw new IllegalArgumentException("Unknown MCP tool: " + toolName);
        };
    }

    private static Map<String, Object> toolDef(String name, String description, Map<String, Object> schema) {
        Map<String, Object> def = new LinkedHashMap<>();
        def.put("name", name);
        def.put("description", description);
        def.put("inputSchema", schema);
        return def;
    }

    private static Map<String, Object> rpcResult(Object id, Object result) {
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("jsonrpc", "2.0");
        res.put("id", id);
        res.put("result", result);
        return res;
    }

    private static Map<String, Object> rpcError(Object id, int code, String message) {
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("jsonrpc", "2.0");
        res.put("id", id);
        res.put("error", Map.of("code", code, "message", message));
        return res;
    }

    private static LocalDate parseDate(Object raw) {
        if (raw instanceof String s && !s.isBlank()) {
            return LocalDate.parse(s.trim());
        }
        return null;
    }

    private static String stringArg(Object raw) {
        return raw != null ? raw.toString() : null;
    }

    private static int intArg(Object raw, int def) {
        if (raw instanceof Number n) return n.intValue();
        if (raw instanceof String s) {
            try { return Integer.parseInt(s.trim()); } catch (Exception ignored) {}
        }
        return def;
    }

    private static BigDecimal decimalArg(Object raw, BigDecimal def) {
        if (raw instanceof Number n) return BigDecimal.valueOf(n.doubleValue());
        if (raw instanceof String s && !s.isBlank()) {
            return new BigDecimal(s.trim());
        }
        return def;
    }
}
