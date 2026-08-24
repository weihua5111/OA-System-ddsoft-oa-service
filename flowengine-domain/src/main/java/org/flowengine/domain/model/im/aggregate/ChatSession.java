package org.flowengine.domain.model.im.aggregate;

import lombok.*;
import org.flowengine.domain.AggregateRoot;
import org.flowengine.domain.model.im.value.ChatType;

import java.time.LocalDateTime;

/**
 * 聊天会话聚合根（layim_users）
 *
 * ⚠️ DDD警告：聚合根的Setter已私有化，仅供MyBatis-Plus框架通过构造器使用
 * ⚠️ 业务代码禁止直接调用setter，应使用领域方法修改状态
 *
 * @author ChenWeihua
 */
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
public class ChatSession extends AggregateRoot<ChatSession> {

    private String userId;
    private String userName;
    private String userPhoto;
    private String toUserId;
    private String toUserName;
    private String toUserPhoto;
    private ChatType type;
    private String groupId;
    private LocalDateTime createTime;
    private LocalDateTime topingTime;
    private LocalDateTime lastChatTime;
    private boolean isTop = false;
    private int unRead = 0;
    private boolean notDisturb = false;
    private String duration;
    private boolean isShow = true;

    @Override
    protected Class<ChatSession> getType() {
        return ChatSession.class;
    }

    // ==================== 静态工厂方法 ====================

    public static ChatSession createFriend(String userId, String userName, String userPhoto,
                                          String toUserId, String toUserName, String toUserPhoto) {
        ChatSession session = new ChatSession();
        session.userId = userId;
        session.userName = userName;
        session.userPhoto = userPhoto;
        session.toUserId = toUserId;
        session.toUserName = toUserName;
        session.toUserPhoto = toUserPhoto;
        session.type = ChatType.FRIEND;
        session.createTime = LocalDateTime.now();
        session.lastChatTime = LocalDateTime.now();
        return session;
    }

    public static ChatSession createGroup(String userId, String userName, String userPhoto,
                                         String groupId, String groupName, String groupPhoto) {
        ChatSession session = new ChatSession();
        session.userId = userId;
        session.userName = userName;
        session.userPhoto = userPhoto;
        session.groupId = groupId;
        session.toUserId = groupId;
        session.toUserName = groupName;
        session.toUserPhoto = groupPhoto;
        session.type = ChatType.GROUP;
        session.createTime = LocalDateTime.now();
        session.lastChatTime = LocalDateTime.now();
        return session;
    }

    /**
     * 通用工厂方法（由 Application Service 调用）
     */
    public static ChatSession of(String userId, String userName, String userPhoto,
                                 String toUserId, String toUserName, String toUserPhoto,
                                 ChatType type, String groupId) {
        ChatSession session = new ChatSession();
        session.userId = userId;
        session.userName = userName;
        session.userPhoto = userPhoto;
        session.toUserId = toUserId;
        session.toUserName = toUserName;
        session.toUserPhoto = toUserPhoto;
        session.type = type;
        session.groupId = groupId;
        session.createTime = LocalDateTime.now();
        session.lastChatTime = LocalDateTime.now();
        return session;
    }

    // ==================== 业务方法 ====================

    // ==================== 会话状态 ====================

    /**
     * 判断会话是否处于活跃状态
     * 活跃状态：会话未被隐藏且未关闭
     */
    public boolean isActive() {
        return this.isShow && !isClosed();
    }

    /**
     * 判断会话是否已关闭
     * 关闭状态：isShow=false 或 未读数为-1（特殊标记值）
     */
    public boolean isClosed() {
        return !this.isShow || this.unRead < 0;
    }

    /**
     * 关闭会话
     * 关闭后会话将不再显示
     */
    public void close() {
        this.isShow = false;
    }

    /**
     * 恢复会话
     */
    public void reopen() {
        this.isShow = true;
        if (this.unRead < 0) {
            this.unRead = 0;
        }
    }

    // ==================== 未读消息 ====================

    /**
     * 判断是否有未读消息
     */
    public boolean hasUnread() {
        return this.unRead > 0;
    }

    /**
     * 获取未读消息数量
     */
    public int getUnreadCount() {
        return Math.max(0, this.unRead);
    }

    /**
     * 标记会话为已读
     * 将未读数清零
     */
    public void markAsRead() {
        this.unRead = 0;
    }

    /**
     * 收到新消息
     * 增加未读计数，同时更新最后聊天时间
     */
    public void receiveMessage() {
        this.unRead++;
        this.lastChatTime = LocalDateTime.now();
    }

    // ==================== 会话类型 ====================

    /**
     * 判断是否为单聊会话
     */
    public boolean isSingleChat() {
        return this.type != null && this.type.isFriend();
    }

    /**
     * 判断是否为群聊会话
     */
    public boolean isGroupChat() {
        return this.type != null && this.type.isGroup();
    }

    // ==================== 置顶管理 ====================

    /**
     * 判断会话是否已置顶
     */
    public boolean isPinned() {
        return this.isTop;
    }

    /**
     * 置顶会话
     */
    public void pin() {
        this.isTop = true;
        this.topingTime = LocalDateTime.now();
    }

    /**
     * 取消置顶
     */
    public void unpin() {
        this.isTop = false;
        this.topingTime = null;
    }

    // ==================== 免打扰管理 ====================

    /**
     * 判断是否开启免打扰模式
     */
    public boolean checkNotDisturb() {
        return this.notDisturb;
    }

    /**
     * 开启免打扰模式
     */
    public void enableNotDisturb() {
        this.notDisturb = true;
    }

    /**
     * 关闭免打扰模式
     */
    public void disableNotDisturb() {
        this.notDisturb = false;
    }

    /**
     * 切换免打扰状态
     */
    public void toggleNotDisturb() {
        this.notDisturb = !this.notDisturb;
    }

    // ==================== 其他业务方法 ====================

    /**
     * 更新最后聊天时间
     */
    public void updateLastChatTime() {
        this.lastChatTime = LocalDateTime.now();
    }

    /**
     * 增加未读消息计数
     */
    public void incrementUnRead() {
        this.unRead++;
    }

    /**
     * 清空未读消息计数
     */
    public void clearUnRead() {
        this.unRead = 0;
    }

    /**
     * 隐藏会话
     */
    public void hide() {
        this.isShow = false;
    }

    // ==================== MyBatis-Plus 字段映射需要的 setter ====================
    // ⚠️ 为兼容 DomainService 调用，改为 public

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public void setUserName(String userName) {
        this.userName = userName;
    }

    public void setUserPhoto(String userPhoto) {
        this.userPhoto = userPhoto;
    }

    public void setToUserId(String toUserId) {
        this.toUserId = toUserId;
    }

    public void setToUserName(String toUserName) {
        this.toUserName = toUserName;
    }

    public void setToUserPhoto(String toUserPhoto) {
        this.toUserPhoto = toUserPhoto;
    }

    public void setType(ChatType type) {
        this.type = type;
    }

    public void setGroupId(String groupId) {
        this.groupId = groupId;
    }

    public void setCreateTime(LocalDateTime createTime) {
        this.createTime = createTime;
    }

    public void setTopingTime(LocalDateTime topingTime) {
        this.topingTime = topingTime;
    }

    public void setLastChatTime(LocalDateTime lastChatTime) {
        this.lastChatTime = lastChatTime;
    }

    public void setIsTop(boolean isTop) {
        this.isTop = isTop;
    }

    public void setShow(boolean isShow) {
        this.isShow = isShow;
    }

    public void setNotDisturb(boolean notDisturb) {
        this.notDisturb = notDisturb;
    }

    public void setDuration(String duration) {
        this.duration = duration;
    }

    public void setUnRead(int unRead) {
        this.unRead = unRead;
    }

    // ==================== 显式Getter方法（JDK 25 + proc=full兼容）====================
    public boolean isTop() { return this.isTop; }
    public LocalDateTime getLastChatTime() { return this.lastChatTime; }

    @Override
    public void applyEvent(org.flowengine.domain.event.DomainEvent event) {
        // ChatSession events not yet implemented
    }
}
