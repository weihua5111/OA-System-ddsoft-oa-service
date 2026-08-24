package org.flowengine.application.oa.meeting.dto;

import java.io.Serializable;
import java.util.List;
import java.util.Objects;

/**
 * 会议详情DTO
 */
public class MeetingDetailDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 会议ID */
    private String id;

    /** 会议标题 */
    private String title;

    /** 会议内容 */
    private String content;

    /** 会议室ID */
    private String roomId;

    /** 会议室名称 */
    private String roomName;

    /** 开始时间 */
    private String startTime;

    /** 结束时间 */
    private String endTime;

    /** 报名截止时间 */
    private String deadline;

    /** 状态 */
    private String status;

    /** 类型 */
    private String type;

    /** 类型名称 */
    private String typeName;

    /** 主持人ID */
    private String hostUserId;

    /** 主持人 */
    private MeetingDetailMemberDTO hostUser;

    /** 记录人ID */
    private String logUserId;

    /** 记录人 */
    private MeetingDetailMemberDTO logUser;

    /** 召集人 */
    private String convenor;

    /** 发布人 */
    private String publisher;

    /** 参与人列表 */
    private List<MeetingDetailMemberDTO> participants;

    /** 参与人ID列表 */
    private List<String> participantIds;

    /** 参与部门列表 */
    private List<MeetingDetailDeptDTO> oaMeetingDeptList;

    /** 附件列表 */
    private List<MeetingDetailFileDTO> dataFileList;

    /** 相关数据 */
    private List<MeetingDetailSysDataDTO> sysDataList;

    /** 创建人 */
    private String createBy;

    /** 创建时间 */
    private String createDate;

    /** 创建时间 */
    private String createTime;

    /** 更新时间 */
    private String updateTime;

    /** 报名标记 */
    private String joinFlag;

    /** 签到标记 */
    private String signFlag;

    /** 已读标记 */
    private Integer readFlag;

    /** 通知内容 */
    private String noticeText;

    /** 通知类型 */
    private String noticeType;

    /** 提前通知分钟数 */
    private Integer noticeBeforeMinutes;

    /** 议题列表 */
    private List<MeetingDetailAgendaDTO> agendaList;

    public MeetingDetailDTO() {}

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }

    public String getRoomId() { return roomId; }
    public void setRoomId(String roomId) { this.roomId = roomId; }

    public String getRoomName() { return roomName; }
    public void setRoomName(String roomName) { this.roomName = roomName; }

    public String getStartTime() { return startTime; }
    public void setStartTime(String startTime) { this.startTime = startTime; }

    public String getEndTime() { return endTime; }
    public void setEndTime(String endTime) { this.endTime = endTime; }

    public String getDeadline() { return deadline; }
    public void setDeadline(String deadline) { this.deadline = deadline; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getType() { return type; }
    public void setType(String type) { this.type = type; }

    public String getTypeName() { return typeName; }
    public void setTypeName(String typeName) { this.typeName = typeName; }

    public String getHostUserId() { return hostUserId; }
    public void setHostUserId(String hostUserId) { this.hostUserId = hostUserId; }

    public MeetingDetailMemberDTO getHostUser() { return hostUser; }
    public void setHostUser(MeetingDetailMemberDTO hostUser) { this.hostUser = hostUser; }

    public String getLogUserId() { return logUserId; }
    public void setLogUserId(String logUserId) { this.logUserId = logUserId; }

    public MeetingDetailMemberDTO getLogUser() { return logUser; }
    public void setLogUser(MeetingDetailMemberDTO logUser) { this.logUser = logUser; }

    public String getConvenor() { return convenor; }
    public void setConvenor(String convenor) { this.convenor = convenor; }

    public String getPublisher() { return publisher; }
    public void setPublisher(String publisher) { this.publisher = publisher; }

    public List<MeetingDetailMemberDTO> getParticipants() { return participants; }
    public void setParticipants(List<MeetingDetailMemberDTO> participants) { this.participants = participants; }

    public List<String> getParticipantIds() { return participantIds; }
    public void setParticipantIds(List<String> participantIds) { this.participantIds = participantIds; }

    public List<MeetingDetailDeptDTO> getOaMeetingDeptList() { return oaMeetingDeptList; }
    public void setOaMeetingDeptList(List<MeetingDetailDeptDTO> oaMeetingDeptList) { this.oaMeetingDeptList = oaMeetingDeptList; }

    public List<MeetingDetailFileDTO> getDataFileList() { return dataFileList; }
    public void setDataFileList(List<MeetingDetailFileDTO> dataFileList) { this.dataFileList = dataFileList; }

    public List<MeetingDetailSysDataDTO> getSysDataList() { return sysDataList; }
    public void setSysDataList(List<MeetingDetailSysDataDTO> sysDataList) { this.sysDataList = sysDataList; }

    public String getCreateBy() { return createBy; }
    public void setCreateBy(String createBy) { this.createBy = createBy; }

    public String getCreateDate() { return createDate; }
    public void setCreateDate(String createDate) { this.createDate = createDate; }

    public String getCreateTime() { return createTime; }
    public void setCreateTime(String createTime) { this.createTime = createTime; }

    public String getUpdateTime() { return updateTime; }
    public void setUpdateTime(String updateTime) { this.updateTime = updateTime; }

    public String getJoinFlag() { return joinFlag; }
    public void setJoinFlag(String joinFlag) { this.joinFlag = joinFlag; }

    public String getSignFlag() { return signFlag; }
    public void setSignFlag(String signFlag) { this.signFlag = signFlag; }

    public Integer getReadFlag() { return readFlag; }
    public void setReadFlag(Integer readFlag) { this.readFlag = readFlag; }

    public String getNoticeText() { return noticeText; }
    public void setNoticeText(String noticeText) { this.noticeText = noticeText; }

    public String getNoticeType() { return noticeType; }
    public void setNoticeType(String noticeType) { this.noticeType = noticeType; }

    public Integer getNoticeBeforeMinutes() { return noticeBeforeMinutes; }
    public void setNoticeBeforeMinutes(Integer noticeBeforeMinutes) { this.noticeBeforeMinutes = noticeBeforeMinutes; }

    public List<MeetingDetailAgendaDTO> getAgendaList() { return agendaList; }
    public void setAgendaList(List<MeetingDetailAgendaDTO> agendaList) { this.agendaList = agendaList; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        MeetingDetailDTO that = (MeetingDetailDTO) o;
        return Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    @Override
    public String toString() {
        return "MeetingDetailDTO{" +
                "id='" + id + '\'' +
                ", title='" + title + '\'' +
                ", roomId='" + roomId + '\'' +
                ", startTime='" + startTime + '\'' +
                ", status='" + status + '\'' +
                '}';
    }
}
