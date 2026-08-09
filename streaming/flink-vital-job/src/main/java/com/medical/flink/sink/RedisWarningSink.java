package com.medical.flink.sink;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.medical.flink.model.FlinkHealthWarning;
import org.apache.flink.configuration.Configuration;
import org.apache.flink.streaming.api.functions.sink.RichSinkFunction;
import redis.clients.jedis.Jedis;

/** Keeps the most recent warning in Redis; the Spring application can serve it immediately. */
public class RedisWarningSink extends RichSinkFunction<FlinkHealthWarning> {
    private final String host; private final int port; private final int ttlSeconds;
    private transient Jedis jedis; private transient ObjectMapper mapper;
    public RedisWarningSink(String host, int port, int ttlSeconds) { this.host=host; this.port=port; this.ttlSeconds=ttlSeconds; }
    @Override public void open(Configuration parameters) { jedis=new Jedis(host,port); mapper=new ObjectMapper().registerModule(new JavaTimeModule()); }
    @Override public void invoke(FlinkHealthWarning value, Context context) throws Exception {
        String key="medical:realtime:warning:latest:" + value.getElderId();
        jedis.hset(key, String.valueOf(value.getDataType()), mapper.writeValueAsString(value));
        jedis.expire(key, ttlSeconds);
    }
    @Override public void close() { if (jedis != null) jedis.close(); }
}
