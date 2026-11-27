package org.flowengine.wiki.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 文档列表行。
 * 20261127-chenweihua：canEdit 由服务端算（作者本人或管理员），
 * 前端据此决定是否显示编辑/删除，避免前端各自拼一套判断导致口径漂移。
 */
@Data
@Schema(description = "文档列表行")
public class ArticleVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private String id;

    private String spaceId;

    private String spaceName;

    private String categoryId;

    private String categoryName;

    private String title;

    private String summary;

    private List<String> tags;

    @Schema(description = "draft/published/archived")
    private String status;

    @Schema(description = "置顶 char(1)：0 否 / 1 是")
    private String topFlag;

    @Schema(description = "精华 char(1)：0 否 / 1 是")
    private String essenceFlag;

    private Integer version;

    private Integer readCount;

    private Integer likeCount;

    private Integer favoriteCount;

    private String authorId;

    private String authorName;

    /** yyyy-MM-dd HH:mm:ss */
    private String publishTime;

    /** yyyy-MM-dd HH:mm:ss */
    private String createTime;

    /** 当前用户是否已点赞 */
    private Boolean isLiked;

    /** 当前用户是否已收藏 */
    private Boolean isFavorited;

    /** 当前用户可编辑（作者或管理员） */
    private Boolean canEdit;
}
