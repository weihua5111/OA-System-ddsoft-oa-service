package org.flowengine.workflow.application.workflow.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonSetter;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * 创建流程模型DTO
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "创建流程模型")
@JsonIgnoreProperties(ignoreUnknown = true)
public class ModelCreateDTO {
    @Schema(description = "模型Key")
    private String modelKey;

    @Schema(description = "模型名称")
    private String modelName;

    @Schema(description = "分类ID")
    private String categoryId;

    @Schema(description = "描述")
    private String description;

    @Schema(description = "模型编辑器JSON")
    private String modelEditorJson;

    @Schema(description = "表单JSON")
    private String formJson;

    @Schema(description = "表单类型")
    private String formType;

    // ========== 新增字段 - 业务信息 ==========

    @Schema(description = "业务简介")
    private String introduce;

    /**
     * 封面图 ossId（字符串）。前端上传成功后从 OSS 上传响应的 ossId 字段取值填入。
     */
    @Schema(description = "封面图 ossId")
    private String cover;

    /**
     * 预览图 ossId 列表（逗号分隔，如 "123,456,789"）。
     */
    @Schema(description = "预览图 ossId 列表（逗号分隔）")
    private String preview;

    /**
     * 图标 ossId（字符串）。
     */
    @Schema(description = "图标 ossId")
    private String createImage;

    @Schema(description = "定价")
    private BigDecimal pricing;

    @Schema(description = "定价时间: 0-永久, 1-每年")
    private String pricingTime;

    @Schema(description = "试用天数")
    private Integer canTry;

    @Schema(description = "外部使用: 0-否, 1-是")
    private Integer externalUse;

    // ========== 新增字段 - 分类标签 ==========

    @Schema(description = "市场分类")
    private String marketGroup;

    @Schema(description = "行业")
    private String industry;

    @Schema(description = "标签")
    private String type;

    // ========== 新增字段 - 市场配置 ==========

    @Schema(description = "上架市场")
    private String shelvesMarket;

    @Schema(description = "小编推荐")
    private String recommend;

    @Schema(description = "精品表单")
    private String boutique;

    @Schema(description = "行业精选")
    private String selectedMark;

    @Schema(description = "使用最多")
    private String useMost;

    @Schema(description = "最新上架")
    private String justIn;

    // ========== 新增字段 - 管理部门 ==========

    @Schema(description = "管理部门")
    private String dept;

    // 兼容前端字段名
    @JsonSetter("name")
    public void setName(String name) {
        this.modelName = name;
    }

    @JsonSetter("key")
    public void setKey(String key) {
        this.modelKey = key;
    }
}
