package org.flowengine.newscollect.domain.model.newscollect.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * NewsCollectNode entity - represents a node in the news collection tree structure
 */
@Data
@EqualsAndHashCode(callSuper = false)
public class NewsCollectNode {

    private static final long serialVersionUID = 1L;

    public NewsCollectNode() {
    }

    public NewsCollectNode(Long id) {
        this.id = id;
    }

    /** Primary key */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** Parent node ID: 0 means root node */
    private Long parentId;

    /** News collection ID */
    private Long newsCollectId;

    /** Sort order */
    private Integer sort;

    /** Directory name */
    private String dirName;

    /** Create time */
    private LocalDateTime createTime;

    /** Update time */
    private LocalDateTime updateTime;

    /** Content type: 0-directory, 1-article */
    private Integer contentType;

    /** Associated news ID */
    private String newsId;

    /** Delete flag: 0-normal, 1-deleted */
    @TableLogic
    private Integer deleteFlag;

    /** Content type constant - directory */
    public static final Integer TYPE_DIRECTORY = 0;

    /** Content type constant - article */
    public static final Integer TYPE_ARTICLE = 1;

    /** Root parent ID constant */
    public static final Long ROOT_PARENT_ID = 0L;

    /**
     * Check if this is a root node
     */
    public boolean isRootNode() {
        return ROOT_PARENT_ID.equals(parentId);
    }

    /**
     * Check if this is a directory
     */
    public boolean isDirectory() {
        return TYPE_DIRECTORY.equals(contentType);
    }

    /**
     * Check if this is an article
     */
    public boolean isArticle() {
        return TYPE_ARTICLE.equals(contentType);
    }

    /**
     * Mark as directory
     */
    public void markAsDirectory() {
        this.contentType = TYPE_DIRECTORY;
    }

    /**
     * Mark as article
     */
    public void markAsArticle() {
        this.contentType = TYPE_ARTICLE;
    }
}
