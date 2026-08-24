package org.flowengine.workflow.application.model.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 模型版本DTO
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@Schema(description = "模型版本")
public class ModelVersionDTO implements Serializable {

    @Schema(description = "版本ID")
    private Long id;

    @Schema(description = "版本号")
    private Integer version;

    @Schema(description = "版本名称")
    private String name;

    @Schema(description = "模型XML")
    private String xml;

    @Schema(description = "创建人")
    private Long createBy;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;
}
