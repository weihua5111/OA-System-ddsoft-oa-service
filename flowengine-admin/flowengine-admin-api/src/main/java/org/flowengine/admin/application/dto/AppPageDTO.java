package org.flowengine.admin.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 应用分页查询DTO
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "应用分页查询DTO")
public class AppPageDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "页码")
    private Integer pageNum = 1;

    @Schema(description = "每页数量")
    private Integer pageSize = 10;

    @Schema(description = "应用名称")
    private String appName;

    @Schema(description = "应用编码")
    private String appCode;

    @Schema(description = "应用类型")
    private String appType;

    @Schema(description = "分类ID")
    private Long categoryId;

    @Schema(description = "状态")
    private String status;

    @Schema(description = "安装状态")
    private String installStatus;
}
