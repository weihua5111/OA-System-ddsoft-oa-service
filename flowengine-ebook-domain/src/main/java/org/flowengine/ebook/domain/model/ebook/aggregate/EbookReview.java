package org.flowengine.ebook.domain.model.ebook.aggregate;

import lombok.Getter;
import lombok.Setter;
import org.flowengine.domain.AggregateRoot;
import org.flowengine.domain.event.DomainEvent;

import java.time.LocalDateTime;

/**
 * 书评
 *
 * @author 陈伟华
 * @since 2026-04-17
 */
@Getter
@Setter
public class EbookReview extends AggregateRoot<EbookReview> {

    /**
     * 电子书ID
     */
    private String bookId;

    /**
     * 用户ID
     */
    private String userId;

    /**
     * 用户名
     */
    private String userName;

    /**
     * 评分（1-5星）
     */
    private Integer rating;

    /**
     * 评论内容
     */
    private String content;

    /**
     * 点赞数
     */
    private Integer likeCount;

    /**
     * 是否匿名
     */
    private Boolean anonymous;

    /**
     * 回复数
     */
    private Integer replyCount;

    public EbookReview() {
        super();
        initAggregate(null);
        this.likeCount = 0;
        this.replyCount = 0;
        this.anonymous = false;
    }

    public EbookReview(String bookId, String userId, Integer rating, String content) {
        this();
        this.bookId = bookId;
        this.userId = userId;
        this.rating = rating;
        this.content = content;
    }

    @Override
    public void applyEvent(DomainEvent event) {
    }

    @Override
    protected Class<EbookReview> getType() {
        return EbookReview.class;
    }

    /**
     * 增加点赞
     */
    public void incrementLikeCount() {
        this.likeCount = (this.likeCount == null ? 0 : this.likeCount) + 1;
    }

    /**
     * 减少点赞
     */
    public void decrementLikeCount() {
        this.likeCount = Math.max(0, (this.likeCount == null ? 0 : this.likeCount) - 1);
    }
}