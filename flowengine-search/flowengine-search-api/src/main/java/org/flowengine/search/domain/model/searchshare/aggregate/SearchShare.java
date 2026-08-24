package org.flowengine.search.domain.model.searchshare.aggregate;

import lombok.Getter;
import org.flowengine.domain.AggregateRoot;
import org.flowengine.domain.event.DomainEvent;

import java.time.LocalDateTime;

/**
 * 搜索分享聚合根
 *
 * @author 陈伟华
 */
@Getter
public class SearchShare extends AggregateRoot<SearchShare> {

    /** 分享人ID */
    String shareUserId;

    /** 分享人名称 */
    String shareUserName;

    /** 接收人ID */
    String receiveUserId;

    /** 接收人名称 */
    String receiveUserName;

    /** 标题 */
    String title;

    /** 内容 */
    String content;

    /** 来源模块 */
    String sourceModule;

    /** 来源ID */
    String sourceId;

    /** 访问URL */
    String accessUrl;

    /** 已读状态 */
    String readStatus;

    /** 阅读时间 */
    LocalDateTime readTime;

    /** 创建时间 */
    LocalDateTime createTime;

    /** 删除标志 */
    String delFlag;

    /**
     * 已读状态枚举
     */
    public enum ReadStatus {
        UNREAD("0", "未读"),
        READ("1", "已读");

        private final String code;
        private final String description;

        ReadStatus(String code, String description) {
            this.code = code;
            this.description = description;
        }

        public String getCode() {
            return code;
        }

        public String getDescription() {
            return description;
        }
    }

    /**
     * 包级私有全参构造器
     */
    SearchShare(
            String id,
            String shareUserId,
            String shareUserName,
            String receiveUserId,
            String receiveUserName,
            String title,
            String content,
            String sourceModule,
            String sourceId,
            String accessUrl,
            String readStatus,
            LocalDateTime readTime,
            LocalDateTime createTime,
            String delFlag
    ) {
        this.id = Long.parseLong(id);
        this.shareUserId = shareUserId;
        this.shareUserName = shareUserName;
        this.receiveUserId = receiveUserId;
        this.receiveUserName = receiveUserName;
        this.title = title;
        this.content = content;
        this.sourceModule = sourceModule;
        this.sourceId = sourceId;
        this.accessUrl = accessUrl;
        this.readStatus = readStatus;
        this.readTime = readTime;
        this.createTime = createTime;
        this.delFlag = delFlag;
    }

    /**
     * 默认无参构造器
     */
    public SearchShare() {
        this.readStatus = ReadStatus.UNREAD.getCode();
    }

    // ==================== 静态工厂方法 ====================

    /**
     * 创建分享
     */
    public static SearchShare create(
            String shareUserId,
            String shareUserName,
            String receiveUserId,
            String receiveUserName,
            String title,
            String content,
            String sourceModule,
            String sourceId,
            String accessUrl
    ) {
        SearchShare share = new SearchShare();
        share.id = System.currentTimeMillis();
        share.shareUserId = shareUserId;
        share.shareUserName = shareUserName;
        share.receiveUserId = receiveUserId;
        share.receiveUserName = receiveUserName;
        share.title = title;
        share.content = content;
        share.sourceModule = sourceModule;
        share.sourceId = sourceId;
        share.accessUrl = accessUrl;
        share.readStatus = ReadStatus.UNREAD.getCode();
        share.createTime = LocalDateTime.now();
        share.delFlag = "0";
        return share;
    }

    // ==================== 业务方法 ====================

    /**
     * 标记为已读
     */
    public void markAsRead() {
        this.readStatus = ReadStatus.READ.getCode();
        this.readTime = LocalDateTime.now();
    }

    // ==================== 状态判断方法 ====================

    public boolean isDeleted() {
        return "1".equals(this.delFlag);
    }

    public boolean isRead() {
        return ReadStatus.READ.getCode().equals(this.readStatus);
    }

    public boolean isUnread() {
        return ReadStatus.UNREAD.getCode().equals(this.readStatus);
    }

    @Override
    public void applyEvent(DomainEvent event) {
        // 暂不实现事件溯源功能
    }

    @Override
    protected Class<SearchShare> getType() {
        return SearchShare.class;
    }
}
