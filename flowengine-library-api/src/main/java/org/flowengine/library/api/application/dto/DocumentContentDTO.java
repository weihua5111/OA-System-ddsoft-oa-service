package org.flowengine.library.api.application.dto;

import lombok.Data;
import java.io.Serializable;

/**
 * 文档内容DTO
 */
@Data
public class DocumentContentDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 主键ID */
    private String id;

    /** 文档标题 */
    private String title;

    /** 文档类型(1-富文本 2-Markdown 3-附件) */
    private Integer docType;

    /** 内容 */
    private String content;

    /** 版本号 */
    private Integer version;

    /** 上次修改者 */
    private String updateBy;

    /** 上次修改时间 */
    private String updateTime;
}
