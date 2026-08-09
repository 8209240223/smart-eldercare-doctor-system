package com.medical.flink;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.medical.flink.model.FlinkHealthWarning;
import com.medical.flink.model.VitalSignEvent;
import com.medical.flink.sink.ClickHouseVitalSink;
import com.medical.flink.sink.ClickHouseWarningSink;
import com.medical.flink.sink.MySqlWarningSink;
import com.medical.flink.sink.RedisLatestVitalSink;
import com.medical.flink.sink.RedisWarningSink;
import org.apache.flink.api.common.eventtime.WatermarkStrategy;
import org.apache.flink.api.common.restartstrategy.RestartStrategies;
import org.apache.flink.api.common.serialization.SimpleStringSchema;
import org.apache.flink.api.common.state.ValueState;
import org.apache.flink.api.common.state.ValueStateDescriptor;
import org.apache.flink.api.java.utils.ParameterTool;
import org.apache.flink.configuration.Configuration;
import org.apache.flink.connector.kafka.source.KafkaSource;
import org.apache.flink.connector.kafka.source.enumerator.initializer.OffsetsInitializer;
import org.apache.kafka.clients.consumer.OffsetResetStrategy;
import org.apache.flink.streaming.api.CheckpointingMode;
import org.apache.flink.streaming.api.datastream.DataStream;
import org.apache.flink.streaming.api.datastream.SingleOutputStreamOperator;
import org.apache.flink.streaming.api.environment.CheckpointConfig;
import org.apache.flink.streaming.api.environment.StreamExecutionEnvironment;
import org.apache.flink.streaming.api.functions.KeyedProcessFunction;
import org.apache.flink.streaming.api.functions.windowing.ProcessWindowFunction;
import org.apache.flink.api.common.functions.RichMapFunction;
import org.apache.flink.streaming.api.windowing.assigners.SlidingEventTimeWindows;
import org.apache.flink.streaming.api.windowing.time.Time;
import org.apache.flink.streaming.api.windowing.windows.TimeWindow;
import org.apache.flink.util.Collector;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Stage 3 stream processor: Kafka -> event-time sliding-window rules -> MySQL, Redis and ClickHouse.
 * Arguments are deliberately environment-friendly; see README for docker-compose submission commands.
 */
public class VitalSignFlinkJob {
    private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");

    public static void main(String[] args) throws Exception {
        ParameterTool p = ParameterTool.fromArgs(args);
        StreamExecutionEnvironment env = StreamExecutionEnvironment.getExecutionEnvironment();
        env.enableCheckpointing(p.getLong("checkpoint-ms", 60000L), CheckpointingMode.EXACTLY_ONCE);
        env.getCheckpointConfig().setMinPauseBetweenCheckpoints(15000L);
        env.getCheckpointConfig().setCheckpointTimeout(120000L);
        env.getCheckpointConfig().setExternalizedCheckpointCleanup(
                CheckpointConfig.ExternalizedCheckpointCleanup.RETAIN_ON_CANCELLATION);
        if (p.has("checkpoint-dir")) {
            env.getCheckpointConfig().setCheckpointStorage(p.get("checkpoint-dir"));
        }
        env.setRestartStrategy(RestartStrategies.fixedDelayRestart(3, org.apache.flink.api.common.time.Time.seconds(10)));

        KafkaSource<String> source = KafkaSource.<String>builder()
                .setBootstrapServers(p.get("kafka-bootstrap", "kafka:9092"))
                .setTopics(p.get("kafka-topic", "medical.vitals"))
                .setGroupId(p.get("kafka-group", "medical-flink-vital-rules"))
                .setStartingOffsets(OffsetsInitializer.committedOffsets(OffsetResetStrategy.EARLIEST))
                .setValueOnlyDeserializer(new SimpleStringSchema())
                .build();

        DataStream<VitalSignEvent> events = env.fromSource(source,
                        WatermarkStrategy.<String>noWatermarks(), "kafka-vital-source")
                .map(new JsonVitalEventMap())
                .filter(event -> event != null && supported(event))
                .assignTimestampsAndWatermarks(WatermarkStrategy
                        .<VitalSignEvent>forBoundedOutOfOrderness(Duration.ofSeconds(p.getLong("out-of-order-seconds", 30L)))
                        .withTimestampAssigner((event, ignored) -> eventTime(event)));

        events.addSink(new RedisLatestVitalSink(p.get("redis-host", "redis"), p.getInt("redis-port", 6379),
                p.getInt("redis-ttl-seconds", 1800))).name("redis-latest-vital");
        events.addSink(new ClickHouseVitalSink(p.get("clickhouse-url", "http://clickhouse:8123"),
                p.get("clickhouse-database", "medical_analytics"))).name("clickhouse-vital-history");

        int minSamples = p.getInt("min-abnormal-samples", 3);
        long windowMinutes = p.getLong("window-minutes", 10L);
        long slideMinutes = p.getLong("slide-minutes", 1L);
        SingleOutputStreamOperator<FlinkHealthWarning> candidates = events
                .keyBy(event -> event.getElderId() + ":" + event.getDataType())
                .window(SlidingEventTimeWindows.of(Time.minutes(windowMinutes), Time.minutes(slideMinutes)))
                .process(new VitalWindowRuleFunction(minSamples, windowMinutes));

        DataStream<FlinkHealthWarning> warnings = candidates
                .keyBy(warning -> warning.getElderId() + ":" + warning.getDataType())
                .process(new WarningCooldownFunction(p.getLong("warning-cooldown-seconds", 1800L)));

        warnings.addSink(new MySqlWarningSink(p.get("mysql-url",
                        "jdbc:mysql://mysql:3306/medical_doctor?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai"),
                p.get("mysql-user", "root"), p.get("mysql-password", "123456"))).name("mysql-health-warning");
        warnings.addSink(new RedisWarningSink(p.get("redis-host", "redis"), p.getInt("redis-port", 6379),
                p.getInt("redis-ttl-seconds", 1800))).name("redis-latest-warning");
        warnings.addSink(new ClickHouseWarningSink(p.get("clickhouse-url", "http://clickhouse:8123"),
                p.get("clickhouse-database", "medical_analytics"))).name("clickhouse-warning-history");

        env.execute("medical-flink-vital-realtime-job");
    }

    private static boolean supported(VitalSignEvent event) {
        return event.getElderId() != null && event.getDataType() != null && event.getDataValue() != null
                && event.getDataType() >= 1 && event.getDataType() <= 7;
    }
    private static long eventTime(VitalSignEvent event) {
        return (event.getMeasureTime() == null ? LocalDateTime.now() : event.getMeasureTime()).atZone(ZONE).toInstant().toEpochMilli();
    }

    public static class JsonVitalEventMap extends RichMapFunction<String, VitalSignEvent> {
        private transient ObjectMapper mapper;
        @Override public void open(Configuration parameters) { mapper = new ObjectMapper().registerModule(new JavaTimeModule()); }
        @Override public VitalSignEvent map(String value) {
            try { return mapper.readValue(value, VitalSignEvent.class); }
            catch (Exception ignored) { return null; }
        }
    }

    public static class VitalWindowRuleFunction extends ProcessWindowFunction<VitalSignEvent, FlinkHealthWarning, String, TimeWindow> {
        private final int minSamples; private final long windowMinutes;
        public VitalWindowRuleFunction(int minSamples, long windowMinutes) { this.minSamples=minSamples; this.windowMinutes=windowMinutes; }
        @Override public void process(String key, Context context, Iterable<VitalSignEvent> values, Collector<FlinkHealthWarning> out) {
            List<VitalSignEvent> events = new ArrayList<>(); values.forEach(events::add);
            if (events.isEmpty()) return;
            int abnormal = (int) events.stream().filter(VitalSignFlinkJob::abnormal).count();
            if (abnormal < minSamples) return;
            VitalSignEvent latest = events.stream().max(Comparator.comparingLong(VitalSignFlinkJob::eventTime)).orElse(events.get(0));
            FlinkHealthWarning warning = new FlinkHealthWarning();
            warning.setElderId(latest.getElderId()); warning.setDataType(latest.getDataType());
            warning.setWarningType(warningType(latest.getDataType()));
            warning.setWarningLevel(warningLevel(latest.getDataType(), latest.getDataValue()));
            warning.setSourceEventKey("flink:" + latest.getElderId() + ":" + latest.getDataType() + ":" + context.window().getEnd());
            String label = metricLabel(latest.getDataType());
            warning.setTitle("Continuous " + label + " abnormality (Flink)");
            warning.setContent("Flink detected " + abnormal + " abnormal samples in the latest " + windowMinutes + " minute window.");
            warning.setWarningValue(latest.getDataValue().stripTrailingZeros().toPlainString());
            warning.setThresholdValue("At least " + minSamples + " abnormal samples / " + windowMinutes + " minutes");
            warning.setWindowEnd(LocalDateTime.ofInstant(Instant.ofEpochMilli(context.window().getEnd()), ZONE));
            warning.setAbnormalCount(abnormal); out.collect(warning);
        }
    }

    public static class WarningCooldownFunction extends KeyedProcessFunction<String, FlinkHealthWarning, FlinkHealthWarning> {
        private final long cooldownSeconds; private transient ValueState<Long> lastWarning;
        public WarningCooldownFunction(long cooldownSeconds) { this.cooldownSeconds=cooldownSeconds; }
        @Override public void open(Configuration parameters) { lastWarning=getRuntimeContext().getState(new ValueStateDescriptor<>("last-warning-at", Long.class)); }
        @Override public void processElement(FlinkHealthWarning value, Context ctx, Collector<FlinkHealthWarning> out) throws Exception {
            Long last=lastWarning.value(); long now=ctx.timerService().currentProcessingTime();
            if (last == null || now-last >= cooldownSeconds*1000L) { lastWarning.update(now); out.collect(value); }
        }
    }

    private static boolean abnormal(VitalSignEvent event) {
        if (Integer.valueOf(1).equals(event.getIsAbnormal())) return true;
        double v=event.getDataValue().doubleValue();
        return switch(event.getDataType()) { case 1 -> v>=180; case 2 -> v>=110; case 3 -> v>=120 || v<=50; case 4,5 -> v>=11.1; case 6 -> v<90; case 7 -> v>=38.5; default -> false; };
    }
    private static int warningLevel(int type, BigDecimal value) { double v=value.doubleValue(); return switch(type) { case 1 -> v>=200?3:2; case 2 -> v>=120?3:2; case 3 -> v>=150||v<=40?3:2; case 4,5 -> v>=13.9?3:2; case 6 -> v<85?3:2; case 7 -> v>=39?3:2; default -> 1; }; }
    private static int warningType(int type) { return switch(type) { case 1,2 -> 1; case 4,5 -> 2; case 3 -> 3; case 7 -> 4; default -> 7; }; }
    private static String metricLabel(int type) { return switch(type) { case 1 -> "systolic blood pressure"; case 2 -> "diastolic blood pressure"; case 3 -> "heart rate"; case 4 -> "fasting blood glucose"; case 5 -> "postprandial blood glucose"; case 6 -> "blood oxygen saturation"; case 7 -> "body temperature"; default -> "vital sign"; }; }
}
