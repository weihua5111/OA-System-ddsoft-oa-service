package org.flowengine.im.domain.model.aggregate;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import org.flowengine.im.domain.model.value.GroupPosition;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * IM群组成员实体
 * 管理群组成员关系
 *
 * @author 陈伟华
 */
@TableName("im_group_member")
public class ImGroupMember implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId
    private String id;
    private String groupId;
    private String userId;
    private String userName;
    private String avatar;
    private String nickname;
    private Long deptId;
    private String deptName;
    private GroupPosition position;
    private String joinType;
    private LocalDateTime joinTime;
    private LocalDateTime lastSpeakTime;
    private Integer speakCount;
    private LocalDateTime muteEndTime;
    private String isInGroup;
    private String isRead;
    private String lastReadMessageId;
    private Integer unreadCount;
    private String extData;
    private String delFlag;
    private LocalDateTime createTime;

    public ImGroupMember() {}

    public static ImGroupMember join(String groupId, String userId, String userName, String userAvatar, GroupPosition position) {
        ImGroupMember member = new ImGroupMember();
        member.groupId = groupId;
        member.userId = userId;
        member.userName = userName;
        member.avatar = userAvatar;
        member.setPosition(position);
        member.joinTime = LocalDateTime.now();
        member.isInGroup = "1";
        member.joinType = "join";
        return member;
    }

    public boolean isDeleteType() {
        return "1".equals(delFlag) || "true".equalsIgnoreCase(delFlag);
    }

    public String getUserId() { return userId; }
    public String getUserName() { return userName; }
    public GroupPosition getPosition() { return position; }

    public String getRole() {
        if (position == null) return "member";
        if (position == GroupPosition.OWNER) return "owner";
        if (position == GroupPosition.ADMIN) return "admin";
        return "member";
    }

    public void setRole(String role) {
        if ("owner".equals(role)) {
            this.position = GroupPosition.OWNER;
        } else if ("admin".equals(role)) {
            this.position = GroupPosition.ADMIN;
        } else {
            this.position = GroupPosition.MEMBER;
        }
    }

    public void setPosition(GroupPosition position) {
        if (position == GroupPosition.OWNER) {
            this.position = GroupPosition.OWNER;
        } else if (position == GroupPosition.ADMIN) {
            this.position = GroupPosition.ADMIN;
        } else {
            this.position = GroupPosition.MEMBER;
        }
    }

    public boolean isEstoppel() {
        if (muteEndTime == null) return false;
        return LocalDateTime.now().isBefore(muteEndTime);
    }

    public void mute(LocalDateTime until) {
        this.muteEndTime = until;
    }

    public void unmute() {
        this.muteEndTime = null;
    }

    public void quit() {
        this.isInGroup = "0";
    }

    public void rejoin() {
        this.isInGroup = "1";
        this.joinTime = LocalDateTime.now();
    }

    public void setAsAdmin() {
        this.position = GroupPosition.ADMIN;
    }

    public String getId() { return id; }
    public String getGroupId() { return groupId; }
    public String getAvatar() { return avatar; }
    public String getNickname() { return nickname; }
    public Long getDeptId() { return deptId; }
    public String getDeptName() { return deptName; }
    public String getJoinType() { return joinType; }
    public LocalDateTime getJoinTime() { return joinTime; }
    public LocalDateTime getLastSpeakTime() { return lastSpeakTime; }
    public Integer getSpeakCount() { return speakCount; }
    public LocalDateTime getMuteEndTime() { return muteEndTime; }
    public String getIsInGroup() { return isInGroup; }
    public String getIsRead() { return isRead; }
    public String getLastReadMessageId() { return lastReadMessageId; }
    public Integer getUnreadCount() { return unreadCount; }
    public String getExtData() { return extData; }
    public String getDelFlag() { return delFlag; }

    public void setId(String id) { this.id = id; }
    public void setGroupId(String groupId) { this.groupId = groupId; }
    public void setUserId(String userId) { this.userId = userId; }
    public void setUserName(String userName) { this.userName = userName; }
    public void setAvatar(String avatar) { this.avatar = avatar; }
    public void setNickname(String nickname) { this.nickname = nickname; }
    public void setDeptId(Long deptId) { this.deptId = deptId; }
    public void setDeptName(String deptName) { this.deptName = deptName; }
    public void setJoinType(String joinType) { this.joinType = joinType; }
    public void setJoinTime(LocalDateTime joinTime) { this.joinTime = joinTime; }
    public void setLastSpeakTime(LocalDateTime lastSpeakTime) { this.lastSpeakTime = lastSpeakTime; }
    public void setSpeakCount(Integer speakCount) { this.speakCount = speakCount; }
    public void setMuteEndTime(LocalDateTime muteEndTime) { this.muteEndTime = muteEndTime; }
    public void setIsInGroup(String isInGroup) { this.isInGroup = isInGroup; }
    public void setIsRead(String isRead) { this.isRead = isRead; }
    public void setLastReadMessageId(String lastReadMessageId) { this.lastReadMessageId = lastReadMessageId; }
    public void setUnreadCount(Integer unreadCount) { this.unreadCount = unreadCount; }
    public void setExtData(String extData) { this.extData = extData; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }
    public LocalDateTime getCreateTime() { return createTime; }
    public void setCreateTime(LocalDateTime createTime) { this.createTime = createTime; }

    /**
     * 设置删除类型（兼容 application 层调用）
     * @param isDeleted true 表示已删除
     */
    public void setDeleteType(boolean isDeleted) {
        this.delFlag = isDeleted ? "1" : "0";
    }
}
