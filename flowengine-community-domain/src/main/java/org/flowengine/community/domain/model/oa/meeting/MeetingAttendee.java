package org.flowengine.community.domain.model.oa.meeting;

import java.time.LocalDateTime;

/**
 * 会议参与者领域模型
 *
 * @author 陈伟华
 * @since JDK 25
 */
public class MeetingAttendee {

    private String id;
    private String meetingId;
    private String userId;
    private String userName;
    private String deptName;
    private String attendStatus;
    private LocalDateTime signTime;
    private Integer sort;
    private String memo;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;

    public MeetingAttendee() {
    }

    public MeetingAttendee(String id) {
        this.id = id;
    }

    public static MeetingAttendee create(String meetingId, String userId, String userName) {
        MeetingAttendee attendee = new MeetingAttendee();
        attendee.meetingId = meetingId;
        attendee.userId = userId;
        attendee.userName = userName;
        attendee.attendStatus = "0";
        return attendee;
    }

    public void sign() {
        this.attendStatus = "1";
        this.signTime = LocalDateTime.now();
    }

    public void cancel() {
        this.attendStatus = "2";
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getMeetingId() { return meetingId; }
    public void setMeetingId(String meetingId) { this.meetingId = meetingId; }
    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }
    public String getUserName() { return userName; }
    public void setUserName(String userName) { this.userName = userName; }
    public String getDeptName() { return deptName; }
    public void setDeptName(String deptName) { this.deptName = deptName; }
    public String getAttendStatus() { return attendStatus; }
    public void setAttendStatus(String attendStatus) { this.attendStatus = attendStatus; }
    public LocalDateTime getSignTime() { return signTime; }
    public void setSignTime(LocalDateTime signTime) { this.signTime = signTime; }
    public Integer getSort() { return sort; }
    public void setSort(Integer sort) { this.sort = sort; }
    public String getMemo() { return memo; }
    public void setMemo(String memo) { this.memo = memo; }
    public String getCreateBy() { return createBy; }
    public void setCreateBy(String createBy) { this.createBy = createBy; }
    public LocalDateTime getCreateTime() { return createTime; }
    public void setCreateTime(LocalDateTime createTime) { this.createTime = createTime; }
    public String getUpdateBy() { return updateBy; }
    public void setUpdateBy(String updateBy) { this.updateBy = updateBy; }
    public LocalDateTime getUpdateTime() { return updateTime; }
    public void setUpdateTime(LocalDateTime updateTime) { this.updateTime = updateTime; }
}
