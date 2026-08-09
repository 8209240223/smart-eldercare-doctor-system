package com.medical.flink.sink;

import com.medical.flink.model.FlinkHealthWarning;
import org.apache.flink.configuration.Configuration;
import org.apache.flink.streaming.api.functions.sink.RichSinkFunction;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;

/** At-least-once JDBC sink made idempotent by health_warning.source_event_key. */
public class MySqlWarningSink extends RichSinkFunction<FlinkHealthWarning> {
    private final String url; private final String user; private final String password;
    private transient Connection connection; private transient PreparedStatement statement;
    public MySqlWarningSink(String url, String user, String password) { this.url=url; this.user=user; this.password=password; }
    @Override public void open(Configuration parameters) throws Exception {
        connection=DriverManager.getConnection(url,user,password);
        statement=connection.prepareStatement("INSERT IGNORE INTO health_warning "
                + "(elder_id, warning_type, warning_level, warning_title, warning_content, warning_value, threshold_value, status, deleted, source_event_key, create_time, update_time) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, 0, 0, ?, NOW(), NOW())");
    }
    @Override public void invoke(FlinkHealthWarning value, Context context) throws Exception {
        statement.setLong(1,value.getElderId()); statement.setInt(2,value.getWarningType()); statement.setInt(3,value.getWarningLevel());
        statement.setString(4,value.getTitle()); statement.setString(5,value.getContent()); statement.setString(6,value.getWarningValue());
        statement.setString(7,value.getThresholdValue()); statement.setString(8,value.getSourceEventKey()); statement.executeUpdate();
    }
    @Override public void close() throws Exception { if(statement!=null) statement.close(); if(connection!=null) connection.close(); }
}
