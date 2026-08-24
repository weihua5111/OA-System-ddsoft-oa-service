package org.flowengine.application.oa.meeting.dto;

import java.io.Serializable;
import java.util.Objects;

/**
 * 会议日志DTO
 */
public class MeetingLogDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** ID */
    private String id;

    /** 关联表ID */
    private String tableId;

    /** 用户ID */
    private String userId;

    /** 用户名称 */
    private String userName;

    /** 日志内容 */
    private String memo;

    /** 创建时间 */
    private String createDate;

    public MeetingLogDTO() {}

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getTableId() { return tableId; }
    public void setTableId(String tableId) { this.tableId = tableId; }

    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }

    public String getUserName() { return userName; }
    public void setUserName(String userName) { this.userName = userName; }

    public String getMemo() { return memo; }
    public void setMemo(String memo) { this.memo = memo; }

    public String getCreateDate() { return createDate; }
    public void setCreateDate(String createDate) { this.createDate = createDate; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        MeetingLogDTO that = (MeetingLogDTO) o;
        return Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    @Override
    public String toString() {
        return "MeetingLogDTO{" +
                "id='" + id + '\'' +
                ", userId='" + userId + '\'' +
                ", userName='" + userName + '\'' +
                '}';
    }
}
