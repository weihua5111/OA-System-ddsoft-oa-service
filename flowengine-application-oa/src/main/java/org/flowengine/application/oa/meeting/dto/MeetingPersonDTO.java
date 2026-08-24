package org.flowengine.application.oa.meeting.dto;

import java.io.Serializable;
import java.util.Objects;

/**
 * 会议参与人DTO
 */
public class MeetingPersonDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** ID */
    private String id;

    /** 用户ID */
    private String userId;

    /** 用户信息 */
    private MeetingPersonMemberDTO user;

    /** 类型 */
    private String type;

    /** 报名标记 */
    private String joinFlag;

    /** 签到标记 */
    private String signFlag;

    /** 已读标记 */
    private Integer readFlag;

    /** 备注 */
    private String memo;

    public MeetingPersonDTO() {}

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }

    public MeetingPersonMemberDTO getUser() { return user; }
    public void setUser(MeetingPersonMemberDTO user) { this.user = user; }

    public String getType() { return type; }
    public void setType(String type) { this.type = type; }

    public String getJoinFlag() { return joinFlag; }
    public void setJoinFlag(String joinFlag) { this.joinFlag = joinFlag; }

    public String getSignFlag() { return signFlag; }
    public void setSignFlag(String signFlag) { this.signFlag = signFlag; }

    public Integer getReadFlag() { return readFlag; }
    public void setReadFlag(Integer readFlag) { this.readFlag = readFlag; }

    public String getMemo() { return memo; }
    public void setMemo(String memo) { this.memo = memo; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        MeetingPersonDTO that = (MeetingPersonDTO) o;
        return Objects.equals(id, that.id) && Objects.equals(userId, that.userId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, userId);
    }

    @Override
    public String toString() {
        return "MeetingPersonDTO{" +
                "id='" + id + '\'' +
                ", userId='" + userId + '\'' +
                ", type='" + type + '\'' +
                '}';
    }
}
