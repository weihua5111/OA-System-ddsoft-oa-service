package org.flowengine.application.oa.meeting.dto;

import java.io.Serializable;
import java.util.Objects;

/**
 * 会议纪要议题DTO
 */
public class MinutesAgendaDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    private String id;
    private String meetingId;
    private Integer sort;
    private String title;
    private String content;
    private String conclusion;
    private String reportDeptId;
    private String reportUserId;

    public MinutesAgendaDTO() {}

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getMeetingId() { return meetingId; }
    public void setMeetingId(String meetingId) { this.meetingId = meetingId; }

    public Integer getSort() { return sort; }
    public void setSort(Integer sort) { this.sort = sort; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }

    public String getConclusion() { return conclusion; }
    public void setConclusion(String conclusion) { this.conclusion = conclusion; }

    public String getReportDeptId() { return reportDeptId; }
    public void setReportDeptId(String reportDeptId) { this.reportDeptId = reportDeptId; }

    public String getReportUserId() { return reportUserId; }
    public void setReportUserId(String reportUserId) { this.reportUserId = reportUserId; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        MinutesAgendaDTO that = (MinutesAgendaDTO) o;
        return Objects.equals(id, that.id) && Objects.equals(meetingId, that.meetingId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, meetingId);
    }

    @Override
    public String toString() {
        return "MinutesAgendaDTO{" +
                "id='" + id + '\'' +
                ", meetingId='" + meetingId + '\'' +
                ", sort=" + sort +
                ", title='" + title + '\'' +
                '}';
    }
}
