package com.medical.flink.model;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Must remain wire-compatible with com.medical.streaming.model.VitalSignEvent. */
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
    public String getEventId() { return eventId; } public void setEventId(String v) { eventId=v; }
    public Long getDataId() { return dataId; } public void setDataId(Long v) { dataId=v; }
    public Long getElderId() { return elderId; } public void setElderId(Long v) { elderId=v; }
    public Long getDeviceId() { return deviceId; } public void setDeviceId(Long v) { deviceId=v; }
    public Integer getDataType() { return dataType; } public void setDataType(Integer v) { dataType=v; }
    public BigDecimal getDataValue() { return dataValue; } public void setDataValue(BigDecimal v) { dataValue=v; }
    public String getUnit() { return unit; } public void setUnit(String v) { unit=v; }
    public LocalDateTime getMeasureTime() { return measureTime; } public void setMeasureTime(LocalDateTime v) { measureTime=v; }
    public Integer getIsAbnormal() { return isAbnormal; } public void setIsAbnormal(Integer v) { isAbnormal=v; }
    public String getSource() { return source; } public void setSource(String v) { source=v; }
    public LocalDateTime getEventTime() { return eventTime; } public void setEventTime(LocalDateTime v) { eventTime=v; }
}
