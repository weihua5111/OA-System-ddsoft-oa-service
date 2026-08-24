package org.flowengine.workflow.application.workflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Tab1: 基本属性 - 图标配置 DTO
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "图标配置")
public class IconConfigDTO {
    private Integer iconType;
    private String imgurl;
    private String imgurl2;
    private String imgurl3;
}
