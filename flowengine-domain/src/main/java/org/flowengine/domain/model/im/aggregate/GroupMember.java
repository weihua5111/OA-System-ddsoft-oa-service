package org.flowengine.domain.model.im.aggregate;

import lombok.Data;
import org.flowengine.domain.model.im.value.GroupPosition;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

/**
 * IM群组成员实体
 * 管理群组成员关系
 *
 * @author 陈伟华
 * @since JDK 25
 * @note 20260409-AI优化：移除 MyBatis-Plus 注解，保持领域模型纯净
 */
@Data
public class GroupMember implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键ID */
    private String id;

    /** 群组ID */
    private String groupId;

    /** 用户ID */
    private String userId;

    /** 用户名 */
    private String userName;

    /** 用户头像 */
    private String avatar;

    /** 昵称 */
    private String nickname;

    /** 部门ID */
    private Long deptId;

    /** 部门名称 */
    private String deptName;

    /** 角色: owner-群主 admin-管理员 member-普通成员 */
    private String role;

    /** 入群方式: invite-邀请 join-主动加入 */
    private String joinType;

    /** 入群时间 */
    private LocalDateTime joinTime;

    /** 最后发言时间 */
    private LocalDateTime lastSpeakTime;

    /** 发言次数 */
    private Integer speakCount;

    /** 禁言结束时间(为空表示不禁言) */
    private LocalDateTime muteEndTime;

    /** 是否在群: 0-否 1-是 */
    private String isInGroup;

    /** 是否已读群消息: 0-否 1-是 */
    private String isRead;

    /** 最后已读消息ID */
    private String lastReadMessageId;

    /** 未读消息数 */
    private Integer unreadCount;

    /** 扩展信息(JSON格式) */
    private String extData;

    /** 创建者 */
    private String createBy;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新者 */
    private String updateBy;

    /** 更新时间 */
    private LocalDateTime updateTime;

    /** 删除标志: 0-正常 1-删除 */
    private String delFlag;

    /** 备注 */
    private String remark;

    // ==================== 业务方法 ====================

    /**
     * 判断是否为删除状态
     */
    public boolean isDeleteType() {
        return "1".equals(delFlag) || "true".equalsIgnoreCase(delFlag);
    }

    /**
     * 获取成员角色
     */
    public GroupPosition getPosition() {
        if (role == null) {
            return GroupPosition.MEMBER;
        }
        return GroupPosition.fromCode(role);
    }

    /**
     * 显式获取用户ID（解决 JDK 25 下 Lombok @Data 生成的 getter 返回类型异常问题）
     */
    public String getUserId() {
        return userId;
    }

    /**
     * 显式获取用户名（解决 JDK 25 下 Lombok @Data 生成的 getter 返回类型异常问题）
     */
    public String getUserName() {
        return userName;
    }

    /**
     * 设置成员角色
     */
    public void setPosition(GroupPosition position) {
        if (position == GroupPosition.OWNER) {
            this.role = "1";
        } else if (position == GroupPosition.ADMIN) {
            this.role = "2";
        } else {
            this.role = "3";
        }
    }

    /**
     * 判断是否被禁言
     */
    public boolean isEstoppel() {
        if (muteEndTime == null) {
            return false;
        }
        return LocalDateTime.now().isBefore(muteEndTime);
    }

    /**
     * 禁言成员
     */
    public void mute(LocalDateTime until) {
        this.muteEndTime = until;
    }

    /**
     * 解除禁言
     */
    public void unmute() {
        this.muteEndTime = null;
    }

    /**
     * 退出群组
     */
    public void quit() {
        this.isInGroup = "0";
    }

    /**
     * 重新加入群组
     */
    public void rejoin() {
        this.isInGroup = "1";
        this.joinTime = LocalDateTime.now();
    }

    /**
     * 设置为管理员
     */
    public void setAsAdmin() {
        this.role = "2";
    }

    /**
     * 加入群组（静态工厂方法）
     */
    public static GroupMember join(String groupId, String userId, String userName, String userAvatar, GroupPosition position) {
        GroupMember member = new GroupMember();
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
}
