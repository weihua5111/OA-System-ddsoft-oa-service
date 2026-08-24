package org.flowengine.im.domain.model.aggregate;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import org.flowengine.im.domain.model.value.GroupPosition;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 群组聚合根
 *
 * @author ChenWeihua
 */
@TableName("im_group")
public class ImGroup {

    @TableId
    private String groupId;
    private String groupName;
    private String groupAvatar;
    private String groupNum;
    private String createUser;
    @TableField(exist = false)
    private String createUserName;
    @TableField(exist = false)
    private String createUserAvatar;
    private LocalDateTime createTime;
    private boolean groupStatus = false;
    private String appListJson;
    private String apps;
    private boolean start = false;
    private String tenantId;
    @TableField(exist = false)
    private boolean deleted = false;
    private Integer delFlag; // 数据库字段映射
    @TableField(exist = false)
    private final List<ImGroupMember> members = new ArrayList<>();

    public ImGroup() {}

    public static ImGroup create(String groupName, String groupAvatar, String groupNum,
                                 String createUser, String creatorUserName, String creatorAvatar,
                                 String tenantId) {
        ImGroup group = new ImGroup();
        group.groupName = groupName;
        group.groupAvatar = groupAvatar;
        group.groupNum = groupNum;
        group.createUser = createUser;
        group.createUserName = creatorUserName;
        group.createUserAvatar = creatorAvatar;
        group.tenantId = tenantId;
        group.createTime = LocalDateTime.now();
        return group;
    }

    public boolean isActive() {
        return !this.groupStatus && !this.deleted;
    }

    public boolean isDissolved() {
        return this.groupStatus;
    }

    public boolean isGroupDeleted() {
        return this.deleted || (this.delFlag != null && this.delFlag == 1);
    }

    public Integer getDelFlag() {
        return delFlag;
    }

    public void setDelFlag(Integer delFlag) {
        this.delFlag = delFlag;
    }

    public void dissolve() {
        this.groupStatus = true;
    }

    public void disband() {
        this.dissolve();
    }

    public void restore() {
        this.groupStatus = false;
    }

    public void markAsDeleted() {
        this.deleted = true;
    }

    public boolean isEnabled() {
        return this.start;
    }

    public void enable() {
        this.start = true;
    }

    public void disable() {
        this.start = false;
    }

    public void toggleEnabled() {
        this.start = !this.start;
    }

    public void updateName(String groupName) {
        this.groupName = groupName;
    }

    public void updateAvatar(String groupAvatar) {
        this.groupAvatar = groupAvatar;
    }

    public boolean isMember(String userId) {
        return members.stream()
            .anyMatch(m -> m.getUserId() != null && m.getUserId().equals(userId) && !m.isDeleteType());
    }

    public boolean hasMember(String userId) {
        return isMember(userId);
    }

    public int getMemberCount() {
        return (int) members.stream().filter(m -> !m.isDeleteType()).count();
    }

    public int getTotalMemberCount() {
        return members.size();
    }

    public void addMember(ImGroupMember member) {
        if (member == null) return;
        if (!hasMember(member.getUserId())) {
            this.members.add(member);
        }
    }

    public void removeMember(String userId) {
        this.members.removeIf(m -> m.getUserId() != null && m.getUserId().equals(userId));
    }

    public ImGroupMember getMember(String userId) {
        return members.stream().filter(m -> userId.equals(m.getUserId())).findFirst().orElse(null);
    }

    public List<ImGroupMember> getActiveMembers() {
        return members.stream().filter(m -> !m.isDeleteType()).toList();
    }

    public boolean isOwner(String userId) {
        return this.createUser != null && this.createUser.equals(userId);
    }

    public boolean isAdmin(String userId) {
        return members.stream().anyMatch(m -> userId.equals(m.getUserId()) && m.getPosition() == GroupPosition.ADMIN && !m.isDeleteType());
    }

    public boolean isOwnerOrAdmin(String userId) {
        return isOwner(userId) || isAdmin(userId);
    }

    public void setAsAdmin(String userId) {
        members.stream().filter(m -> userId.equals(m.getUserId())).findFirst().ifPresent(ImGroupMember::setAsAdmin);
    }

    public void removeAdmin(String userId) {
        members.stream().filter(m -> userId.equals(m.getUserId())).findFirst().ifPresent(m -> m.setPosition(GroupPosition.MEMBER));
    }

    public boolean isMuted(String userId) {
        return members.stream().filter(m -> userId.equals(m.getUserId())).findFirst().map(ImGroupMember::isEstoppel).orElse(false);
    }

    public void muteMember(String userId, LocalDateTime until) {
        members.stream().filter(m -> userId.equals(m.getUserId())).findFirst().ifPresent(m -> m.mute(until));
    }

    public void unmuteMember(String userId) {
        members.stream().filter(m -> userId.equals(m.getUserId())).findFirst().ifPresent(ImGroupMember::unmute);
    }

    public boolean hasApp(String appCode) {
        return this.apps != null && this.apps.contains(appCode);
    }

    public void addApp(String appCode) {
        if (this.apps == null) {
            this.apps = appCode;
        } else if (!this.apps.contains(appCode)) {
            this.apps = this.apps + "," + appCode;
        }
    }

    public void removeApp(String appCode) {
        if (this.apps != null && this.apps.contains(appCode)) {
            this.apps = this.apps.replace(appCode + ",", "").replace("," + appCode, "").replace(appCode, "");
        }
    }

    public String getGroupId() { return groupId; }
    public String getGroupName() { return groupName; }
    public String getGroupAvatar() { return groupAvatar; }
    public String getGroupNum() { return groupNum; }
    public String getCreateUser() { return createUser; }
    public String getCreateUserName() { return createUserName; }
    public String getCreateUserAvatar() { return createUserAvatar; }
    public LocalDateTime getCreateTime() { return createTime; }
    public boolean isGroupStatus() { return groupStatus; }
    public String getAppListJson() { return appListJson; }
    public String getApps() { return apps; }
    public boolean isStart() { return start; }
    public String getTenantId() { return tenantId; }
    public boolean isDeleted() { return deleted; }
    public List<ImGroupMember> getMembers() { return members; }

    public void setGroupId(String groupId) { this.groupId = groupId; }
    public void setGroupName(String groupName) { this.groupName = groupName; }
    public void setGroupAvatar(String groupAvatar) { this.groupAvatar = groupAvatar; }
    public void setGroupNum(String groupNum) { this.groupNum = groupNum; }
    public void setCreateUser(String createUser) { this.createUser = createUser; }
    public void setCreateUserName(String createUserName) { this.createUserName = createUserName; }
    public void setCreateUserAvatar(String createUserAvatar) { this.createUserAvatar = createUserAvatar; }
    public void setCreateTime(LocalDateTime createTime) { this.createTime = createTime; }
    public void setGroupStatus(boolean groupStatus) { this.groupStatus = groupStatus; }
    public void setAppListJson(String appListJson) { this.appListJson = appListJson; }
    public void setApps(String apps) { this.apps = apps; }
    public void setStart(boolean start) { this.start = start; }
    public void setTenantId(String tenantId) { this.tenantId = tenantId; }
    public void setDeleted(boolean deleted) { this.deleted = deleted; }
}
