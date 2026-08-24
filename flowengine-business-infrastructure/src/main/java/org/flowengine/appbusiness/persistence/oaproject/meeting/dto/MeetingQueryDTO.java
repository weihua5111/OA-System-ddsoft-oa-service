package org.flowengine.appbusiness.persistence.oaproject.meeting.dto;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 会议查询DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
public class MeetingQueryDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    private String keyword;
    private Integer status;
    private Integer meetingType;
    private Long hostUserId;
    private Long meetingRoomId;
    private LocalDateTime startTimeFrom;
    private LocalDateTime startTimeTo;
    private LocalDateTime endTimeFrom;
    private LocalDateTime endTimeTo;
    private Long createBy;
    private Long tenantId;
    private Integer pageNo;
    private Integer pageSize;

    public MeetingQueryDTO() {}

    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }
    public Integer getStatus() { return status; }
    public void setStatus(Integer status) { this.status = status; }
    public Integer getMeetingType() { return meetingType; }
    public void setMeetingType(Integer meetingType) { this.meetingType = meetingType; }
    public Long getHostUserId() { return hostUserId; }
    public void setHostUserId(Long hostUserId) { this.hostUserId = hostUserId; }
    public Long getMeetingRoomId() { return meetingRoomId; }
    public void setMeetingRoomId(Long meetingRoomId) { this.meetingRoomId = meetingRoomId; }
    public LocalDateTime getStartTimeFrom() { return startTimeFrom; }
    public void setStartTimeFrom(LocalDateTime startTimeFrom) { this.startTimeFrom = startTimeFrom; }
    public LocalDateTime getStartTimeTo() { return startTimeTo; }
    public void setStartTimeTo(LocalDateTime startTimeTo) { this.startTimeTo = startTimeTo; }
    public LocalDateTime getEndTimeFrom() { return endTimeFrom; }
    public void setEndTimeFrom(LocalDateTime endTimeFrom) { this.endTimeFrom = endTimeFrom; }
    public LocalDateTime getEndTimeTo() { return endTimeTo; }
    public void setEndTimeTo(LocalDateTime endTimeTo) { this.endTimeTo = endTimeTo; }
    public Long getCreateBy() { return createBy; }
    public void setCreateBy(Long createBy) { this.createBy = createBy; }
    public Long getTenantId() { return tenantId; }
    public void setTenantId(Long tenantId) { this.tenantId = tenantId; }
    public Integer getPageNo() { return pageNo; }
    public void setPageNo(Integer pageNo) { this.pageNo = pageNo; }
    public Integer getPageSize() { return pageSize; }
    public void setPageSize(Integer pageSize) { this.pageSize = pageSize; }
}
