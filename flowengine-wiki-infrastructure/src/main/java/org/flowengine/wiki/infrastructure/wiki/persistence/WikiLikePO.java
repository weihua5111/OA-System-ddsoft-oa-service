package org.flowengine.wiki.infrastructure.wiki.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 词条点赞持久化对象
 */
@Data
@EqualsAndHashCode(callSuper = false)
@TableName("fe_wiki_like")
public class WikiLikePO extends WikiBaseEntity {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 词条ID */
    private Long articleId;

    /** 用户ID */
    private Long userId;

    /** 用户名称 */
    private String userName;
}
