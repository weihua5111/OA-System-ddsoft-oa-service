package org.flowengine.oaproject.meeting.domain.model.meeting;

import jakarta.validation.constraints.NotBlank;
import org.flowengine.domain.AggregateRoot;
import org.flowengine.domain.event.DomainEvent;

import java.time.LocalDateTime;

/**
 * 会议聚合根
 * @author 陈伟华
 * @since JDK 25
 */
public class Meeting extends AggregateRoot<Meeting> {

    @NotBlank(message = "会议主题不能为空")
    private String meetingTitle;

    private Integer meetingType;
    private Long hostUserId;
    private Integer status;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private String location;

    public Meeting() {
    }

    public String getMeetingTitle() { return meetingTitle; }
    public void setMeetingTitle(String meetingTitle) { this.meetingTitle = meetingTitle; }
    public Integer getMeetingType() { return meetingType; }
    public void setMeetingType(Integer meetingType) { this.meetingType = meetingType; }
    public Long getHostUserId() { return hostUserId; }
    public void setHostUserId(Long hostUserId) { this.hostUserId = hostUserId; }
    public Integer getStatus() { return status; }
    public void setStatus(Integer status) { this.status = status; }
    public LocalDateTime getStartTime() { return startTime; }
    public void setStartTime(LocalDateTime startTime) { this.startTime = startTime; }
    public LocalDateTime getEndTime() { return endTime; }
    public void setEndTime(LocalDateTime endTime) { this.endTime = endTime; }
    public String getLocation() { return location; }
    public void setLocation(String location) { this.location = location; }

    public void start() {
        if (this.status != null && this.status == 1) {
            this.status = 2;
        }
    }

    public void finish() {
        if (this.status != null && this.status == 2) {
            this.status = 3;
            this.endTime = LocalDateTime.now();
        }
    }

    @Override
    protected Class<Meeting> getType() {
        return Meeting.class;
    }

    @Override
    public void applyEvent(DomainEvent event) {
    }
}