package org.flowengine.application.oa.meeting.dto;

import java.io.Serializable;
import java.util.Objects;

/**
 * 会议室查询DTO
 */
public class MeetingRoomQueryDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 会议室名称 */
    private String name;

    /** 设备 */
    private String device;

    /** 容纳人数 */
    private Integer capacity;

    /** 公司ID */
    private String companyId;

    public MeetingRoomQueryDTO() {}

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getDevice() { return device; }
    public void setDevice(String device) { this.device = device; }

    public Integer getCapacity() { return capacity; }
    public void setCapacity(Integer capacity) { this.capacity = capacity; }

    public String getCompanyId() { return companyId; }
    public void setCompanyId(String companyId) { this.companyId = companyId; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        MeetingRoomQueryDTO that = (MeetingRoomQueryDTO) o;
        return Objects.equals(name, that.name) && Objects.equals(companyId, that.companyId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(name, companyId);
    }

    @Override
    public String toString() {
        return "MeetingRoomQueryDTO{" +
                "name='" + name + '\'' +
                ", device='" + device + '\'' +
                ", capacity=" + capacity +
                '}';
    }
}
