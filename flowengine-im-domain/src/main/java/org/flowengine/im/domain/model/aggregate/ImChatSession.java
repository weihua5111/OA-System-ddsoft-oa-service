package org.flowengine.im.domain.model.aggregate;

import org.flowengine.im.domain.model.value.ChatType;

import java.io.Serializable;
import java.math.BigInteger;
import java.time.LocalDateTime;

/**
 * IM会话聚合根
 *
 */
public class ImChatSession implements Serializable {

    private static final long serialVersionUID = 1L;

    private String id;
    private String sessionId;
    private Long ownerId;
    private String targetType;
    /** 目标 ID，兼容数字用户 ID 与企业微信/外部系统字符串 ID */
    private String targetId;
    private String targetName;
    private String targetAvatar;
    private Integer chatType;
    private String sessionType;
    private String sessionName;
    private String avatar;
    private Integer unreadCount;
    /**
     * 本会话未读@我条数。
     * 与 unreadCount 独立：前者是「有人@我」红点，后者是未读条数，两者的清零时机不同。
     */
    private Integer mentionUnread;
    private String lastMessageId;
    private String lastMessageContent;
    private String lastMessageType;
    private LocalDateTime lastMessageTime;
    private Integer topStatus;
    private Integer muteStatus;
    private Integer showStatus;
    private String remark;
    private Integer status;
    private String delFlag;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
    private LocalDateTime topingTime;
    private String isTop;
    private String isMuted;

    public ImChatSession() {}

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public Long getOwnerId() { return ownerId; }
    public void setOwnerId(Long ownerId) { this.ownerId = ownerId; }
    public String getTargetType() { return targetType; }
    public void setTargetType(String targetType) { this.targetType = targetType; }
    public String getTargetId() { return targetId; }
    public void setTargetId(String targetId) { this.targetId = targetId; }
    public String getTargetName() { return targetName; }
    public void setTargetName(String targetName) { this.targetName = targetName; }
    public String getTargetAvatar() { return targetAvatar; }
    public void setTargetAvatar(String targetAvatar) { this.targetAvatar = targetAvatar; }
    public Integer getChatType() { return chatType; }
    public void setChatType(Integer chatType) { this.chatType = chatType; }
    public Integer getUnreadCount() { return unreadCount; }
    public void setUnreadCount(Integer unreadCount) { this.unreadCount = unreadCount; }
    public String getLastMessageId() { return lastMessageId; }
    public void setLastMessageId(String lastMessageId) { this.lastMessageId = lastMessageId; }
    public String getLastMessageContent() { return lastMessageContent; }
    public void setLastMessageContent(String lastMessageContent) { this.lastMessageContent = lastMessageContent; }
    public String getLastMessageType() { return lastMessageType; }
    public void setLastMessageType(String lastMessageType) { this.lastMessageType = lastMessageType; }
    public LocalDateTime getLastMessageTime() { return lastMessageTime; }
    public void setLastMessageTime(LocalDateTime lastMessageTime) { this.lastMessageTime = lastMessageTime; }
    public Integer getTopStatus() { return topStatus; }
    public void setTopStatus(Integer topStatus) { this.topStatus = topStatus; }
    public Integer getMuteStatus() { return muteStatus; }
    public void setMuteStatus(Integer muteStatus) { this.muteStatus = muteStatus; }
    public Integer getShowStatus() { return showStatus; }
    public void setShowStatus(Integer showStatus) { this.showStatus = showStatus; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public Integer getStatus() { return status; }
    public void setStatus(Integer status) { this.status = status; }
    public LocalDateTime getCreateTime() { return createTime; }
    public void setCreateTime(LocalDateTime createTime) { this.createTime = createTime; }
    public String getCreateBy() { return createBy; }
    public void setCreateBy(String createBy) { this.createBy = createBy; }
    public LocalDateTime getUpdateTime() { return updateTime; }
    public void setUpdateTime(LocalDateTime updateTime) { this.updateTime = updateTime; }
    public String getUpdateBy() { return updateBy; }
    public void setUpdateBy(String updateBy) { this.updateBy = updateBy; }
    public LocalDateTime getTopingTime() { return topingTime; }
    public void setTopingTime(LocalDateTime topingTime) { this.topingTime = topingTime; }
    public String getSessionId() { return sessionId; }
    public void setSessionId(String sessionId) { this.sessionId = sessionId; }
    public String getSessionType() { return sessionType; }
    public void setSessionType(String sessionType) { this.sessionType = sessionType; }
    public String getSessionName() { return sessionName; }
    public void setSessionName(String sessionName) { this.sessionName = sessionName; }
    public String getAvatar() { return avatar; }
    public void setAvatar(String avatar) { this.avatar = avatar; }
    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }
    public String getIsTop() { return isTop; }

    /**
     * 修复置顶不回显：
     * im_session 表落库的是字符标志位 is_top / is_muted，而 {@link #isTop()} / {@link #isNotDisturb()}
     * 读的是整型状态位 topStatus / muteStatus，两条轨道此前互不同步——
     * 仓储读库（convertToDomain）只灌字符串，导致状态位恒为 null，列表接口的 top 恒为 false，
     * 库里明明已置顶也看不出来。
     * 现以字符串标志位为唯一入库口径：赋值字符串的同时推导出状态位，
     * 读库路径与新建会话路径（ImChatSessionWriter 直接 set "0"）自动收敛，无需改仓储与建会话代码。
     */
    public void setIsTop(String isTop) {
        this.isTop = isTop;
        this.topStatus = "1".equals(isTop) ? 1 : 0;
    }

    public String getIsMuted() { return isMuted; }

    /**
     * 修复静音不回显：与 {@link #setIsTop(String)} 同理，同步推导 muteStatus。
     */
    public void setIsMuted(String isMuted) {
        this.isMuted = isMuted;
        this.muteStatus = "1".equals(isMuted) ? 1 : 0;
    }

    public String getUserId() { return ownerId != null ? String.valueOf(ownerId) : null; }
    public String getToUserId() { return chatType != null && chatType == 1 ? null : sessionId; }
    public String getToUserName() { return targetName; }
    public String getToUserPhoto() { return targetAvatar; }
    public String getGroupId() { return chatType != null && chatType == 1 ? sessionId : null; }
    public int getUnRead() { return unreadCount != null ? unreadCount : 0; }
    public int getMentionUnread() { return mentionUnread != null ? mentionUnread : 0; }
    public void setMentionUnread(Integer mentionUnread) { this.mentionUnread = mentionUnread; }
    public boolean isTop() { return topStatus != null && topStatus == 1; }
    public boolean isNotDisturb() { return muteStatus != null && muteStatus == 1; }
    public boolean isShow() { return showStatus == null || showStatus == 1; }
    public String getType() { return chatType != null && chatType == 1 ? "group" : "friend"; }

    public void updateLastChatTime() {
        this.lastMessageTime = LocalDateTime.now();
    }

    public static ImChatSession of(String id, String userId, String userName, String userPhoto,
                                  String toUserId, String toUserName, String toUserPhoto,
                                  String chatType, String groupId) {
        ImChatSession s = new ImChatSession();
        s.id = id;
        s.ownerId = Long.parseLong(userId);
        s.targetName = toUserName;
        s.targetAvatar = toUserPhoto;
        s.chatType = "group".equals(chatType) ? 1 : 0;
        s.targetId = groupId != null ? groupId : toUserId;
        s.sessionId = s.targetId;
        s.unreadCount = 0;
        s.topStatus = 0;
        s.muteStatus = 0;
        s.showStatus = 1;
        s.status = 1;
        s.createTime = LocalDateTime.now();
        return s;
    }

    /**
     * 20261212-chenweihua：会话 ID 派生规则，原样承接
     * ImMessageApplicationServiceImpl.buildChatSessionId：群聊直接用群 ID（不做空值拦截），
     * 私聊为双方 ID 按 {@link #compareUserId} 排序后下划线拼接；任一方 null/空串返回 null。
     * 20261212 R6-6：仓储层 ImMessageRepositoryImpl 的历史查询派生分支已委托本方法
     * （其 sessionId 直通/越权拒绝/空值回退口径仍留仓储层）。
     */
    public static String buildSessionId(String userId, String toUserId, String type) {
        if (ChatType.fromRawType(type).isGroup()) {
            return toUserId;
        }
        if (userId == null || userId.isEmpty() || toUserId == null || toUserId.isEmpty()) {
            return null;
        }
        return compareUserId(userId, toUserId) <= 0 ? userId + "_" + toUserId : toUserId + "_" + userId;
    }

    /** 兼容数字 ID 与 UUID/字符串 ID 的会话排序；仓储层历史查询派生已委托本口径（R6-6）。 */
    public static int compareUserId(String userId, String toUserId) {
        if (isNumericUserId(userId) && isNumericUserId(toUserId)) {
            return new BigInteger(userId).compareTo(new BigInteger(toUserId));
        }
        return userId.compareTo(toUserId);
    }

    private static boolean isNumericUserId(String value) {
        return value != null && value.matches("\\d+");
    }

    public void resetUnread() {
        this.unreadCount = 0;
    }

    public void incrementUnread() {
        this.unreadCount = (this.unreadCount == null ? 0 : this.unreadCount) + 1;
    }

    public void incrementUnRead() {
        incrementUnread();
    }

    public void hide() {
        this.showStatus = 0;
    }

    /**
     * 修复静音设置不生效：
     * 此前只改状态位 muteStatus，而仓储 convertToPO 落库读的是 isMuted，
     * 结果 setNotDisturb 后 updateById 写回的仍是读库时的旧值，im_session.is_muted 零变化。
     * 现两个字段一并赋值，保证状态位与入库标志位一致。
     */
    public void setNotDisturb(boolean enabled) {
        this.muteStatus = enabled ? 1 : 0;
        this.isMuted = enabled ? "1" : "0";
    }

    /**
     * 置顶/取消置顶：状态位与入库标志位一并赋值（同 {@link #setNotDisturb(boolean)}）。
     * topingTime 仅作内存排序语义保留——im_session 表无 toping_time 列，
     * 列表排序由 ImSessionMapper.xml 的 ORDER BY is_top DESC, last_message_time DESC 保证，故不落库。
     */
    public void setIsTop(boolean top) {
        this.topStatus = top ? 1 : 0;
        this.isTop = top ? "1" : "0";
        if (top) {
            this.topingTime = LocalDateTime.now();
        } else {
            this.topingTime = null;
        }
    }
}
