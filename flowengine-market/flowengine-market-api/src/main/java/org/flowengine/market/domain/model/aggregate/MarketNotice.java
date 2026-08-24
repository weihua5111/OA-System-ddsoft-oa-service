package org.flowengine.market.domain.model.aggregate;

import lombok.Getter;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.market.domain.model.value.NoticeLevel;

import java.time.LocalDateTime;

/**
 * 市场公告聚合根
 * <p>
 * 公告是市场模块的核心聚合根，包含公告的完整业务逻辑。
 * 聚合根负责维护公告的整体一致性和业务规则。
 * </p>
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Slf4j
@Getter
public class MarketNotice {

    /** 公告ID */
    private final String id;

    /** 公告标题 */
    private String title;

    /** 公告内容 */
    private String content;

    /** 公告类型：system-系统公告/policy-政策通知/guide-操作指南 */
    private String type;

    /** 公告级别 */
    @Setter
    private NoticeLevel level;

    /** 发布时间 */
    @Setter
    private LocalDateTime publishTime;

    /** 状态：published-已发布/draft-草稿 */
    @Setter
    private String status;

    /** 创建时间 */
    private final LocalDateTime createTime;

    /** 更新时间 */
    @Setter
    private LocalDateTime updateTime;

    public MarketNotice(String id, String title, String content, String type,
                        NoticeLevel level, LocalDateTime publishTime, String status,
                        LocalDateTime createTime, LocalDateTime updateTime) {
        this.id = id;
        this.title = title;
        this.content = content;
        this.type = type;
        this.level = level;
        this.publishTime = publishTime;
        this.status = status;
        this.createTime = createTime;
        this.updateTime = updateTime;
    }

    // ==================== 业务方法 ====================

    /**
     * 创建市场公告
     *
     * @param id 公告ID
     * @param title 公告标题
     * @param content 公告内容
     * @param type 公告类型
     * @return 新创建的市场公告聚合根
     */
    public static MarketNotice create(String id, String title, String content, String type) {
        LocalDateTime now = LocalDateTime.now();
        MarketNotice notice = new MarketNotice(
                id, title, content, type,
                NoticeLevel.fromType(type),
                null, "draft",
                now, now
        );
        log.info("[MarketNotice] 创建市场公告, title={}", title);
        return notice;
    }

    /**
     * 发布公告
     *
     * @param operatorId 操作人ID
     */
    public void publish(String operatorId) {
        if ("published".equals(this.status)) {
            log.warn("[MarketNotice] 公告已发布, id={}", this.id);
            return;
        }
        this.status = "published";
        this.publishTime = LocalDateTime.now();
        this.updateTime = LocalDateTime.now();
        log.info("[MarketNotice] 发布公告, id={}, operatorId={}", this.id, operatorId);
    }

    /**
     * 撤回公告
     *
     * @param operatorId 操作人ID
     */
    public void withdraw(String operatorId) {
        if (!"published".equals(this.status)) {
            log.warn("[MarketNotice] 公告未发布, id={}", this.id);
            return;
        }
        this.status = "draft";
        this.publishTime = null;
        this.updateTime = LocalDateTime.now();
        log.info("[MarketNotice] 撤回公告, id={}, operatorId={}", this.id, operatorId);
    }

    /**
     * 更新公告内容
     *
     * @param title 新标题
     * @param content 新内容
     * @param type 新类型
     * @param operatorId 操作人ID
     */
    public void update(String title, String content, String type, String operatorId) {
        this.title = title;
        this.content = content;
        this.type = type;
        this.level = NoticeLevel.fromType(type);
        this.updateTime = LocalDateTime.now();
        log.info("[MarketNotice] 更新公告, id={}, operatorId={}", this.id, operatorId);
    }

    /**
     * 设置公告级别
     *
     * @param level 公告级别
     * @param operatorId 操作人ID
     */
    public void setLevel(NoticeLevel level, String operatorId) {
        this.level = level;
        this.updateTime = LocalDateTime.now();
        log.info("[MarketNotice] 设置公告级别, id={}, level={}, operatorId={}", this.id, level, operatorId);
    }

    // ==================== 查询方法 ====================

    /**
     * 判断是否已发布
     *
     * @return true-已发布
     */
    public boolean isPublished() {
        return "published".equals(this.status);
    }

    /**
     * 判断是否需要高亮
     *
     * @return true-需要高亮
     */
    public boolean needsHighlight() {
        return this.level != null && this.level.needsHighlight();
    }

    /**
     * 判断是否紧急
     *
     * @return true-紧急
     */
    public boolean isUrgent() {
        return this.level != null && this.level.isUrgent();
    }

    /**
     * 获取公告级别描述
     *
     * @return 级别描述
     */
    public String getLevelDescription() {
        return this.level != null ? this.level.getDescription() : NoticeLevel.NORMAL.getDescription();
    }

    /**
     * 判断是否可以删除
     *
     * @return true-可删除
     */
    public boolean canDelete() {
        return !isPublished();
    }
}
