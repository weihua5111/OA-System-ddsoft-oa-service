package org.flowengine.admin.application.home.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 快捷应用DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "快捷应用DTO")
public class QuickAppDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "应用ID")
    private Long id;

    @Schema(description = "应用名称")
    private String appName;

    @Schema(description = "应用图标")
    private String icon;

    @Schema(description = "应用编码")
    private String appCode;

    @Schema(description = "路由地址")
    private String routePath;

    @Schema(description = "排序号")
    private Integer orderNum;

    @Schema(description = "是否启用: 0-禁用, 1-启用")
    private String status;
}
