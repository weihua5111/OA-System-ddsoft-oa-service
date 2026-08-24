package org.flowengine.configuration.application.configuration.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 20260328-陈伟华-应用图标VO
 */
@Data
@Schema(description = "应用图标")
public class AppIconVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "ID")
    private Long id;

    @Schema(description = "名称")
    private String name;

    @Schema(description = "图标URL")
    private String iconUrl;

    @Schema(description = "背景色")
    private String backgroundColor;

    @Schema(description = "跳转URL")
    private String jumpUrl;

    @Schema(description = "打开方式")
    private String openMode;

    @Schema(description = "排序")
    private Integer sortOrder;

    @Schema(description = "状态")
    private Integer status;
}
