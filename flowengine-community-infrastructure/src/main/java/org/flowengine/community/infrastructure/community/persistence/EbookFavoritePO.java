package org.flowengine.community.infrastructure.community.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.EqualsAndHashCode;

import java.io.Serial;
import java.time.LocalDateTime;

/**
 * 电子书收藏PO
 */
@EqualsAndHashCode(callSuper = true)
@TableName("qs_ebook_favorite")
@KeySequence("qs_ebook_favorite_seq")
public class EbookFavoritePO extends CommunityBasePO {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableField("user_id")
    private String userId;

    @TableField("ebook_id")
    private Long ebookId;

    @TableField("favorite_time")
    private LocalDateTime favoriteTime;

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

    public LocalDateTime getFavoriteTime() {
        return favoriteTime;
    }

    public void setFavoriteTime(LocalDateTime favoriteTime) {
        this.favoriteTime = favoriteTime;
    }
}
