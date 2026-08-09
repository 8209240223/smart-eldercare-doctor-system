package com.medical.streaming.model;

import com.medical.entity.VitalSignData;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/** Stable JSON contract used by Spring Kafka and the independent Flink job. */
public class VitalSignEvent implements Serializable {
    private String eventId;
    private Long dataId;
    private Long elderId;
    private Long deviceId;
    private Integer dataType;
    private BigDecimal dataValue;
    private String unit;
    private LocalDateTime measureTime;
    private Integer isAbnormal;
    private String source;
    private LocalDateTime eventTime;

    public static VitalSignEvent from(VitalSignData data, String source) {
        VitalSignEvent event = new VitalSignEvent();
        event.eventId = UUID.randomUUID().toString();
        event.dataId = data.getId();
        event.elderId = data.getElderId();
        event.deviceId = data.getDeviceId();
        event.dataType = data.getDataType();
        event.dataValue = data.getDataValue();
        event.unit = data.getUnit();
        event.measureTime = data.getMeasureTime();
        event.isAbnormal = data.getIsAbnormal();
        event.source = source;
        event.eventTime = LocalDateTime.now();
        return event;
    }

    public String getEventId() { return eventId; }
    public void setEventId(String eventId) { this.eventId = eventId; }
    public Long getDataId() { return dataId; }
    public void setDataId(Long dataId) { this.dataId = dataId; }
    public Long getElderId() { return elderId; }
    public void setElderId(Long elderId) { this.elderId = elderId; }
    public Long getDeviceId() { return deviceId; }
    public void setDeviceId(Long deviceId) { this.deviceId = deviceId; }
    public Integer getDataType() { return dataType; }
    public void setDataType(Integer dataType) { this.dataType = dataType; }
    public BigDecimal getDataValue() { return dataValue; }
    public void setDataValue(BigDecimal dataValue) { this.dataValue = dataValue; }
    public String getUnit() { return unit; }
    public void setUnit(String unit) { this.unit = unit; }
    public LocalDateTime getMeasureTime() { return measureTime; }
    public void setMeasureTime(LocalDateTime measureTime) { this.measureTime = measureTime; }
    public Integer getIsAbnormal() { return isAbnormal; }
    public void setIsAbnormal(Integer isAbnormal) { this.isAbnormal = isAbnormal; }
    public String getSource() { return source; }
    public void setSource(String source) { this.source = source; }
    public LocalDateTime getEventTime() { return eventTime; }
    public void setEventTime(LocalDateTime eventTime) { this.eventTime = eventTime; }
}
