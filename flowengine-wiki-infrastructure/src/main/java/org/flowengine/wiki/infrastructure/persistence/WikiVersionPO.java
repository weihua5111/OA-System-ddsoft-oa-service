package org.flowengine.wiki.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.time.LocalDateTime;

/**
 * 20261127-chenweihua
 * 文档版本快照持久化对象（fe_wiki_version）。
 */
@Data
@Accessors(chain = true)
@TableName("fe_wiki_version")
public class WikiVersionPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long articleId;

    private Integer versionNo;

    private String title;

    private String summary;

    private String content;

    private String changeNote;

    private Long editorId;

    private String tenantId;

    private String delFlag;

    private Long createBy;

    private LocalDateTime createTime;

    private Long updateBy;

    private LocalDateTime updateTime;
}
