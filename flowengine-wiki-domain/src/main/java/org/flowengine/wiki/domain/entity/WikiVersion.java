package org.flowengine.wiki.domain.entity;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 文档版本快照。
 * 20261127-chenweihua：只在「发布」与「已发布文档被编辑/回滚」时落一条，
 * 草稿阶段的反复修改不留快照（避免版本列表被草稿噪声淹没）。
 */
@Data
public class WikiVersion implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    private Long articleId;

    private Integer versionNo;

    private String title;

    private String summary;

    private String content;

    /** 变更说明（回滚时由服务端写入「回滚到 vN」） */
    private String changeNote;

    private Long editorId;

    private String tenantId;

    private String delFlag;

    private Long createBy;

    private LocalDateTime createTime;

    private Long updateBy;

    private LocalDateTime updateTime;
}
