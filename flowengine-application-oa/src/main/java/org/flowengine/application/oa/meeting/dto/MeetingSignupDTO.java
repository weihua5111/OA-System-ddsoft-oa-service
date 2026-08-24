package org.flowengine.application.oa.meeting.dto;

import jakarta.validation.constraints.NotBlank;
import java.io.Serializable;
import java.util.Objects;

/**
 * 会议报名DTO
 */
public class MeetingSignupDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 会议ID */
    @NotBlank(message = "会议ID不能为空")
    private String meetingId;

    /** 备注 */
    private String memo;

    /** 报名标记 */
    private String joinFlag;

    public MeetingSignupDTO() {}

    public String getMeetingId() { return meetingId; }
    public void setMeetingId(String meetingId) { this.meetingId = meetingId; }

    public String getMemo() { return memo; }
    public void setMemo(String memo) { this.memo = memo; }

    public String getJoinFlag() { return joinFlag; }
    public void setJoinFlag(String joinFlag) { this.joinFlag = joinFlag; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        MeetingSignupDTO that = (MeetingSignupDTO) o;
        return Objects.equals(meetingId, that.meetingId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(meetingId);
    }

    @Override
    public String toString() {
        return "MeetingSignupDTO{" +
                "meetingId='" + meetingId + '\'' +
                ", memo='" + memo + '\'' +
                '}';
    }
}
