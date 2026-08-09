CREATE DATABASE IF NOT EXISTS medical_analytics;

CREATE TABLE IF NOT EXISTS medical_analytics.vital_sign_event
(
    event_id String,
    data_id Nullable(UInt64),
    elder_id UInt64,
    device_id Nullable(UInt64),
    data_type UInt8,
    data_value Decimal(10, 2),
    unit String,
    measure_time DateTime('Asia/Shanghai'),
    received_time DateTime('Asia/Shanghai'),
    source LowCardinality(String),
    is_abnormal UInt8
)
ENGINE = MergeTree
PARTITION BY toYYYYMM(measure_time)
ORDER BY (elder_id, data_type, measure_time, event_id)
TTL measure_time + INTERVAL 5 YEAR;

CREATE TABLE IF NOT EXISTS medical_analytics.vital_sign_hourly_summary
(
    bucket_start DateTime('Asia/Shanghai'),
    elder_id UInt64,
    data_type UInt8,
    sample_count UInt64,
    abnormal_count UInt64,
    avg_value Decimal(14, 4),
    min_value Decimal(10, 2),
    max_value Decimal(10, 2)
)
ENGINE = SummingMergeTree
PARTITION BY toYYYYMM(bucket_start)
ORDER BY (elder_id, data_type, bucket_start);

CREATE MATERIALIZED VIEW IF NOT EXISTS medical_analytics.mv_vital_sign_hourly_summary
TO medical_analytics.vital_sign_hourly_summary
AS SELECT
    toStartOfHour(measure_time) AS bucket_start,
    elder_id,
    data_type,
    count() AS sample_count,
    countIf(is_abnormal = 1) AS abnormal_count,
    avg(data_value) AS avg_value,
    min(data_value) AS min_value,
    max(data_value) AS max_value
FROM medical_analytics.vital_sign_event
GROUP BY bucket_start, elder_id, data_type;

CREATE TABLE IF NOT EXISTS medical_analytics.flink_warning_event
(
    source_event_key String,
    elder_id UInt64,
    data_type UInt8,
    warning_type UInt8,
    warning_level UInt8,
    abnormal_count UInt16,
    warning_value String,
    threshold_value String,
    window_end DateTime('Asia/Shanghai')
)
ENGINE = ReplacingMergeTree
PARTITION BY toYYYYMM(window_end)
ORDER BY (source_event_key)
TTL window_end + INTERVAL 5 YEAR;

CREATE TABLE IF NOT EXISTS medical_analytics.warning_hourly_summary
(
    bucket_start DateTime('Asia/Shanghai'),
    warning_level UInt8,
    warning_count UInt64,
    elder_count UInt64
)
ENGINE = SummingMergeTree
PARTITION BY toYYYYMM(bucket_start)
ORDER BY (bucket_start, warning_level);

CREATE MATERIALIZED VIEW IF NOT EXISTS medical_analytics.mv_warning_hourly_summary
TO medical_analytics.warning_hourly_summary
AS SELECT
    toStartOfHour(window_end) AS bucket_start,
    warning_level,
    count() AS warning_count,
    uniqExact(elder_id) AS elder_count
FROM medical_analytics.flink_warning_event
GROUP BY bucket_start, warning_level;
