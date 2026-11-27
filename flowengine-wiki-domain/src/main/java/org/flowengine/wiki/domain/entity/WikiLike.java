package org.flowengine.wiki.domain.entity;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 文档点赞关系。
 * 20261127-chenweihua：与收藏同构，(user_id, article_id) 局部唯一 + ON CONFLICT 幂等。
 */
@Data
public class WikiLike implements Serializable {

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
