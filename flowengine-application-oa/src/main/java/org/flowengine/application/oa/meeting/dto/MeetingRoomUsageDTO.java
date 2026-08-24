package org.flowengine.application.oa.meeting.dto;

import java.io.Serializable;
import java.util.Objects;

/**
 * 会议室占用DTO
 */
public class MeetingRoomUsageDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** ID */
    private String id;

    /** 会议ID */
    private String meetingId;

    /** 会议 */
    private MeetingBriefDTO meeting;

    public MeetingRoomUsageDTO() {}

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getMeetingId() { return meetingId; }
    public void setMeetingId(String meetingId) { this.meetingId = meetingId; }

    public MeetingBriefDTO getMeeting() { return meeting; }
    public void setMeeting(MeetingBriefDTO meeting) { this.meeting = meeting; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        MeetingRoomUsageDTO that = (MeetingRoomUsageDTO) o;
        return Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    @Override
    public String toString() {
        return "MeetingRoomUsageDTO{" +
                "id='" + id + '\'' +
                ", meetingId='" + meetingId + '\'' +
                '}';
    }
}

/**
 * 会议简要DTO
 */
class MeetingBriefDTO implements Serializable {
    private static final long serialVersionUID = 1L;
    private String id;
    private String title;
    private String beginDate;
    private String endDate;

    public MeetingBriefDTO() {}

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getBeginDate() { return beginDate; }
    public void setBeginDate(String beginDate) { this.beginDate = beginDate; }

    public String getEndDate() { return endDate; }
    public void setEndDate(String endDate) { this.endDate = endDate; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        MeetingBriefDTO that = (MeetingBriefDTO) o;
        return Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() { return Objects.hash(id); }

    @Override
    public String toString() { return "MeetingBriefDTO{id='" + id + "', title='" + title + "'}"; }
}
