package com.medical.flink.sink;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.medical.flink.model.VitalSignEvent;
import org.apache.flink.configuration.Configuration;
import org.apache.flink.streaming.api.functions.sink.RichSinkFunction;
import redis.clients.jedis.Jedis;

/** Maintains the latest known metric state for the online serving path. */
public class RedisLatestVitalSink extends RichSinkFunction<VitalSignEvent> {
    private final String host; private final int port; private final int ttlSeconds;
    private transient Jedis jedis; private transient ObjectMapper mapper;
    public RedisLatestVitalSink(String host, int port, int ttlSeconds) { this.host=host; this.port=port; this.ttlSeconds=ttlSeconds; }
    @Override public void open(Configuration parameters) { jedis=new Jedis(host,port); mapper=new ObjectMapper().registerModule(new JavaTimeModule()); }
    @Override public void invoke(VitalSignEvent value, Context context) throws Exception {
        String key="medical:realtime:vital:latest:" + value.getElderId();
        jedis.hset(key, String.valueOf(value.getDataType()), mapper.writeValueAsString(value));
        jedis.expire(key, ttlSeconds);
    }
    @Override public void close() { if (jedis != null) jedis.close(); }
}
