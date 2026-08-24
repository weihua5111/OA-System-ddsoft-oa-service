package org.flowengine.wiki.infrastructure.wiki.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 词条版本历史持久化对象
 */
@Data
@EqualsAndHashCode(callSuper = false)
@TableName("fe_wiki_version")
public class WikiVersionPO extends WikiBaseEntity {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 词条ID */
    private Long articleId;

    /** 版本号 */
    private Integer version;

    /** 修改内容 */
    private String changeContent;

    /** 修改前的词条内容 */
    private String beforeContent;

    /** 修改后的词条内容 */
    private String afterContent;

    /** 修改人ID */
    private Long userId;

    /** 修改人名称 */
    private String userName;
}
