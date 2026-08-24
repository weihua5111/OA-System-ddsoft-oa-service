package org.flowengine.workflow.application.workflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;

/**
 * 印章数据传输对象
 */
@Data
@Schema(name = "WorkflowStampDTO", description = "印章数据传输对象")
public class WorkflowStampDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "印章ID")
    private Long id;

    @Schema(description = "用户ID")
    private Long userId;

    @Schema(description = "印章名称")
    private String stampName;

    @Schema(description = "印章图片路径")
    private String stampPath;

    @Schema(description = "印章类型: PERSONAL-个人, COMPANY-公司")
    private String stampType;

    @Schema(description = "是否默认")
    private Boolean isDefault;

    @Schema(description = "宽度")
    private Integer width;

    @Schema(description = "高度")
    private Integer height;
}
