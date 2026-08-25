package org.flowengine.market.domain.model.aggregate;

import lombok.Getter;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.market.domain.model.value.PostStatus;

import java.time.LocalDateTime;

/**
 * 论坛帖子聚合根
 * <p>
 * 论坛帖子是市场模块的核心聚合根，包含帖子的完整业务逻辑。
 * 聚合根负责维护帖子的整体一致性和业务规则。
 * </p>
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Slf4j
@Getter
public class ForumPost {

    /** 帖子ID */
    private final String id;

    /** 帖子标题 */
    private String title;

    /** 帖子内容 */
    private String content;

    /** 所属分类：tech-技术交流/experience-经验分享/qa-问答/resource-资源共享 */
    private final String category;

    /** 发帖用户ID */
    private final String userId;

    /** 回复数量 */
    @Setter
    private Integer replyCount;

    /** 浏览数量 */
    @Setter
    private Integer viewCount;

    /** 点赞数量 */
    @Setter
    private Integer likeCount;

    /** 是否精华：0-否/1-是 */
    @Setter
    private String isEssence;

    /** 创建时间 */
    private final LocalDateTime createTime;

    /** 更新时间 */
    @Setter
    private LocalDateTime updateTime;

    public ForumPost(String id, String title, String content, String category, String userId,
                     Integer replyCount, Integer viewCount, Integer likeCount, String isEssence,
                     LocalDateTime createTime, LocalDateTime updateTime) {
        this.id = id;
        this.title = title;
        this.content = content;
        this.category = category;
        this.userId = userId;
        this.replyCount = replyCount;
        this.viewCount = viewCount;
        this.likeCount = likeCount;
        this.isEssence = isEssence;
        this.createTime = createTime;
        this.updateTime = updateTime;
    }

    // ==================== 业务方法 ====================

    /**
     * 创建论坛帖子
     *
     * @param id 帖子ID
     * @param title 帖子标题
     * @param content 帖子内容
     * @param category 分类
     * @param userId 用户ID
     * @return 新创建的论坛帖子聚合根
     */
    public static ForumPost create(String id, String title, String content,
                                   String category, String userId) {
        LocalDateTime now = LocalDateTime.now();
        ForumPost post = new ForumPost(
                id, title, content, category, userId,
                0, 0, 0, "0",
                now, now
        );
        log.info("[ForumPost] 创建论坛帖子, title={}, userId={}", title, userId);
        return post;
    }

    /**
     * 设置为精华帖
     *
     * @param operatorId 操作人ID
     */
    public void markAsEssence(String operatorId) {
        if ("1".equals(this.isEssence)) {
            log.warn("[ForumPost] 帖子已是精华, id={}", this.id);
            return;
        }
        this.isEssence = "1";
        this.updateTime = LocalDateTime.now();
        log.info("[ForumPost] 设置精华帖, id={}, operatorId={}", this.id, operatorId);
    }

    /**
     * 取消精华
     *
     * @param operatorId 操作人ID
     */
    public void unmarkEssence(String operatorId) {
        if (!"1".equals(this.isEssence)) {
            log.warn("[ForumPost] 帖子不是精华, id={}", this.id);
            return;
        }
        this.isEssence = "0";
        this.updateTime = LocalDateTime.now();
        log.info("[ForumPost] 取消精华, id={}, operatorId={}", this.id, operatorId);
    }

    /**
     * 点赞
     *
     * @param operatorId 操作人ID
     */
    public void like(String operatorId) {
        this.likeCount++;
        this.updateTime = LocalDateTime.now();
        log.debug("[ForumPost] 点赞, id={}, operatorId={}, count={}", this.id, operatorId, this.likeCount);
    }

    /**
     * 取消点赞
     *
     * @param operatorId 操作人ID
     */
    public void unlike(String operatorId) {
        if (this.likeCount > 0) {
            this.likeCount--;
        }
        this.updateTime = LocalDateTime.now();
        log.debug("[ForumPost] 取消点赞, id={}, operatorId={}, count={}", this.id, operatorId, this.likeCount);
    }

    /**
     * 增加浏览数
     *
     * @param count 增加数量
     */
    public void incrementViewCount(int count) {
        this.viewCount += count;
        this.updateTime = LocalDateTime.now();
        log.debug("[ForumPost] 增加浏览数, id={}, count={}", this.id, count);
    }

    /**
     * 增加回复数
     *
     * @param count 增加数量
     */
    public void incrementReplyCount(int count) {
        this.replyCount += count;
        this.updateTime = LocalDateTime.now();
        log.debug("[ForumPost] 增加回复数, id={}, count={}", this.id, count);
    }

    /**
     * 编辑帖子
     *
     * @param title 新标题
     * @param content 新内容
     * @param operatorId 操作人ID
     */
    public void edit(String title, String content, String operatorId) {
        if (!this.userId.equals(operatorId)) {
            log.warn("[ForumPost] 无权编辑帖子, id={}, operatorId={}", this.id, operatorId);
            return;
        }
        this.title = title;
        this.content = content;
        this.updateTime = LocalDateTime.now();
        log.info("[ForumPost] 编辑帖子, id={}, operatorId={}", this.id, operatorId);
    }

    // ==================== 查询方法 ====================

    /**
     * 判断是否是精华帖
     *
     * @return true-精华帖
     */
    public boolean isEssence() {
        return "1".equals(this.isEssence);
    }

    /**
     * 判断是否可以删除
     *
     * @param operatorId 操作人ID
     * @return true-可删除
     */
    public boolean canDelete(String operatorId) {
        return this.userId.equals(operatorId);
    }

    /**
     * 判断是否可以编辑
     *
     * @param operatorId 操作人ID
     * @return true-可编辑
     */
    public boolean canEdit(String operatorId) {
        return this.userId.equals(operatorId);
    }

    /**
     * 获取帖子状态
     *
     * @return 帖子状态
     */
    public PostStatus getStatus() {
        return PostStatus.PUBLISHED;
    }
}
