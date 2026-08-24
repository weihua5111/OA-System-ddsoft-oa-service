package org.flowengine.workflow.application.workflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;

/**
 * 快捷意见分组数据传输对象
 */
@Data
@Schema(name = "QuickOpinionGroupDTO", description = "快捷意见分组数据传输对象")
public class QuickOpinionGroupDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "分组ID")
    private Long id;

    @Schema(description = "用户ID")
    private Long userId;

    @Schema(description = "分组名称")
    private String groupName;

    @Schema(description = "排序")
    private Integer sortOrder;
}
