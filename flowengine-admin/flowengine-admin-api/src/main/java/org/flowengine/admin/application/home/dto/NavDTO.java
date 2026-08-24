package org.flowengine.admin.application.home.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 平台导航DTO
 * 对应前端 AffairsPlatformNavPanel 组件
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "平台导航DTO")
public class NavDTO {

    @Schema(description = "导航ID")
    private String id;

    @Schema(description = "导航名称")
    private String name;

    @Schema(description = "导航图标")
    private String icon;

    @Schema(description = "导航链接")
    private String link;

    @Schema(description = "导航描述")
    private String description;
}
