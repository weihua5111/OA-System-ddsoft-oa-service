package org.flowengine.workflow.application.workflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 书签数据传输对象
 */
@Data
@Schema(name = "BookmarkDTO", description = "书签数据传输对象")
public class BookmarkDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "书签ID")
    private Long id;

    @Schema(description = "流程实例ID")
    private String instId;

    @Schema(description = "用户ID")
    private Long userId;

    @Schema(description = "书签名称")
    private String bookmarkName;

    @Schema(description = "书签URL")
    private String bookmarkUrl;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;
}
