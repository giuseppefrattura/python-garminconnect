package it.giuseppefrattura.garminservice.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import it.giuseppefrattura.garminservice.model.FoodLogEntry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class McpServerServiceTest {

    private NutritionDiaryService nutritionDiaryService;
    private McpServerService mcpService;

    @BeforeEach
    void setUp() {
        nutritionDiaryService = mock(NutritionDiaryService.class);
        mcpService = new McpServerService(
                nutritionDiaryService,
                mock(NutritionAdvancedService.class),
                mock(BodyMeasurementService.class),
                mock(SupplementService.class),
                mock(StrengthWorkoutService.class),
                mock(RunningExtrasService.class),
                new ObjectMapper()
        );
    }

    @Test
    @SuppressWarnings("unchecked")
    void initializeToolsListAndToolCallWork() {
        Map<String, Object> initRes = mcpService.handleRpc(Map.of("jsonrpc", "2.0", "id", 1, "method", "initialize"));
        Map<String, Object> initPayload = (Map<String, Object>) initRes.get("result");
        assertEquals(McpServerService.PROTOCOL_VERSION, initPayload.get("protocolVersion"));

        Map<String, Object> listRes = mcpService.handleRpc(Map.of("jsonrpc", "2.0", "id", 2, "method", "tools/list"));
        List<?> tools = (List<?>) ((Map<String, Object>) listRes.get("result")).get("tools");
        assertEquals(7, tools.size());

        FoodLogEntry saved = new FoodLogEntry();
        saved.setId(11L);
        saved.setFoodName("Banana");
        doReturn(saved).when(nutritionDiaryService).addEntry(any());

        Map<String, Object> callRes = mcpService.handleRpc(Map.of(
                "jsonrpc", "2.0",
                "id", 3,
                "method", "tools/call",
                "params", Map.of(
                        "name", "log_food_entry",
                        "arguments", Map.of("mealType", "SNACK", "foodName", "Banana", "servingGrams", 120, "caloriesKcal", 105)
                )
        ));
        Map<String, Object> callResult = (Map<String, Object>) callRes.get("result");
        assertEquals(false, callResult.get("isError"));

        Map<String, Object> unknownMethod = mcpService.handleRpc(Map.of("jsonrpc", "2.0", "id", 4, "method", "unknown/method"));
        assertNotNull(unknownMethod.get("error"));
    }
}
