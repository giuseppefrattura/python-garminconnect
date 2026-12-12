package it.giuseppefrattura.garminservice.client;

import it.giuseppefrattura.garminservice.dto.FoodSearchResultDto;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class OpenFoodFactsClientTest {

    @Test
    void lookupByBarcodeParsesItalianNameNutrimentsAndAllergens() {
        RestClient.Builder builder = RestClient.builder().baseUrl("https://world.openfoodfacts.org");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        OpenFoodFactsClient client = new OpenFoodFactsClient(builder.build());

        String json = """
                {
                  "status": 1,
                  "product": {
                    "code": "8001234567890",
                    "product_name": "Greek Yogurt",
                    "product_name_it": "Yogurt Greco 0%",
                    "brands": "Fage",
                    "serving_quantity": "170",
                    "allergens_tags": ["en:milk", "it:latte"],
                    "nutriments": {
                      "energy-kcal_100g": 57,
                      "proteins_100g": 10.3,
                      "carbohydrates_100g": 4.0,
                      "fat_100g": 0.0,
                      "fiber_100g": 0.0,
                      "sugars_100g": 4.0,
                      "sodium_100g": 0.04
                    }
                  }
                }
                """;

        server.expect(requestTo(org.hamcrest.Matchers.containsString("/api/v2/product/8001234567890.json")))
                .andRespond(withSuccess(json, MediaType.APPLICATION_JSON));

        Optional<FoodSearchResultDto> res = client.lookupByBarcode("8001234567890");
        server.verify();

        assertTrue(res.isPresent());
        FoodSearchResultDto dto = res.get();
        assertEquals("Yogurt Greco 0%", dto.foodName());
        assertEquals("Fage", dto.brand());
        assertEquals(new BigDecimal("170.0"), dto.servingSizeGrams());
        assertEquals(new BigDecimal("57.0"), dto.caloriesPer100g());
        assertEquals(new BigDecimal("10.3"), dto.proteinPer100g());
        assertEquals(new BigDecimal("40.0"), dto.sodiumMgPer100g());
        assertEquals("milk, latte", dto.allergens());
        assertEquals("OPEN_FOOD_FACTS", dto.source());
    }

    @Test
    void searchByNameFiltersBlankProductsAndHandlesServerErrorsGracefully() {
        RestClient.Builder builder = RestClient.builder().baseUrl("https://world.openfoodfacts.org");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        OpenFoodFactsClient client = new OpenFoodFactsClient(builder.build());

        String searchJson = """
                {
                  "products": [
                    {
                      "code": "111",
                      "product_name": "Avena integrale",
                      "nutriments": {
                        "energy-kcal_100g": 370,
                        "proteins_100g": 13.5,
                        "carbohydrates_100g": 60.0,
                        "fat_100g": 7.0,
                        "salt_100g": 0.02
                      }
                    },
                    {
                      "code": "222",
                      "product_name": "   "
                    }
                  ]
                }
                """;

        server.expect(requestTo(org.hamcrest.Matchers.containsString("/cgi/search.pl?search_terms=avena")))
                .andRespond(withSuccess(searchJson, MediaType.APPLICATION_JSON));

        List<FoodSearchResultDto> items = client.searchByName("avena", 10);
        assertEquals(1, items.size());
        assertEquals("Avena integrale", items.get(0).foodName());
        assertEquals(new BigDecimal("8.0"), items.get(0).sodiumMgPer100g());

        server.reset();
        server.expect(requestTo(org.hamcrest.Matchers.containsString("/api/v2/product/9999.json")))
                .andRespond(withServerError());
        assertTrue(client.lookupByBarcode("9999").isEmpty());
    }
}
