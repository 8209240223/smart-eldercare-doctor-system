package com.medical.flink.sink;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.medical.flink.model.FlinkHealthWarning;
import org.apache.flink.configuration.Configuration;
import org.apache.flink.streaming.api.functions.sink.RichSinkFunction;

import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;

/** HTTP sink for Flink rule results in ClickHouse. */
public class ClickHouseWarningSink extends RichSinkFunction<FlinkHealthWarning> {
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private final String baseUrl; private final String database; private transient ObjectMapper mapper;
    public ClickHouseWarningSink(String baseUrl, String database) { this.baseUrl=baseUrl; this.database=database; }
    @Override public void open(Configuration parameters) { mapper=new ObjectMapper(); }
    @Override public void invoke(FlinkHealthWarning warning, Context context) throws Exception {
        Map<String,Object> row=new LinkedHashMap<>();
        row.put("source_event_key",warning.getSourceEventKey()); row.put("elder_id",warning.getElderId()); row.put("data_type",warning.getDataType());
        row.put("warning_type",warning.getWarningType()); row.put("warning_level",warning.getWarningLevel()); row.put("abnormal_count",warning.getAbnormalCount());
        row.put("warning_value",warning.getWarningValue()); row.put("threshold_value",warning.getThresholdValue()); row.put("window_end",warning.getWindowEnd().format(TIME));
        String query="INSERT INTO " + database + ".flink_warning_event FORMAT JSONEachRow";
        String url=baseUrl + "?database=" + java.net.URLEncoder.encode(database, StandardCharsets.UTF_8) + "&query=" + java.net.URLEncoder.encode(query, StandardCharsets.UTF_8);
        HttpURLConnection c=(HttpURLConnection) URI.create(url).toURL().openConnection(); c.setRequestMethod("POST"); c.setDoOutput(true); c.setRequestProperty("Content-Type","application/json");
        try(OutputStream out=c.getOutputStream()) { out.write((mapper.writeValueAsString(row)+"\n").getBytes(StandardCharsets.UTF_8)); }
        int status=c.getResponseCode(); if(status >= 300) throw new IllegalStateException("ClickHouse HTTP status " + status); c.disconnect();
    }
}
