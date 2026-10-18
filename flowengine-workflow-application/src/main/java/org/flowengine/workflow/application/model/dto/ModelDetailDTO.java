package org.flowengine.workflow.application.model.dto;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 模型详情DTO
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@Schema(description = "模型详情")
public class ModelDetailDTO implements Serializable {

    @Schema(description = "模型ID")
    private Long id;

    @Schema(description = "模型名称")
    private String name;

    @Schema(description = "模型Key")
    private String key;

    @Schema(description = "模型描述")
    private String description;

    /** 分类ID：序列化成字符串，避免 19 位雪花 ID 被 JS Number 截断（同 FlowModelDTO#categoryId） */
    @JsonSerialize(using = ToStringSerializer.class)
    @Schema(description = "分类ID（对应 fe_wf_category.id，bigint；JSON 中以字符串下发）")
    private Long categoryId;

    @Schema(description = "分类名称")
    private String categoryName;

    @Schema(description = "版本号")
    private Integer version;

    @Schema(description = "模型XML")
    private String xml;

    @Schema(description = "表单JSON")
    private String formJson;

    @Schema(description = "SVG缩略图")
    private String thumbnail;

    @Schema(description = "状态: 0-草稿, 1-已部署")
    private Integer status;

    @Schema(description = "创建者")
    private Long createBy;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;

    @Schema(description = "更新时间")
    private LocalDateTime updateTime;

    @Schema(description = "版本历史")
    private List<ModelVersionDTO> versions;
}
