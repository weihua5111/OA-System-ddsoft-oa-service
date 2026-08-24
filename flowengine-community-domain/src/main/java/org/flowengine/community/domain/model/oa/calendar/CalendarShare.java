package org.flowengine.community.domain.model.oa.calendar;

import java.time.LocalDateTime;

/**
 * 日历分享聚合根
 *
 * @author 陈伟华
 * @since JDK 25
 */
public class CalendarShare {

    private Long id;
    private Long calendarId;
    private Long ownerId;
    private Long targetId;
    private String shareType;
    private String shareLevel;
    private String memo;
    private LocalDateTime shareTime;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
    private String delFlag;

    public CalendarShare() {
    }

    public CalendarShare(Long id) {
        this.id = id;
    }

    public static CalendarShare create(Long calendarId, Long ownerId, Long targetId, String shareType) {
        CalendarShare share = new CalendarShare();
        share.calendarId = calendarId;
        share.ownerId = ownerId;
        share.targetId = targetId;
        share.shareType = shareType;
        share.shareTime = LocalDateTime.now();
        return share;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCalendarId() { return calendarId; }
    public void setCalendarId(Long calendarId) { this.calendarId = calendarId; }
    public Long getOwnerId() { return ownerId; }
    public void setOwnerId(Long ownerId) { this.ownerId = ownerId; }
    public Long getTargetId() { return targetId; }
    public void setTargetId(Long targetId) { this.targetId = targetId; }
    public String getShareType() { return shareType; }
    public void setShareType(String shareType) { this.shareType = shareType; }
    public String getShareLevel() { return shareLevel; }
    public void setShareLevel(String shareLevel) { this.shareLevel = shareLevel; }
    public String getMemo() { return memo; }
    public void setMemo(String memo) { this.memo = memo; }
    public LocalDateTime getShareTime() { return shareTime; }
    public void setShareTime(LocalDateTime shareTime) { this.shareTime = shareTime; }
    public String getCreateBy() { return createBy; }
    public void setCreateBy(String createBy) { this.createBy = createBy; }
    public LocalDateTime getCreateTime() { return createTime; }
    public void setCreateTime(LocalDateTime createTime) { this.createTime = createTime; }
    public String getUpdateBy() { return updateBy; }
    public void setUpdateBy(String updateBy) { this.updateBy = updateBy; }
    public LocalDateTime getUpdateTime() { return updateTime; }
    public void setUpdateTime(LocalDateTime updateTime) { this.updateTime = updateTime; }
    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }
}
