package org.flowengine.application.oa.meeting.dto;

import java.io.Serializable;
import java.util.Objects;

/**
 * 会议议题DTO
 *
 * @author 陈伟华
 */
public class MeetingAgendaCreateDTO implements Serializable {

    private static final long serialVersionUID = 1L;
    private Integer sort;
    private String title;
    private String content;
    private String reportDeptId;
    private String reportUserId;

    public MeetingAgendaCreateDTO() {}

    public Integer getSort() { return sort; }
    public void setSort(Integer sort) { this.sort = sort; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }

    public String getReportDeptId() { return reportDeptId; }
    public void setReportDeptId(String reportDeptId) { this.reportDeptId = reportDeptId; }

    public String getReportUserId() { return reportUserId; }
    public void setReportUserId(String reportUserId) { this.reportUserId = reportUserId; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        MeetingAgendaCreateDTO that = (MeetingAgendaCreateDTO) o;
        return Objects.equals(sort, that.sort) && Objects.equals(title, that.title) &&
                Objects.equals(content, that.content) && Objects.equals(reportDeptId, that.reportDeptId) &&
                Objects.equals(reportUserId, that.reportUserId);
    }

    @Override
    public int hashCode() { return Objects.hash(sort, title, content, reportDeptId, reportUserId); }

    @Override
    public String toString() { return "MeetingAgendaCreateDTO{sort=" + sort + ", title='" + title + "'}"; }
}
