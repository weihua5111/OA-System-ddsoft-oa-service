package org.flowengine.admin.application.home.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 专题子项DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "专题子项DTO")
public class TopicItemDTO {

    @Schema(description = "子项ID")
    private String id;

    @Schema(description = "子项名称")
    private String name;

    @Schema(description = "子项图标")
    private String icon;
}
