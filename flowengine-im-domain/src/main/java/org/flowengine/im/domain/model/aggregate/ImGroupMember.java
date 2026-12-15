package org.flowengine.im.domain.model.aggregate;

import org.flowengine.im.domain.model.value.GroupPosition;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * IM群组成员实体
 * 管理群组成员关系
 *
 * <p>M4 im I1 批（ADR-0006）：表映射注解剥离，MP 自动 SQL 形态由
 * {@code org.flowengine.im.infrastructure.persistence.po.ImGroupMemberPO} 逐字承接；
 * XML 自定义语句（selectByGroupId 等）不变。userId 的 Long 收敛口径与
 * role 单词口径（owner/admin/member）均由本类 setter/getter 归一化维持原样。
 *
 */
public class ImGroupMember implements Serializable {

    private static final long serialVersionUID = 1L;

    private String id;
    private String groupId;
    /**
     * 成员用户 ID，落库到 {@code im_group_member.user_id}。
     *
     * <p>：类型由 String 收敛为 Long，与库列 {@code bigint NOT NULL} 对齐。
     * 剥离前本聚合自带 MyBatis-Plus 注解并被 {@code BaseMapper<ImGroupMember>} 直接用于
     * insert / updateById（见 {@code ImGroupMemberRepositoryImpl#save} 与
     * {@code ImGroupRepositoryImpl#addMember}），M4 im I1 批后该形态由
     * {@code ImGroupMemberPO} 承接且逐字等价。字段是 String 时 MP 选 StringTypeHandler
     * 走 {@code setString}，PostgreSQL 不接受把 varchar 表达式赋给 bigint 列，
     * 报 SQLState 42804，于是「建群 / 加群成员 / 改群角色」整条写路径必然 500；
     * 而读路径走 resultMap 的 {@code getString} 一直能成功，所以线上表现为「查得到、写不进」。
     *
     * <p>对齐方向沿用 {@code ImGroupMemberMapper.xml} 里已确立的政策：出现类型不一致时改两边
     * 让其对齐，而不是在 SQL 里 CAST（那会废掉 idx_group_member_user 索引）。
     * 同仓库其余口径本来就是 Long（{@code ImGroupMemberPO.userId}、Mapper 自写方法入参、
     * {@code ImMessagePO.fromUserId/toUserId}），本次是收敛最后一处 String 残留。
     */
    private Long userId;
    private String userName;
    private String avatar;
    private String nickname;
    private Long deptId;
    private String deptName;

    /**
     * 成员角色，落库到 {@code role} 列。
     *
     * <p>：统一口径为单词 {@code owner/admin/member}。
     * 此前本类对外暴露两套互不兼容的表示——{@link #getRole()} 吐 "owner/admin/member"，
     * 而 {@code GroupPosition.fromCode} 只认 "1/2/3"，任何一端写、另一端读都会退化成
     * 普通成员（群主会被静默降级）。现在 role 是唯一权威，position 改为由它派生。</p>
     */
    private String role;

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

    /**
     * 租户编号。
     * <p>
     * 原先本聚合没有这个字段，而线上 {@code im_group_member.tenant_id}
     * 是 {@code NOT NULL DEFAULT '000000'}。写路径靠 MP 租户拦截器补列，但拦截器在
     * 「无登录态且表不在 strict-tables 清单」时会直接放行不补 —— 那条路径下
     * 群成员会落进默认租户，而该租户用户随后按真实租户查 {@code selectByGroupId} 查不到
     * 自己刚建的群，表现为群列表凭空消失。
     * <p>
     * 与 {@code ImUserPublicKeyPO} 的处理保持一致：实体显式带出该列，由应用层赋值，
     * 不依赖拦截器的兜底行为。
     */
    private String tenantId;

    public ImGroupMember() {}

    public static ImGroupMember join(String groupId, Long userId, String userName, String userAvatar, GroupPosition position) {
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

    /**
     * 用户 ID 的文本口径。
     * <p>对外（DTO、Redis 成员缓存、SSE 白名单、前端 JSON）一律用字符串，避免 JS 精度丢失；
     * 对内（数据库、领域比较）用 Long。转换只有这一个入口，null 原样透传。
     */
    public static String toUserIdText(Long userId) {
        return userId == null ? null : String.valueOf(userId);
    }

    /**
     * 判断本成员是否就是指定用户。
     * <p>{@code userId} 是 Long，而调用方（HTTP 层、缓存、前端）普遍持 String。
     * 跨口径直接写 {@code Long.equals(String)} / {@code String.equals(Long)} 是能编译的
     * {@code Object.equals}，但结果恒为 false，会让 isMember / isAdmin / 禁言等权限判定
     * 静默失效。所有「成员 ID 比较」必须走本方法。
     */
    public boolean isSameUser(String uid) {
        String text = toUserIdText(userId);
        return text != null && text.equals(uid);
    }

    public boolean isDeleteType() {
        return "1".equals(delFlag) || "true".equalsIgnoreCase(delFlag);
    }

    public Long getUserId() { return userId; }
    public String getUserName() { return userName; }

    /**
     * 取领域角色值对象，由 {@link #role} 派生。
     * 存量数据可能残留 GroupPosition 的 "1/2/3" 口径，这里一并兼容。
     */
    public GroupPosition getPosition() {
        return switch (role == null ? "member" : role) {
            case "owner", "1" -> GroupPosition.OWNER;
            case "admin", "2" -> GroupPosition.ADMIN;
            default -> GroupPosition.MEMBER;
        };
    }

    public String getRole() {
        return role == null ? "member" : role;
    }

    /** 写入角色。未识别的一律按普通成员处理，避免脏值被当成高权限。 */
    public void setRole(String role) {
        this.role = switch (role == null ? "member" : role) {
            case "owner", "1" -> "owner";
            case "admin", "2" -> "admin";
            default -> "member";
        };
    }

    public void setPosition(GroupPosition position) {
        this.role = position == GroupPosition.OWNER ? "owner"
                : position == GroupPosition.ADMIN ? "admin" : "member";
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
        this.role = "admin";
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
    public void setUserId(Long userId) { this.userId = userId; }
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
    public String getTenantId() { return tenantId; }
    public void setTenantId(String tenantId) { this.tenantId = tenantId; }

    /**
     * 设置删除类型（兼容 application 层调用）
     * @param isDeleted true 表示已删除
     */
    public void setDeleteType(boolean isDeleted) {
        this.delFlag = isDeleted ? "1" : "0";
    }
}
