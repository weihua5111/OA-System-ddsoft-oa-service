package org.flowengine.wiki.domain.entity;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 文档收藏关系。
 * 20261127-chenweihua：(user_id, article_id) 局部唯一；取消收藏走软删，
 * 再次收藏由唯一索引 + ON CONFLICT 保证幂等（不需要先物理删）。
 */
@Data
public class WikiFavorite implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    private Long userId;

    private Long articleId;

    private String tenantId;

    private String delFlag;

    private Long createBy;

    private LocalDateTime createTime;

    private Long updateBy;

    private LocalDateTime updateTime;
}
