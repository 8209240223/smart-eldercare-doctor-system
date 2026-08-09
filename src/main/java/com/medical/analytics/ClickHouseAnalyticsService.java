package com.medical.analytics;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Read-only ClickHouse access for historical analytics. */
@Service
@ConditionalOnProperty(prefix = "analytics.clickhouse", name = "enabled", havingValue = "true")
public class ClickHouseAnalyticsService {
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private final ClickHouseAnalyticsProperties properties;
    private final ObjectMapper objectMapper;

    public ClickHouseAnalyticsService(ClickHouseAnalyticsProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
    }

    public List<Map<String, Object>> vitalTrend(Long elderId, Integer dataType, LocalDateTime from, LocalDateTime to) {
        String sql = "SELECT toStartOfMinute(measure_time) AS bucket, round(avg(data_value), 2) AS avg_value, "
                + "min(data_value) AS min_value, max(data_value) AS max_value, count() AS sample_count, "
                + "countIf(is_abnormal = 1) AS abnormal_count FROM " + table("vital_sign_event")
                + " WHERE elder_id = " + positive(elderId) + " AND data_type = " + validType(dataType)
                + " AND measure_time >= toDateTime('" + time(from) + "')"
                + " AND measure_time <= toDateTime('" + time(to) + "')"
                + " GROUP BY bucket ORDER BY bucket FORMAT JSON";
        return query(sql);
    }

    public List<Map<String, Object>> warningSummary(LocalDateTime from, LocalDateTime to) {
        String sql = "SELECT warning_level, count() AS warning_count, uniqExact(elder_id) AS elder_count "
                + "FROM " + table("flink_warning_event") + " WHERE window_end >= toDateTime('" + time(from)
                + "') AND window_end <= toDateTime('" + time(to) + "') GROUP BY warning_level ORDER BY warning_level FORMAT JSON";
        return query(sql);
    }

    public Map<String, Object> elderProfile(Long elderId) {
        long id = positive(elderId);
        Map<String, Object> profile = new LinkedHashMap<>();
        profile.put("latestVitals", query("SELECT data_type, argMax(data_value, measure_time) AS latest_value, "
                + "max(measure_time) AS latest_time FROM " + table("vital_sign_event") + " WHERE elder_id = " + id
                + " GROUP BY data_type ORDER BY data_type FORMAT JSON"));
        profile.put("recentWarnings", query("SELECT warning_level, data_type, abnormal_count, warning_value, threshold_value, window_end "
                + "FROM " + table("flink_warning_event") + " WHERE elder_id = " + id + " ORDER BY window_end DESC LIMIT 20 FORMAT JSON"));
        return profile;
    }

    public Map<String, Object> overview() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("vitalEvents24h", scalar("SELECT count() AS value FROM " + table("vital_sign_event")
                + " WHERE measure_time >= now() - INTERVAL 24 HOUR FORMAT JSON"));
        data.put("abnormalEvents24h", scalar("SELECT countIf(is_abnormal = 1) AS value FROM " + table("vital_sign_event")
                + " WHERE measure_time >= now() - INTERVAL 24 HOUR FORMAT JSON"));
        data.put("flinkWarnings24h", scalar("SELECT count() AS value FROM " + table("flink_warning_event")
                + " WHERE window_end >= now() - INTERVAL 24 HOUR FORMAT JSON"));
        return data;
    }

    public Map<String, Object> status() {
        Map<String, Object> status = new LinkedHashMap<>();
        status.put("enabled", true);
        status.put("database", properties.getDatabase());
        status.put("reachable", scalar("SELECT 1 AS value FORMAT JSON"));
        return status;
    }

    private Object scalar(String sql) {
        List<Map<String, Object>> rows = query(sql);
        return rows.isEmpty() ? 0 : rows.get(0).get("value");
    }

    private List<Map<String, Object>> query(String sql) {
        try {
            String url = properties.getBaseUrl() + "?database=" + encode(properties.getDatabase()) + "&query=" + encode(sql);
            HttpURLConnection connection = (HttpURLConnection) URI.create(url).toURL().openConnection();
            connection.setRequestMethod("POST");
            connection.setConnectTimeout(properties.getConnectTimeoutMs());
            connection.setReadTimeout(properties.getReadTimeoutMs());
            connection.setDoOutput(true);
            if (properties.getUsername() != null && !properties.getUsername().isBlank()) {
                String credentials = properties.getUsername() + ":" + (properties.getPassword() == null ? "" : properties.getPassword());
                connection.setRequestProperty("Authorization", "Basic " + Base64.getEncoder().encodeToString(credentials.getBytes(StandardCharsets.UTF_8)));
            }
            int code = connection.getResponseCode();
            if (code >= 300) throw new IllegalStateException("ClickHouse query failed with HTTP " + code);
            JsonNode root = objectMapper.readTree(connection.getInputStream());
            List<Map<String, Object>> result = new ArrayList<>();
            for (JsonNode node : root.path("data")) result.add(objectMapper.convertValue(node, Map.class));
            connection.disconnect();
            return result;
        } catch (IOException exception) {
            throw new IllegalStateException("ClickHouse is unavailable: " + exception.getMessage(), exception);
        }
    }

    private String table(String name) { return properties.getDatabase() + "." + name; }
    private String encode(String value) { return URLEncoder.encode(value, StandardCharsets.UTF_8); }
    private long positive(Long value) { if (value == null || value <= 0) throw new IllegalArgumentException("elderId must be positive"); return value; }
    private int validType(Integer value) { if (value == null || value < 1 || value > 9) throw new IllegalArgumentException("dataType must be between 1 and 9"); return value; }
    private String time(LocalDateTime value) { return (value == null ? LocalDateTime.now() : value).format(TIME); }
}
