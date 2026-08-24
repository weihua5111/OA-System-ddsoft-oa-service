package org.flowengine.application.oa.meeting.dto;

import jakarta.validation.constraints.NotBlank;
import java.io.Serializable;
import java.util.List;
import java.util.Objects;

/**
 * 会议创建DTO
 */
public class MeetingCreateDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    private String id;

    @NotBlank(message = "会议标题不能为空")
    private String title;

    private String content;

    @NotBlank(message = "请选择会议室")
    private String roomId;

    @NotBlank(message = "请选择开始时间")
    private String startTime;

    @NotBlank(message = "请选择结束时间")
    private String endTime;

    private String deadline;
    private String type;
    private String hostUserId;
    private String logUserId;
    private String convenor;
    private String publisher;
    private List<String> participantIds;
    private List<MeetingDeptCreateDTO> oaMeetingDeptList;
    private List<MeetingAgendaCreateDTO> oaMeetingAgendaList;
    private List<MeetingFileDTO> dataFileList;
    private String noticeText;
    private String noticeType;
    private Integer noticeBeforeMinutes;
    private String contentUrl;
    private String appContentUrl;

    public MeetingCreateDTO() {}

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }

    public String getRoomId() { return roomId; }
    public void setRoomId(String roomId) { this.roomId = roomId; }

    public String getStartTime() { return startTime; }
    public void setStartTime(String startTime) { this.startTime = startTime; }

    public String getEndTime() { return endTime; }
    public void setEndTime(String endTime) { this.endTime = endTime; }

    public String getDeadline() { return deadline; }
    public void setDeadline(String deadline) { this.deadline = deadline; }

    public String getType() { return type; }
    public void setType(String type) { this.type = type; }

    public String getHostUserId() { return hostUserId; }
    public void setHostUserId(String hostUserId) { this.hostUserId = hostUserId; }

    public String getLogUserId() { return logUserId; }
    public void setLogUserId(String logUserId) { this.logUserId = logUserId; }

    public String getConvenor() { return convenor; }
    public void setConvenor(String convenor) { this.convenor = convenor; }

    public String getPublisher() { return publisher; }
    public void setPublisher(String publisher) { this.publisher = publisher; }

    public List<String> getParticipantIds() { return participantIds; }
    public void setParticipantIds(List<String> participantIds) { this.participantIds = participantIds; }

    public List<MeetingDeptCreateDTO> getOaMeetingDeptList() { return oaMeetingDeptList; }
    public void setOaMeetingDeptList(List<MeetingDeptCreateDTO> oaMeetingDeptList) { this.oaMeetingDeptList = oaMeetingDeptList; }

    public List<MeetingAgendaCreateDTO> getOaMeetingAgendaList() { return oaMeetingAgendaList; }
    public void setOaMeetingAgendaList(List<MeetingAgendaCreateDTO> oaMeetingAgendaList) { this.oaMeetingAgendaList = oaMeetingAgendaList; }

    public List<MeetingFileDTO> getDataFileList() { return dataFileList; }
    public void setDataFileList(List<MeetingFileDTO> dataFileList) { this.dataFileList = dataFileList; }

    public String getNoticeText() { return noticeText; }
    public void setNoticeText(String noticeText) { this.noticeText = noticeText; }

    public String getNoticeType() { return noticeType; }
    public void setNoticeType(String noticeType) { this.noticeType = noticeType; }

    public Integer getNoticeBeforeMinutes() { return noticeBeforeMinutes; }
    public void setNoticeBeforeMinutes(Integer noticeBeforeMinutes) { this.noticeBeforeMinutes = noticeBeforeMinutes; }

    public String getContentUrl() { return contentUrl; }
    public void setContentUrl(String contentUrl) { this.contentUrl = contentUrl; }

    public String getAppContentUrl() { return appContentUrl; }
    public void setAppContentUrl(String appContentUrl) { this.appContentUrl = appContentUrl; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        MeetingCreateDTO that = (MeetingCreateDTO) o;
        return Objects.equals(id, that.id) &&
                Objects.equals(title, that.title) &&
                Objects.equals(roomId, that.roomId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, title, roomId);
    }

    @Override
    public String toString() {
        return "MeetingCreateDTO{" +
                "id='" + id + '\'' +
                ", title='" + title + '\'' +
                ", roomId='" + roomId + '\'' +
                ", startTime='" + startTime + '\'' +
                ", endTime='" + endTime + '\'' +
                '}';
    }
}
