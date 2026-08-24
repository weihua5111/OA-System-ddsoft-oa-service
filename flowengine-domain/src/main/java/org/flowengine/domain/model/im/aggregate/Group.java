package org.flowengine.domain.model.im.aggregate;

import lombok.*;
import org.flowengine.domain.AggregateRoot;
import org.flowengine.domain.model.im.value.GroupPosition;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 群组聚合根
 *
 * ⚠️ DDD警告：聚合根的Setter已私有化，仅供MyBatis-Plus框架通过构造器使用
 * ⚠️ 业务代码禁止直接调用setter，应使用领域方法修改状态
 *
 * @author ChenWeihua
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class Group extends AggregateRoot<Group> {

    private String groupName;
    private String groupAvatar;
    private String groupNum;
    private String createUser;
    private LocalDateTime createTime;
    private boolean groupStatus = false;
    private String appListJson;
    private String apps;
    private boolean start = false;
    private String tenantId;
    private boolean deleted = false;
    private final List<GroupMember> members = new ArrayList<>();

    // ==================== 显式 getter（解决 Lombok 在 JDK 25 下对字段后置声明处理异常） ====================
    public Long getId() { return id; }
    public String getGroupName() { return groupName; }
    public String getGroupAvatar() { return groupAvatar; }
    public String getGroupNum() { return groupNum; }
    public String getCreateUser() { return createUser; }
    public LocalDateTime getCreateTime() { return createTime; }
    public boolean isGroupStatus() { return groupStatus; }
    public String getAppListJson() { return appListJson; }
    public String getApps() { return apps; }
    public boolean isStart() { return start; }
    public String getTenantId() { return tenantId; }
    public boolean isDeleted() { return deleted; }
    public List<GroupMember> getMembers() { return members; }

    @Override
    protected Class<Group> getType() {
        return Group.class;
    }

    // ==================== 静态工厂方法 ====================

    public static Group create(String groupName, String groupAvatar,
                              String groupNum, String createUser,
                              String creatorUserName, String creatorAvatar, String tenantId) {
        Group group = new Group();
        group.groupName = groupName;
        group.groupAvatar = groupAvatar;
        group.groupNum = groupNum;
        group.createUser = createUser;
        group.tenantId = tenantId;
        group.createTime = LocalDateTime.now();
        return group;
    }

    // ==================== 业务方法 ====================

    // ==================== 群组状态 ====================

    /**
     * 判断群组是否活跃
     * 活跃：未被解散且未被删除
     */
    public boolean isActive() {
        return !this.groupStatus && !this.deleted;
    }

    /**
     * 判断群组是否已解散
     */
    public boolean isDissolved() {
        return this.groupStatus;
    }

    /**
     * 判断群组是否已删除
     */
    public boolean isGroupDeleted() {
        return this.deleted;
    }

    /**
     * 解散群组
     * 解散后群组将不可用
     */
    public void dissolve() {
        this.groupStatus = true;
    }

    /**
     * 解散群组（dissolve的别名方法）
     */
    public void disband() {
        this.dissolve();
    }

    /**
     * 恢复群组
     * 取消解散状态
     */
    public void restore() {
        this.groupStatus = false;
    }

    /**
     * 标记为删除
     */
    public void markAsDeleted() {
        this.deleted = true;
    }

    // ==================== 启用状态 ====================

    /**
     * 判断群组是否启用
     */
    public boolean isEnabled() {
        return this.start;
    }

    /**
     * 启用群组
     */
    public void enable() {
        this.start = true;
    }

    /**
     * 禁用群组
     */
    public void disable() {
        this.start = false;
    }

    /**
     * 切换启用状态
     */
    public void toggleEnabled() {
        this.start = !this.start;
    }

    // ==================== 基本信息修改 ====================

    /**
     * 修改群名称
     */
    public void updateName(String groupName) {
        this.groupName = groupName;
    }

    /**
     * 修改群头像
     */
    public void updateAvatar(String groupAvatar) {
        this.groupAvatar = groupAvatar;
    }

    // ==================== 成员管理 ====================

    /**
     * 检查指定用户是否为群成员
     */
    public boolean isMember(String userId) {
        return members.stream()
            .anyMatch(m -> m.getUserId() != null
                && m.getUserId().equals(userId)
                && !m.isDeleteType());
    }

    /**
     * 检查指定用户ID是否为群成员
     */
    public boolean isMember(Long userId) {
        return isMember(String.valueOf(userId));
    }

    /**
     * 检查指定用户ID字符串是否为群成员
     */
    public boolean hasMember(String userId) {
        return members.stream()
            .anyMatch(m -> m.getUserId() != null 
                && m.getUserId().equals(userId) 
                && !m.isDeleteType());
    }

    /**
     * 获取当前成员数量
     * 仅统计未退出的成员
     */
    public int getMemberCount() {
        return (int) members.stream()
            .filter(m -> !m.isDeleteType())
            .count();
    }

    /**
     * 获取所有成员（包括已退出的）
     */
    public int getTotalMemberCount() {
        return members.size();
    }

    /**
     * 添加群成员
     */
    public void addMember(GroupMember member) {
        if (member == null) {
            return;
        }
        if (!hasMember(member.getUserId())) {
            this.members.add(member);
        }
    }

    /**
     * 添加群成员（便捷方法）
     */
    public GroupMember addMember(String userId, String userName, String userAvatar) {
        if (hasMember(userId)) {
            GroupMember existing = getMember(userId);
            if (existing != null && existing.isDeleteType()) {
                existing.rejoin();
            }
            return existing;
        }
        GroupMember member = GroupMember.join(this.id != null ? String.valueOf(this.id) : null, userId, userName, userAvatar, GroupPosition.MEMBER);
        this.members.add(member);
        return member;
    }

    /**
     * 移除群成员
     */
    public void removeMember(String userId) {
        this.members.removeIf(m -> m.getUserId() != null && m.getUserId().equals(userId));
    }

    /**
     * 成员退出群组
     */
    public void memberQuit(String userId) {
        members.stream()
            .filter(m -> userId.equals(m.getUserId()))
            .findFirst()
            .ifPresent(GroupMember::quit);
    }

    /**
     * 成员重新加入群组
     */
    public void memberRejoin(String userId) {
        members.stream()
            .filter(m -> userId.equals(m.getUserId()))
            .findFirst()
            .ifPresent(GroupMember::rejoin);
    }

    /**
     * 获取指定成员
     */
    public GroupMember getMember(String userId) {
        return members.stream()
            .filter(m -> userId.equals(m.getUserId()))
            .findFirst()
            .orElse(null);
    }

    /**
     * 获取所有在职成员
     */
    public List<GroupMember> getActiveMembers() {
        return members.stream()
            .filter(m -> !m.isDeleteType())
            .toList();
    }

    // ==================== 权限管理 ====================

    /**
     * 判断指定用户是否为群主
     */
    public boolean isOwner(String userId) {
        return this.createUser != null && this.createUser.equals(userId);
    }

    /**
     * 判断指定用户是否为管理员
     */
    public boolean isAdmin(String userId) {
        return members.stream()
            .anyMatch(m -> userId.equals(m.getUserId()) 
                && m.getPosition() == GroupPosition.ADMIN 
                && !m.isDeleteType());
    }

    /**
     * 判断指定用户是否为群主或管理员
     */
    public boolean isOwnerOrAdmin(String userId) {
        return isOwner(userId) || isAdmin(userId);
    }

    /**
     * 设置用户为管理员
     */
    public void setAsAdmin(String userId) {
        members.stream()
            .filter(m -> userId.equals(m.getUserId()))
            .findFirst()
            .ifPresent(GroupMember::setAsAdmin);
    }

    /**
     * 移除用户管理员权限
     */
    public void removeAdmin(String userId) {
        members.stream()
            .filter(m -> userId.equals(m.getUserId()))
            .findFirst()
            .ifPresent(m -> m.setPosition(GroupPosition.MEMBER));
    }

    // ==================== 禁言管理 ====================

    /**
     * 判断指定用户是否被禁言
     */
    public boolean isMuted(String userId) {
        return members.stream()
            .filter(m -> userId.equals(m.getUserId()))
            .findFirst()
            .map(GroupMember::isEstoppel)
            .orElse(false);
    }

    /**
     * 禁言指定用户
     */
    public void muteMember(String userId, LocalDateTime until) {
        members.stream()
            .filter(m -> userId.equals(m.getUserId()))
            .findFirst()
            .ifPresent(m -> m.mute(until));
    }

    /**
     * 解除指定用户禁言
     */
    public void unmuteMember(String userId) {
        members.stream()
            .filter(m -> userId.equals(m.getUserId()))
            .findFirst()
            .ifPresent(GroupMember::unmute);
    }

    // ==================== 应用管理 ====================

    /**
     * 判断群组是否关联了指定应用
     */
    public boolean hasApp(String appCode) {
        return this.apps != null && this.apps.contains(appCode);
    }

    /**
     * 添加应用关联
     */
    public void addApp(String appCode) {
        if (this.apps == null) {
            this.apps = appCode;
        } else if (!this.apps.contains(appCode)) {
            this.apps = this.apps + "," + appCode;
        }
    }

    /**
     * 移除应用关联
     */
    public void removeApp(String appCode) {
        if (this.apps != null && this.apps.contains(appCode)) {
            this.apps = this.apps.replace(appCode + ",", "")
                               .replace("," + appCode, "")
                               .replace(appCode, "");
        }
    }

    // ==================== MyBatis-Plus 字段映射需要的 setter ====================
    // ⚠️ 为兼容 DomainService 调用，改为 public

    public void setGroupName(String groupName) {
        this.groupName = groupName;
    }

    public void setGroupAvatar(String groupAvatar) {
        this.groupAvatar = groupAvatar;
    }

    public void setGroupNum(String groupNum) {
        this.groupNum = groupNum;
    }

    public void setCreateUser(String createUser) {
        this.createUser = createUser;
    }

    public void setCreateTime(LocalDateTime createTime) {
        this.createTime = createTime;
    }

    public void setGroupStatus(boolean groupStatus) {
        this.groupStatus = groupStatus;
    }

    public void setAppListJson(String appListJson) {
        this.appListJson = appListJson;
    }

    public void setApps(String apps) {
        this.apps = apps;
    }

    public void setStart(boolean start) {
        this.start = start;
    }

    public void setTenantId(String tenantId) {
        this.tenantId = tenantId;
    }

    public void setDeleted(boolean deleted) {
        this.deleted = deleted;
    }

    /**
     * 获取群ID
     */
    public String getGroupId() {
        return this.id != null ? String.valueOf(this.id) : null;
    }

    @Override
    public void applyEvent(org.flowengine.domain.event.DomainEvent event) {
        // Group events not yet implemented
    }
}
