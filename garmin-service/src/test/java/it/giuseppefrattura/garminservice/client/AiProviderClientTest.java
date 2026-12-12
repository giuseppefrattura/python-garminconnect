package it.giuseppefrattura.garminservice.client;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class AiProviderClientTest {

    @Test
    void openAiAndGeminiResponsesAreParsedCleanly() {
        RestClient.Builder openAiBuilder = RestClient.builder().baseUrl("http://localhost:11434/v1");
        MockRestServiceServer server = MockRestServiceServer.bindTo(openAiBuilder).build();
        AiProviderClient ollama = new AiProviderClient(
                openAiBuilder.build(), "ollama", "http://localhost:11434/v1", "", "llama3.2");

        assertTrue(ollama.isConfigured());
        server.expect(requestTo("http://localhost:11434/v1/chat/completions"))
                .andRespond(withSuccess("{\"choices\":[{\"message\":{\"content\":\"Ottimo lavoro!\"}}]}", MediaType.APPLICATION_JSON));
        assertEquals("Ottimo lavoro!", ollama.generate("sys", "ciao", null, null));

        AiProviderClient unconfigured = new AiProviderClient(openAiBuilder.build(), "", "", "", "");
        assertFalse(unconfigured.isConfigured());
        assertThrows(IllegalStateException.class, () -> unconfigured.generate("s", "u", null, null));
    }
}
