package org.flowengine.workflow.application.definition.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;

/**
 * 编号配置DTO
 */
@Data
@Schema(name = "SerialNumberDTO", description = "编号配置DTO")
public class SerialNumberDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "配置ID")
    private Long id;

    @Schema(description = "流程定义ID")
    private String definitionId;

    @Schema(description = "编号前缀")
    private String prefix;

    @Schema(description = "编号格式: DATE-日期, SEQ-序列, CUSTOM-自定义")
    private String formatType;

    @Schema(description = "序列号长度")
    private Integer sequenceLength;

    @Schema(description = "当前序列值")
    private Long currentSequence;

    @Schema(description = "编号模板")
    private String numberTemplate;

    @Schema(description = "创建时间")
    private String createTime;

    @Schema(description = "更新时间")
    private String updateTime;
}
