package org.flowengine.ebook.domain.model.ebook.aggregate;

import lombok.Getter;
import lombok.Setter;
import org.flowengine.domain.AggregateRoot;
import org.flowengine.domain.event.DomainEvent;

import java.time.LocalDateTime;

/**
 * 阅读记录聚合根
 * 记录用户阅读电子书的行为
 */
@Getter
@Setter
public class EbookRead extends AggregateRoot<EbookRead> {

    private String bookId;

    private String userId;

    private LocalDateTime readTime;

    private Integer progress;

    private Integer duration;

    public EbookRead() {
        super();
        this.readTime = LocalDateTime.now();
        this.progress = 0;
        this.duration = 0;
    }

    public EbookRead(String bookId, String userId) {
        this();
        this.bookId = bookId;
        this.userId = userId;
    }

    public void updateProgress(Integer progress, String operator) {
        this.progress = progress;
        this.updateAggregate(operator);
    }

    public void addDuration(Integer seconds, String operator) {
        this.duration = (this.duration == null ? 0 : this.duration) + seconds;
        this.updateAggregate(operator);
    }

    @Override
    public void applyEvent(DomainEvent event) {
    }

    @Override
    protected Class<EbookRead> getType() {
        return EbookRead.class;
    }
}