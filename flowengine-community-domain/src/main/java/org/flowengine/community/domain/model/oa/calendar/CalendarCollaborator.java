package org.flowengine.community.domain.model.oa.calendar;

import java.time.LocalDateTime;

/**
 * 20261107-chenweihua-日程协同人（参与人）
 *
 * 归属维度是「日程序列」：重复日程编辑作用于整个序列，协同人同样按序列共享。
 * userName / avatar 是姓名与头像快照 —— 详情页与日历列表展示时不再回查用户表，
 * 用户改名后日程上仍显示当时邀请的名单（与 OKR 协作人同一口径）。
 *
 * @author 陈伟华
 * @since JDK 25
 */
public class CalendarCollaborator {

    private Long id;
    /** 日程序列主记录 id */
    private Long eventId;
    /** 协同人用户 id */
    private Long userId;
    private String userName;
    private String avatar;
    private LocalDateTime createTime;

    public CalendarCollaborator() {
    }

    public static CalendarCollaborator of(Long eventId, Long userId, String userName, String avatar) {
        CalendarCollaborator item = new CalendarCollaborator();
        item.eventId = eventId;
        item.userId = userId;
        item.userName = userName;
        item.avatar = avatar;
        return item;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getEventId() { return eventId; }
    public void setEventId(Long eventId) { this.eventId = eventId; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public String getUserName() { return userName; }
    public void setUserName(String userName) { this.userName = userName; }
    public String getAvatar() { return avatar; }
    public void setAvatar(String avatar) { this.avatar = avatar; }
    public LocalDateTime getCreateTime() { return createTime; }
    public void setCreateTime(LocalDateTime createTime) { this.createTime = createTime; }
}
