package org.flowengine.community.infrastructure.community.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.ToString;

import java.io.Serial;
import java.time.LocalDateTime;

/**
 * 电子书架PO
 */
@ToString(callSuper = true)
@TableName("qs_ebook_shelf")
@KeySequence("qs_ebook_shelf_seq")
public class EbookShelfPO extends CommunityBasePO {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 用户ID
     */
    private String userId;

    /**
     * 电子书ID
     */
    private Long ebookId;

    /**
     * 当前章节ID
     */
    private Long currentChapterId;

    /**
     * 阅读进度百分比
     */
    private Integer readProgress;

    /**
     * 最后阅读时间
     */
    private LocalDateTime lastReadTime;

    public String getUserId() {
        return userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public Long getEbookId() {
        return ebookId;
    }

    public void setEbookId(Long ebookId) {
        this.ebookId = ebookId;
    }

    public Long getCurrentChapterId() {
        return currentChapterId;
    }

    public void setCurrentChapterId(Long currentChapterId) {
        this.currentChapterId = currentChapterId;
    }

    public Integer getReadProgress() {
        return readProgress;
    }

    public void setReadProgress(Integer readProgress) {
        this.readProgress = readProgress;
    }

    public LocalDateTime getLastReadTime() {
        return lastReadTime;
    }

    public void setLastReadTime(LocalDateTime lastReadTime) {
        this.lastReadTime = lastReadTime;
    }
}
