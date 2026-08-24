package org.flowengine.application.oa.meeting.dto;

import jakarta.validation.constraints.NotBlank;
import java.io.Serializable;
import java.util.List;
import java.util.Objects;

/**
 * 会议部门报名DTO
 */
public class MeetingDeptSignupDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 会议ID */
    @NotBlank(message = "会议ID不能为空")
    private String meetingId;

    /** 部门ID */
    private String deptId;

    /** 备注 */
    private String memo;

    /** 报名标记 */
    private String joinFlag;

    /** 内容URL */
    private String contentUrl;

    /** APP内容URL */
    private String appContentUrl;

    /** 部门人员列表 */
    private List<DeptPersonDTO> oaMeetingDeptPersonList;

    public MeetingDeptSignupDTO() {}

    public String getMeetingId() { return meetingId; }
    public void setMeetingId(String meetingId) { this.meetingId = meetingId; }

    public String getDeptId() { return deptId; }
    public void setDeptId(String deptId) { this.deptId = deptId; }

    public String getMemo() { return memo; }
    public void setMemo(String memo) { this.memo = memo; }

    public String getJoinFlag() { return joinFlag; }
    public void setJoinFlag(String joinFlag) { this.joinFlag = joinFlag; }

    public String getContentUrl() { return contentUrl; }
    public void setContentUrl(String contentUrl) { this.contentUrl = contentUrl; }

    public String getAppContentUrl() { return appContentUrl; }
    public void setAppContentUrl(String appContentUrl) { this.appContentUrl = appContentUrl; }

    public List<DeptPersonDTO> getOaMeetingDeptPersonList() { return oaMeetingDeptPersonList; }
    public void setOaMeetingDeptPersonList(List<DeptPersonDTO> oaMeetingDeptPersonList) { this.oaMeetingDeptPersonList = oaMeetingDeptPersonList; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        MeetingDeptSignupDTO that = (MeetingDeptSignupDTO) o;
        return Objects.equals(meetingId, that.meetingId) &&
                Objects.equals(deptId, that.deptId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(meetingId, deptId);
    }

    @Override
    public String toString() {
        return "MeetingDeptSignupDTO{" +
                "meetingId='" + meetingId + '\'' +
                ", deptId='" + deptId + '\'' +
                '}';
    }
}

/**
 * 部门人员DTO
 */
class DeptPersonDTO implements Serializable {
    private static final long serialVersionUID = 1L;
    private String userId;
    private String type;

    public DeptPersonDTO() {}

    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }

    public String getType() { return type; }
    public void setType(String type) { this.type = type; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        DeptPersonDTO that = (DeptPersonDTO) o;
        return Objects.equals(userId, that.userId) && Objects.equals(type, that.type);
    }

    @Override
    public int hashCode() { return Objects.hash(userId, type); }

    @Override
    public String toString() { return "DeptPersonDTO{userId='" + userId + "', type='" + type + "'}"; }
}
