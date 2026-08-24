package org.flowengine.application.oa.meeting.dto;

import java.io.Serializable;
import java.util.Objects;

/**
 * 会议系统数据DTO（MeetingDetailDTO专用）
 */
public class MeetingDetailSysDataDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    private String dataName;
    private String dataUrl;
    private String appDataUrl;
    private String type;

    public MeetingDetailSysDataDTO() {}

    public String getDataName() { return dataName; }
    public void setDataName(String dataName) { this.dataName = dataName; }

    public String getDataUrl() { return dataUrl; }
    public void setDataUrl(String dataUrl) { this.dataUrl = dataUrl; }

    public String getAppDataUrl() { return appDataUrl; }
    public void setAppDataUrl(String appDataUrl) { this.appDataUrl = appDataUrl; }

    public String getType() { return type; }
    public void setType(String type) { this.type = type; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        MeetingDetailSysDataDTO that = (MeetingDetailSysDataDTO) o;
        return Objects.equals(dataName, that.dataName) && Objects.equals(type, that.type);
    }

    @Override
    public int hashCode() {
        return Objects.hash(dataName, type);
    }

    @Override
    public String toString() {
        return "MeetingDetailSysDataDTO{" +
                "dataName='" + dataName + '\'' +
                ", type='" + type + '\'' +
                '}';
    }
}
