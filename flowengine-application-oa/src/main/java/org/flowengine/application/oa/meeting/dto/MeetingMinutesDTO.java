package org.flowengine.application.oa.meeting.dto;

import java.util.List;
import java.util.Objects;

/**
 * 会议纪要DTO
 */
public class MeetingMinutesDTO {

    private static final long serialVersionUID = 1L;

    /** ID */
    private String id;

    /** 会议ID */
    private String meetingId;

    /** 标题 */
    private String title;

    /** 内容 */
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

    /** 创建人 */
    private String createBy;

    /** 创建时间 */
    private String createDate;

    public MeetingMinutesDTO() {}

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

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

    public String getCreateBy() { return createBy; }
    public void setCreateBy(String createBy) { this.createBy = createBy; }

    public String getCreateDate() { return createDate; }
    public void setCreateDate(String createDate) { this.createDate = createDate; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        MeetingMinutesDTO that = (MeetingMinutesDTO) o;
        return Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    @Override
    public String toString() {
        return "MeetingMinutesDTO{" +
                "id='" + id + '\'' +
                ", meetingId='" + meetingId + '\'' +
                ", title='" + title + '\'' +
                '}';
    }
}
