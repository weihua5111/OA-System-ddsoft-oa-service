package org.flowengine.wiki.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 版本列表行（不含正文，避免版本列表把整篇 HTML 全量下发）。
 * 20261127-chenweihua：正文只在回滚时由服务端按 versionNo 读取，前端不需要。
 */
@Data
@Schema(description = "文档版本")
public class VersionVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Integer versionNo;

    private String title;

    private String summary;

    private String changeNote;

    private String editorId;

    private String editorName;

    /** yyyy-MM-dd HH:mm:ss */
    private String createTime;
}
