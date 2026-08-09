package com.medical.flink.model;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public class FlinkHealthWarning implements Serializable {
    private String sourceEventKey;
    private Long elderId;
    private Integer dataType;
    private Integer warningType;
    private Integer warningLevel;
    private String title;
    private String content;
    private String warningValue;
    private String thresholdValue;
    private LocalDateTime windowEnd;
    private int abnormalCount;
    public String getSourceEventKey(){return sourceEventKey;} public void setSourceEventKey(String v){sourceEventKey=v;}
    public Long getElderId(){return elderId;} public void setElderId(Long v){elderId=v;}
    public Integer getDataType(){return dataType;} public void setDataType(Integer v){dataType=v;}
    public Integer getWarningType(){return warningType;} public void setWarningType(Integer v){warningType=v;}
    public Integer getWarningLevel(){return warningLevel;} public void setWarningLevel(Integer v){warningLevel=v;}
    public String getTitle(){return title;} public void setTitle(String v){title=v;}
    public String getContent(){return content;} public void setContent(String v){content=v;}
    public String getWarningValue(){return warningValue;} public void setWarningValue(String v){warningValue=v;}
    public String getThresholdValue(){return thresholdValue;} public void setThresholdValue(String v){thresholdValue=v;}
    public LocalDateTime getWindowEnd(){return windowEnd;} public void setWindowEnd(LocalDateTime v){windowEnd=v;}
    public int getAbnormalCount(){return abnormalCount;} public void setAbnormalCount(int v){abnormalCount=v;}
}
