package ru.rut_miit.pd.systems.dis;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import ru.rut_miit.pd.dto.SensorSetter;
import ru.rut_miit.pd.dto.constant.ConstantSetter;
import ru.rut_miit.pd.dto.constant.DoubleConstantSetter;
import ru.rut_miit.pd.dto.constant.TableConstantSetter;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class JsonMapper {

    private static final ObjectMapper MAPPER = new ObjectMapper()
            .enable(DeserializationFeature.FAIL_ON_READING_DUP_TREE_KEY)
            .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS);

    private JsonMapper() {
        throw new AssertionError();
    }

    public static List<ConstantSetter<?>> parseConstants(Path path) throws IOException {
        return parseConstants(Files.readString(path));
    }

    public static List<ConstantSetter<?>> parseConstants(String data) {
        JsonNode root = parseObject(data);
        List<ConstantSetter<?>> constants = new ArrayList<>();
        for (var field : root.properties()) {
            int id = parseInteger(field.getKey());
            JsonNode value = field.getValue();
            if (value.isObject()) {
                Map<Integer, Double> table = new LinkedHashMap<>();
                for (var row : value.properties()) {
                    int key = parseInteger(row.getKey());
                    if (table.putIfAbsent(key, parseNumber(row.getValue())) != null) {
                        throw new IllegalArgumentException("Duplicate table key: " + key);
                    }
                }
                constants.add(new TableConstantSetter(id, table));
            } else {
                constants.add(new DoubleConstantSetter(id, parseNumber(value)));
            }
        }
        return constants;
    }

    public static List<SensorSetter> parseSensors(Path path) throws IOException {
        return parseSensors(Files.readString(path));
    }

    public static List<SensorSetter> parseSensorsRelativeTo(
            Path path, Instant referenceTime, boolean postProcessing
    ) throws IOException {
        List<SensorSetter> sensors = parseSensors(path);
        if (sensors.isEmpty()) return sensors;

        Comparator<Instant> order = Comparator.naturalOrder();
        Instant anchor = sensors.stream()
                .map(SensorSetter::time)
                .min(postProcessing ? order.reversed() : order)
                .orElseThrow();
        Duration delta = Duration.between(anchor, referenceTime);
        return sensors.stream()
                .map(sensor -> new SensorSetter(sensor.time().plus(delta), sensor.id(), sensor.value()))
                .toList();
    }

    public static List<SensorSetter> parseSensors(String data) {
        JsonNode root = parseObject(data);
        List<SensorSetter> sensors = new ArrayList<>();
        for (var field : root.properties()) {
            int id = parseInteger(field.getKey());
            JsonNode series = field.getValue();
            requireObject(series);
            for (var reading : series.properties()) {
                Instant time;
                try {
                    time = Instant.parse(reading.getKey());
                } catch (DateTimeParseException e) {
                    throw new IllegalArgumentException("Invalid sensor timestamp: " + reading.getKey(), e);
                }
                sensors.add(new SensorSetter(time, id, parseNumber(reading.getValue())));
            }
        }
        return sensors;
    }

    private static JsonNode parseObject(String data) {
        if (data == null) {
            throw new IllegalArgumentException("JSON must not be null");
        }
        if (data.startsWith("\uFEFF")) {
            data = data.substring(1);
        }
        try {
            JsonNode root = MAPPER.readTree(data);
            requireObject(root);
            return root;
        } catch (JsonProcessingException e) {
            throw new IllegalArgumentException("Invalid JSON: " + e.getOriginalMessage(), e);
        }
    }

    private static void requireObject(JsonNode value) {
        if (value == null || !value.isObject()) {
            throw new IllegalArgumentException("Expected a JSON object");
        }
    }

    private static int parseInteger(String value) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Expected an integer key: " + value, e);
        }
    }

    private static double parseNumber(JsonNode value) {
        if (!value.isNumber() || !Double.isFinite(value.doubleValue())) {
            throw new IllegalArgumentException("Expected a finite JSON number: " + value);
        }
        return value.doubleValue();
    }
}
