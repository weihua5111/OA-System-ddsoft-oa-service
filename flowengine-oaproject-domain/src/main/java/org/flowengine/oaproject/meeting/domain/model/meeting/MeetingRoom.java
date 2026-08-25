package org.flowengine.oaproject.meeting.domain.model.meeting;

import org.flowengine.domain.Entity;

import java.time.LocalDateTime;

/**
 * 会议室实体
 *
 * @author 陈伟华
 * @since JDK 25
 */
public class MeetingRoom extends Entity<MeetingRoom> {

    private String roomName;
    private Integer capacity;
    private String location;
    private String equipment;
    private Integer status;
    private Long deptId;
    private Long adminUserId;

    public MeetingRoom() {
    }

    public MeetingRoom(Long aggregateId, String entityId) {
        initEntity(aggregateId, entityId);
    }

    public String getRoomName() { return roomName; }
    public void setRoomName(String roomName) { this.roomName = roomName; }
    public Integer getCapacity() { return capacity; }
    public void setCapacity(Integer capacity) { this.capacity = capacity; }
    public String getLocation() { return location; }
    public void setLocation(String location) { this.location = location; }
    public String getEquipment() { return equipment; }
    public void setEquipment(String equipment) { this.equipment = equipment; }
    public Integer getStatus() { return status; }
    public void setStatus(Integer status) { this.status = status; }
    public Long getDeptId() { return deptId; }
    public void setDeptId(Long deptId) { this.deptId = deptId; }
    public Long getAdminUserId() { return adminUserId; }
    public void setAdminUserId(Long adminUserId) { this.adminUserId = adminUserId; }
    public String getEntityId() { return super.getEntityId(); }
    public Long getAggregateId() { return super.getAggregateId(); }
    public LocalDateTime getCreateTime() { return super.getCreateTime(); }
    public LocalDateTime getUpdateTime() { return super.getUpdateTime(); }
    public Long getVersion() { return super.getVersion(); }

    public boolean isAvailable() {
        return this.status != null && this.status == 1;
    }

    @Override
    protected Class<MeetingRoom> getType() {
        return MeetingRoom.class;
    }
}