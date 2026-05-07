package com.example.demo.weather;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Component
public class WeatherTools {

    private static final String GEOCODING_URL = "https://geocoding-api.open-meteo.com/v1/search";
    private static final String FORECAST_URL = "https://api.open-meteo.com/v1/forecast";

    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;

    public WeatherTools() {
        this.httpClient = HttpClient.newHttpClient();
        this.objectMapper = new ObjectMapper();
    }

    @Tool(description = "Get the current weather for a city")
    public CurrentWeatherResponse getCurrentWeather(String city) {
        CityCoordinates coordinates = resolveCityCoordinates(city);

        String response = fetchJson(FORECAST_URL
                + "?latitude=" + coordinates.latitude()
                + "&longitude=" + coordinates.longitude()
                + "&current=temperature_2m,apparent_temperature,relative_humidity_2m,weather_code,wind_speed_10m"
                + "&timezone=auto");

        try {
            JsonNode root = objectMapper.readTree(response);
            JsonNode current = root.path("current");
            return new CurrentWeatherResponse(
                    coordinates.cityName(),
                    coordinates.countryCode(),
                    current.path("temperature_2m").asDouble(),
                    current.path("apparent_temperature").asDouble(),
                    current.path("relative_humidity_2m").asInt(),
                    current.path("wind_speed_10m").asDouble(),
                    current.path("weather_code").asInt()
            );
        } catch (Exception e) {
            throw new IllegalStateException("Unable to parse current weather response for city: " + city, e);
        }
    }

    @Tool(description = "Get a multi-day weather forecast for a city. days can be between 1 and 7")
    public ForecastResponse getForecast(String city, int days) {
        int safeDays = Math.max(1, Math.min(days, 7));
        CityCoordinates coordinates = resolveCityCoordinates(city);

        String response = fetchJson(FORECAST_URL
                + "?latitude=" + coordinates.latitude()
                + "&longitude=" + coordinates.longitude()
                + "&daily=weather_code,temperature_2m_max,temperature_2m_min"
                + "&forecast_days=" + safeDays
                + "&timezone=auto");

        try {
            JsonNode root = objectMapper.readTree(response);
            JsonNode daily = root.path("daily");
            JsonNode times = daily.path("time");
            JsonNode maxTemps = daily.path("temperature_2m_max");
            JsonNode minTemps = daily.path("temperature_2m_min");
            JsonNode weatherCodes = daily.path("weather_code");

            List<ForecastDay> forecast = new ArrayList<>();
            for (int i = 0; i < times.size(); i++) {
                forecast.add(new ForecastDay(
                        LocalDate.parse(times.path(i).asText()),
                        maxTemps.path(i).asDouble(),
                        minTemps.path(i).asDouble(),
                        weatherCodes.path(i).asInt()
                ));
            }

            return new ForecastResponse(
                    coordinates.cityName(),
                    coordinates.countryCode(),
                    forecast
            );
        } catch (Exception e) {
            throw new IllegalStateException("Unable to parse forecast response for city: " + city, e);
        }
    }

    private CityCoordinates resolveCityCoordinates(String city) {
        String response = fetchJson(GEOCODING_URL
                + "?name=" + urlEncode(city)
                + "&count=1"
                + "&language=en"
                + "&format=json");

        try {
            JsonNode root = objectMapper.readTree(response);
            JsonNode first = root.path("results").path(0);
            if (first.isMissingNode()) {
                throw new IllegalArgumentException("City not found: " + city);
            }

            return new CityCoordinates(
                    first.path("name").asText(city),
                    first.path("country_code").asText("N/A"),
                    first.path("latitude").asDouble(),
                    first.path("longitude").asDouble()
            );
        } catch (Exception e) {
            throw new IllegalStateException("Unable to resolve coordinates for city: " + city, e);
        }
    }

    public record CurrentWeatherResponse(
            String city,
            String countryCode,
            double temperatureCelsius,
            double apparentTemperatureCelsius,
            int relativeHumidityPercent,
            double windSpeedKmH,
            int weatherCode
    ) {
    }

    public record ForecastResponse(
            String city,
            String countryCode,
            List<ForecastDay> forecast
    ) {
    }

    public record ForecastDay(
            LocalDate date,
            double maxTemperatureCelsius,
            double minTemperatureCelsius,
            int weatherCode
    ) {
    }

    private record CityCoordinates(
            String cityName,
            String countryCode,
            double latitude,
            double longitude
    ) {
    }

    private String fetchJson(String url) {
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                    .GET()
                    .build();
            return httpClient.send(request, HttpResponse.BodyHandlers.ofString()).body();
        } catch (Exception e) {
            throw new IllegalStateException("Unable to call weather API: " + url, e);
        }
    }

    private String urlEncode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
