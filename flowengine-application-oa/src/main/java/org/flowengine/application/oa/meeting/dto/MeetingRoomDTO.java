package org.flowengine.application.oa.meeting.dto;

import java.io.Serializable;
import java.util.List;
import java.util.Objects;

/**
 * 会议室DTO
 */
public class MeetingRoomDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 会议室ID */
    private String id;

    /** 会议室名称 */
    private String name;

    /** 位置 */
    private String location;

    /** 地址 */
    private String address;

    /** 容纳人数 */
    private Integer capacity;

    /** 类型 */
    private String type;

    /** 类型值 */
    private String typeVal;

    /** 设备 */
    private String device;

    /** 备注 */
    private String memo;

    /** 开放日期 */
    private String openDays;

    /** 开始开放时间 */
    private String beginOpenTime;

    /** 结束开放时间 */
    private String endOpenTime;

    /** 公司ID */
    private String companyId;

    /** 公司 */
    private MeetingRoomCompanyDTO company;

    /** 状态 */
    private Integer status;

    /** 图片列表 */
    private List<MeetingRoomPictureDTO> picList;

    public MeetingRoomDTO() {}

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getLocation() { return location; }
    public void setLocation(String location) { this.location = location; }

    public String getAddress() { return address; }
    public void setAddress(String address) { this.address = address; }

    public Integer getCapacity() { return capacity; }
    public void setCapacity(Integer capacity) { this.capacity = capacity; }

    public String getType() { return type; }
    public void setType(String type) { this.type = type; }

    public String getTypeVal() { return typeVal; }
    public void setTypeVal(String typeVal) { this.typeVal = typeVal; }

    public String getDevice() { return device; }
    public void setDevice(String device) { this.device = device; }

    public String getMemo() { return memo; }
    public void setMemo(String memo) { this.memo = memo; }

    public String getOpenDays() { return openDays; }
    public void setOpenDays(String openDays) { this.openDays = openDays; }

    public String getBeginOpenTime() { return beginOpenTime; }
    public void setBeginOpenTime(String beginOpenTime) { this.beginOpenTime = beginOpenTime; }

    public String getEndOpenTime() { return endOpenTime; }
    public void setEndOpenTime(String endOpenTime) { this.endOpenTime = endOpenTime; }

    public String getCompanyId() { return companyId; }
    public void setCompanyId(String companyId) { this.companyId = companyId; }

    public MeetingRoomCompanyDTO getCompany() { return company; }
    public void setCompany(MeetingRoomCompanyDTO company) { this.company = company; }

    public Integer getStatus() { return status; }
    public void setStatus(Integer status) { this.status = status; }

    public List<MeetingRoomPictureDTO> getPicList() { return picList; }
    public void setPicList(List<MeetingRoomPictureDTO> picList) { this.picList = picList; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        MeetingRoomDTO that = (MeetingRoomDTO) o;
        return Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    @Override
    public String toString() {
        return "MeetingRoomDTO{" +
                "id='" + id + '\'' +
                ", name='" + name + '\'' +
                ", location='" + location + '\'' +
                '}';
    }
}
