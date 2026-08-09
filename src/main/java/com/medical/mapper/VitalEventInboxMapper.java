package com.medical.mapper;

import com.medical.streaming.model.VitalSignEvent;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** Idempotent MySQL event ledger for Kafka consumption. */
@Mapper
public interface VitalEventInboxMapper {

    @Insert("INSERT IGNORE INTO vital_event_inbox "
            + "(event_id, data_id, elder_id, device_id, data_type, data_value, unit, measure_time, is_abnormal, source, event_time) "
            + "VALUES (#{event.eventId}, #{event.dataId}, #{event.elderId}, #{event.deviceId}, #{event.dataType}, "
            + "#{event.dataValue}, #{event.unit}, #{event.measureTime}, #{event.isAbnormal}, #{event.source}, #{event.eventTime})")
    int insertIgnore(@Param("event") VitalSignEvent event);
}
