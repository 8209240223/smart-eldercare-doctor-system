-- 实时体征计算优化：支持按老人、指标和测量时间快速读取滑动窗口数据。
-- 已存在的数据库可单独执行本脚本；新库会由 src/main/resources/db/schema.sql 自动创建。
ALTER TABLE vital_sign_data
    ADD INDEX idx_elder_type_measure (elder_id, data_type, measure_time);
