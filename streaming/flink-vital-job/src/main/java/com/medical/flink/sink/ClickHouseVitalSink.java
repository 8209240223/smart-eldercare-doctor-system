package com.medical.flink.sink;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.medical.flink.model.VitalSignEvent;
import org.apache.flink.configuration.Configuration;
import org.apache.flink.streaming.api.functions.sink.RichSinkFunction;

import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;

/** HTTP sink for raw vital events in ClickHouse. */
public class ClickHouseVitalSink extends RichSinkFunction<VitalSignEvent> {
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private final String baseUrl; private final String database; private transient ObjectMapper mapper;
    public ClickHouseVitalSink(String baseUrl, String database) { this.baseUrl=baseUrl; this.database=database; }
    @Override public void open(Configuration parameters) { mapper=new ObjectMapper(); }
    @Override public void invoke(VitalSignEvent event, Context context) throws Exception {
        Map<String,Object> row=new LinkedHashMap<>();
        row.put("event_id", event.getEventId()); row.put("data_id", event.getDataId()); row.put("elder_id", event.getElderId());
        row.put("device_id", event.getDeviceId()); row.put("data_type", event.getDataType()); row.put("data_value", event.getDataValue());
        row.put("unit", event.getUnit() == null ? "" : event.getUnit());
        row.put("measure_time", (event.getMeasureTime()==null ? LocalDateTime.now() : event.getMeasureTime()).format(TIME));
        row.put("received_time", (event.getEventTime()==null ? LocalDateTime.now() : event.getEventTime()).format(TIME));
        row.put("source", event.getSource() == null ? "flink" : event.getSource()); row.put("is_abnormal", event.getIsAbnormal()==null?0:event.getIsAbnormal());
        post("INSERT INTO " + database + ".vital_sign_event FORMAT JSONEachRow", mapper.writeValueAsString(row));
    }
    private void post(String query, String body) throws Exception {
        String url=baseUrl + "?database=" + java.net.URLEncoder.encode(database, StandardCharsets.UTF_8) + "&query=" + java.net.URLEncoder.encode(query, StandardCharsets.UTF_8);
        HttpURLConnection c=(HttpURLConnection) URI.create(url).toURL().openConnection(); c.setRequestMethod("POST"); c.setDoOutput(true); c.setRequestProperty("Content-Type","application/json");
        try(OutputStream out=c.getOutputStream()) { out.write((body+"\n").getBytes(StandardCharsets.UTF_8)); }
        int status=c.getResponseCode(); if(status >= 300) throw new IllegalStateException("ClickHouse HTTP status " + status); c.disconnect();
    }
}
