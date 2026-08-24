package org.flowengine.community.application.community.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 标签 DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "标签DTO")
public class LabelDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "标签ID")
    private Long id;

    @Schema(description = "标签名称")
    private String name;

    @Schema(description = "标签颜色")
    private String color;

    @Schema(description = "使用数量")
    private Integer useCount;
}
