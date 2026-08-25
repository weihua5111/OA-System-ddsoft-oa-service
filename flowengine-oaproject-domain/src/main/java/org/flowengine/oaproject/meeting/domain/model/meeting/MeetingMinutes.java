package org.flowengine.oaproject.meeting.domain.model.meeting;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.Objects;

public class MeetingMinutes implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long meetingId;
    private String content;
    private Long recorderId;
    private String recorderName;
    private LocalDateTime recordTime;
    private String attachments;
    private Integer reviewStatus;
    private String reviewComment;

    public MeetingMinutes() {
    }

    public MeetingMinutes(Long meetingId, String content, Long recorderId,
                          String recorderName, LocalDateTime recordTime,
                          String attachments, Integer reviewStatus, String reviewComment) {
        this.meetingId = meetingId;
        this.content = content;
        this.recorderId = recorderId;
        this.recorderName = recorderName;
        this.recordTime = recordTime;
        this.attachments = attachments;
        this.reviewStatus = reviewStatus;
        this.reviewComment = reviewComment;
    }

    public Long getMeetingId() { return meetingId; }
    public void setMeetingId(Long meetingId) { this.meetingId = meetingId; }
    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }
    public Long getRecorderId() { return recorderId; }
    public void setRecorderId(Long recorderId) { this.recorderId = recorderId; }
    public String getRecorderName() { return recorderName; }
    public void setRecorderName(String recorderName) { this.recorderName = recorderName; }
    public LocalDateTime getRecordTime() { return recordTime; }
    public void setRecordTime(LocalDateTime recordTime) { this.recordTime = recordTime; }
    public String getAttachments() { return attachments; }
    public void setAttachments(String attachments) { this.attachments = attachments; }
    public Integer getReviewStatus() { return reviewStatus; }
    public void setReviewStatus(Integer reviewStatus) { this.reviewStatus = reviewStatus; }
    public String getReviewComment() { return reviewComment; }
    public void setReviewComment(String reviewComment) { this.reviewComment = reviewComment; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        MeetingMinutes that = (MeetingMinutes) o;
        return Objects.deepEquals(
            new Object[]{meetingId, content, recorderId, recorderName, recordTime, attachments, reviewStatus, reviewComment},
            new Object[]{that.meetingId, that.content, that.recorderId, that.recorderName, that.recordTime, that.attachments, that.reviewStatus, that.reviewComment}
        );
    }

    @Override
    public int hashCode() {
        return Objects.hash(meetingId, content, recorderId, recorderName, recordTime, attachments, reviewStatus, reviewComment);
    }

    @Override
    public String toString() {
        return "MeetingMinutes{meetingId=" + meetingId + ", content='" + content + "'}";
    }
}