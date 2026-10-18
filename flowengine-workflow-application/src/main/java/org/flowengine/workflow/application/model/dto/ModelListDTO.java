package org.flowengine.workflow.application.model.dto;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 模型列表DTO
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@Schema(description = "模型列表")
public class ModelListDTO implements Serializable {

    @Schema(description = "模型ID")
    private Long id;

    @Schema(description = "模型名称")
    private String name;

    @Schema(description = "模型Key")
    private String key;

    @Schema(description = "模型描述")
    private String description;

    @Schema(description = "版本号")
    private Integer version;

    /** 分类ID：序列化成字符串，避免 19 位雪花 ID 被 JS Number 截断（同 FlowModelDTO#categoryId） */
    @JsonSerialize(using = ToStringSerializer.class)
    @Schema(description = "分类ID（对应 fe_wf_category.id，bigint；JSON 中以字符串下发）")
    private Long categoryId;

    @Schema(description = "分类名称")
    private String categoryName;

    @Schema(description = "模型XML")
    private String xml;

    @Schema(description = "缩略图")
    private String thumbnail;

    @Schema(description = "状态: 'draft'-草稿, 'published'-已部署")
    private String status;

    @Schema(description = "创建者")
    private Long createBy;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;

    @Schema(description = "更新时间")
    private LocalDateTime updateTime;
}
