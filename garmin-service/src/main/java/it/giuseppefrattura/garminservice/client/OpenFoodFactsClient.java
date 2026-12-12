package it.giuseppefrattura.garminservice.client;

import it.giuseppefrattura.garminservice.dto.FoodSearchResultDto;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * HTTP client for Open Food Facts product lookup (barcode) and text search.
 */
@Component
public class OpenFoodFactsClient {

    private static final Logger log = LoggerFactory.getLogger(OpenFoodFactsClient.class);
    private static final String SOURCE_OFF = "OPEN_FOOD_FACTS";
    private static final String FIELDS = "code,product_name,product_name_it,brands,serving_quantity,allergens_tags,nutriments";

    private final RestClient restClient;

    @Autowired
    public OpenFoodFactsClient(
            @Value("${garmin.nutrition.openfoodfacts-url:https://world.openfoodfacts.org}") String baseUrl) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(5000);
        factory.setReadTimeout(10000);
        this.restClient = RestClient.builder()
                .baseUrl(baseUrl)
                .defaultHeader("User-Agent", "GarminFit-Dashboard/1.0 (+self-hosted)")
                .requestFactory(factory)
                .build();
    }

    OpenFoodFactsClient(RestClient restClient) {
        this.restClient = restClient;
    }

    public Optional<FoodSearchResultDto> lookupByBarcode(String barcode) {
        if (barcode == null || barcode.isBlank()) {
            return Optional.empty();
        }
        try {
            Map<String, Object> response = restClient.get()
                    .uri("/api/v2/product/{barcode}.json?fields={fields}", barcode.trim(), FIELDS)
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {});

            if (response == null) {
                return Optional.empty();
            }
            Object statusObj = response.get("status");
            int status = statusObj instanceof Number n ? n.intValue() : 0;
            if (status != 1 || !(response.get("product") instanceof Map<?, ?> productMap)) {
                return Optional.empty();
            }
            return mapProduct(productMap, barcode.trim());
        } catch (Exception ex) {
            log.warn("Open Food Facts barcode lookup failed for {}: {}", barcode, ex.getMessage());
            return Optional.empty();
        }
    }

    public List<FoodSearchResultDto> searchByName(String query, int limit) {
        if (query == null || query.isBlank()) {
            return List.of();
        }
        int safeLimit = Math.max(1, Math.min(limit, 25));
        try {
            Map<String, Object> response = restClient.get()
                    .uri("/cgi/search.pl?search_terms={q}&search_simple=1&action=process&json=1&page_size={limit}&fields={fields}",
                            query.trim(), safeLimit, FIELDS)
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {});

            if (response == null || !(response.get("products") instanceof List<?> rawList)) {
                return List.of();
            }
            return rawList.stream()
                    .filter(Map.class::isInstance)
                    .map(Map.class::cast)
                    .map(prod -> mapProduct(prod, stringField(prod, "code")))
                    .flatMap(Optional::stream)
                    .toList();
        } catch (Exception ex) {
            log.warn("Open Food Facts search failed for '{}': {}", query, ex.getMessage());
            return Collections.emptyList();
        }
    }

    private Optional<FoodSearchResultDto> mapProduct(Map<?, ?> product, String fallbackBarcode) {
        String name = firstNonBlank(stringField(product, "product_name_it"), stringField(product, "product_name"));
        if (name == null) {
            return Optional.empty();
        }
        String brand = stringField(product, "brands");
        String barcode = firstNonBlank(stringField(product, "code"), fallbackBarcode);
        BigDecimal servingGrams = toDecimal(product.get("serving_quantity"), 1);

        Map<?, ?> nutriments = product.get("nutriments") instanceof Map<?, ?> m ? m : Map.of();
        BigDecimal kcal = firstDecimal(nutriments, "energy-kcal_100g", "energy-kcal");
        BigDecimal protein = firstDecimal(nutriments, "proteins_100g", "proteins");
        BigDecimal carbs = firstDecimal(nutriments, "carbohydrates_100g", "carbohydrates");
        BigDecimal fat = firstDecimal(nutriments, "fat_100g", "fat");
        BigDecimal fiber = firstDecimal(nutriments, "fiber_100g", "fiber");
        BigDecimal sugar = firstDecimal(nutriments, "sugars_100g", "sugars");

        BigDecimal sodiumMg = null;
        BigDecimal sodiumGrams = toDecimal(nutriments.get("sodium_100g"), 4);
        if (sodiumGrams != null) {
            sodiumMg = sodiumGrams.multiply(BigDecimal.valueOf(1000)).setScale(1, RoundingMode.HALF_UP);
        } else {
            BigDecimal saltGrams = toDecimal(nutriments.get("salt_100g"), 3);
            if (saltGrams != null) {
                sodiumMg = saltGrams.multiply(BigDecimal.valueOf(400)).setScale(1, RoundingMode.HALF_UP);
            }
        }

        String allergens = parseAllergens(product.get("allergens_tags"));

        return Optional.of(new FoodSearchResultDto(
                truncate(name, 255),
                truncate(brand, 150),
                truncate(barcode, 64),
                servingGrams,
                kcal,
                protein,
                carbs,
                fat,
                fiber,
                sugar,
                sodiumMg,
                truncate(allergens, 255),
                SOURCE_OFF
        ));
    }

    private static String parseAllergens(Object rawTags) {
        if (!(rawTags instanceof List<?> list) || list.isEmpty()) {
            return null;
        }
        String joined = list.stream()
                .filter(String.class::isInstance)
                .map(String.class::cast)
                .map(tag -> {
                    int colon = tag.indexOf(':');
                    return colon >= 0 && colon < tag.length() - 1 ? tag.substring(colon + 1) : tag;
                })
                .map(s -> s.replace('-', ' ').trim())
                .filter(s -> !s.isEmpty())
                .distinct()
                .collect(Collectors.joining(", "));
        return joined.isEmpty() ? null : joined;
    }

    private static BigDecimal firstDecimal(Map<?, ?> map, String primaryKey, String fallbackKey) {
        BigDecimal primary = toDecimal(map.get(primaryKey), 1);
        return primary != null ? primary : toDecimal(map.get(fallbackKey), 1);
    }

    private static BigDecimal toDecimal(Object value, int scale) {
        if (value == null) {
            return null;
        }
        try {
            BigDecimal bd = value instanceof BigDecimal b ? b : new BigDecimal(value.toString().trim());
            return bd.setScale(scale, RoundingMode.HALF_UP);
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private static String stringField(Map<?, ?> map, String key) {
        Object val = map.get(key);
        if (val == null) {
            return null;
        }
        String trimmed = val.toString().trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static String firstNonBlank(String first, String second) {
        if (first != null && !first.isBlank()) {
            return first;
        }
        return second != null && !second.isBlank() ? second : null;
    }

    private static String truncate(String val, int maxLen) {
        if (val == null) {
            return null;
        }
        return val.length() <= maxLen ? val : val.substring(0, maxLen);
    }
}
