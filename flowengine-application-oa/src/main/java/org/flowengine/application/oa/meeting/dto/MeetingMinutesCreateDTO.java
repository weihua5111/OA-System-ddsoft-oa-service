package org.flowengine.application.oa.meeting.dto;

import jakarta.validation.constraints.NotBlank;
import java.io.Serializable;
import java.util.List;
import java.util.Objects;

/**
 * 会议纪要创建DTO
 */
public class MeetingMinutesCreateDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 会议ID */
    @NotBlank(message = "会议ID不能为空")
    private String meetingId;

    /** 标题 */
    private String title;

    /** 内容 */
    @NotBlank(message = "纪要内容不能为空")
    private String content;

    /** 备注 */
    private String memo;

    /** 参与人列表 */
    private List<MinutesPersonDTO> personList;

    /** 附件列表 */
    private List<MinutesFileDTO> dataFileList;

    /** 通知内容 */
    private String noticeText;

    /** 通知类型 */
    private String noticeType;

    /** 议题列表 */
    private List<MinutesAgendaDTO> agendaList;

    public MeetingMinutesCreateDTO() {}

    public String getMeetingId() { return meetingId; }
    public void setMeetingId(String meetingId) { this.meetingId = meetingId; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }

    public String getMemo() { return memo; }
    public void setMemo(String memo) { this.memo = memo; }

    public List<MinutesPersonDTO> getPersonList() { return personList; }
    public void setPersonList(List<MinutesPersonDTO> personList) { this.personList = personList; }

    public List<MinutesFileDTO> getDataFileList() { return dataFileList; }
    public void setDataFileList(List<MinutesFileDTO> dataFileList) { this.dataFileList = dataFileList; }

    public String getNoticeText() { return noticeText; }
    public void setNoticeText(String noticeText) { this.noticeText = noticeText; }

    public String getNoticeType() { return noticeType; }
    public void setNoticeType(String noticeType) { this.noticeType = noticeType; }

    public List<MinutesAgendaDTO> getAgendaList() { return agendaList; }
    public void setAgendaList(List<MinutesAgendaDTO> agendaList) { this.agendaList = agendaList; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        MeetingMinutesCreateDTO that = (MeetingMinutesCreateDTO) o;
        return Objects.equals(meetingId, that.meetingId) &&
                Objects.equals(content, that.content);
    }

    @Override
    public int hashCode() {
        return Objects.hash(meetingId, content);
    }

    @Override
    public String toString() {
        return "MeetingMinutesCreateDTO{" +
                "meetingId='" + meetingId + '\'' +
                ", title='" + title + '\'' +
                '}';
    }
}
