package it.giuseppefrattura.garminservice.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import it.giuseppefrattura.garminservice.client.AiProviderClient;
import it.giuseppefrattura.garminservice.model.AiChatMessage;
import it.giuseppefrattura.garminservice.repository.AiChatMessageRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class AiCoachServiceTest {

    private AiProviderClient aiClient;
    private AiChatMessageRepository chatRepository;
    private AiCoachService service;

    @BeforeEach
    void setUp() {
        aiClient = mock(AiProviderClient.class);
        chatRepository = mock(AiChatMessageRepository.class);
        service = new AiCoachService(
                aiClient,
                chatRepository,
                mock(NutritionDiaryService.class),
                mock(NutritionAdvancedService.class),
                mock(BodyMeasurementService.class),
                mock(StrengthWorkoutService.class),
                mock(SupplementService.class),
                new ObjectMapper()
        );
    }

    @Test
    void chatPersistsUserAndAssistantMessages() {
        doReturn(true).when(aiClient).isConfigured();
        doReturn("ollama").when(aiClient).getProvider();
        doReturn("llama3.2").when(aiClient).getModel();
        doReturn("Continua così con le proteine!").when(aiClient).generate(any(), any(), isNull(), isNull());
        when(chatRepository.save(any(AiChatMessage.class))).thenAnswer(inv -> inv.getArgument(0));

        Map<String, Object> res = service.chat("Come vado oggi?", "NUTRITION");
        assertEquals("Continua così con le proteine!", res.get("reply"));
        assertEquals("NUTRITION", res.get("coachMode"));
        verify(chatRepository, times(2)).save(any(AiChatMessage.class));
    }

    @Test
    void analyzeMealPhotoParsesJsonPayload() {
        doReturn(true).when(aiClient).isConfigured();
        doReturn("```json\n{\"foodName\":\"Pasta al pomodoro\",\"servingGrams\":250,\"caloriesKcal\":380,\"proteinG\":12,\"carbsG\":70,\"fatG\":5,\"notes\":\"Stima\"}\n```")
                .when(aiClient).generate(any(), any(), any(), any());

        Map<String, Object> parsed = service.analyzeMealPhoto("data:image/jpeg;base64,AAAA", "image/jpeg", "pranzo");
        assertEquals("Pasta al pomodoro", parsed.get("foodName"));
        assertEquals(380.0, parsed.get("caloriesKcal"));
    }

    @Test
    void emptyPromptOrUnconfiguredThrowsExpectedError() {
        doReturn(false).when(aiClient).isConfigured();
        assertThrows(IllegalArgumentException.class, () -> service.chat("  ", "GENERAL"));
        assertThrows(IllegalStateException.class, () -> service.chat("Ciao", "GENERAL"));
        assertEquals(false, service.getStatus().get("configured"));
        doReturn(List.of()).when(chatRepository).findTop30ByOrderByCreatedAtDescIdDesc();
        assertTrue(service.getHistory().isEmpty());
    }
}
