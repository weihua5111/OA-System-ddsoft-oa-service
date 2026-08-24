package org.flowengine.admin.application.home.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 面板项DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "面板项DTO")
public class PanelItemDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "面板项ID")
    private String i;

    @Schema(description = "X坐标")
    private Integer x;

    @Schema(description = "Y坐标")
    private Integer y;

    @Schema(description = "宽度")
    private Integer w;

    @Schema(description = "高度")
    private Integer h;

    @Schema(description = "面板项名称")
    private String name;

    @Schema(description = "面板项标签")
    private String label;
}
