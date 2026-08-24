package org.flowengine.ebook.domain.model.ebook.aggregate;

import lombok.Getter;
import lombok.Setter;
import org.flowengine.domain.AggregateRoot;
import org.flowengine.domain.event.DomainEvent;

import java.time.LocalDateTime;

/**
 * 阅读记录
 */
@Getter
@Setter
public class ReadRecord extends AggregateRoot<ReadRecord> {

    /**
     * 电子书ID
     */
    private Long ebookId;

    /**
     * 用户ID
     */
    private Long userId;

    /**
     * 当前页码
     */
    private Integer currentPage;

    /**
     * 阅读进度百分比
     */
    private Double progress;

    /**
     * 阅读时长（秒）
     */
    private Long readDuration;

    /**
     * 开始阅读时间
     */
    private LocalDateTime startTime;

    /**
     * 最后阅读时间
     */
    private LocalDateTime lastReadTime;

    /**
     * 是否完成（0未完成/1已完成）
     */
    private Integer finished;

    /**
     * 删除标志（0存在/1删除）
     */
    private Integer delFlag;

    /**
     * 租户ID
     */
    private Long tenantId;

    /**
     * 更新阅读进度
     */
    public void updateProgress(Integer page, Integer totalPages) {
        this.currentPage = page;
        this.lastReadTime = LocalDateTime.now();
        if (totalPages != null && totalPages > 0) {
            this.progress = (double) page / totalPages * 100;
        }
    }

    /**
     * 标记完成
     */
    public void markFinished() {
        this.finished = 1;
    }

    @Override
    public void applyEvent(DomainEvent event) {
    }

    @Override
    protected Class<ReadRecord> getType() {
        return ReadRecord.class;
    }
}