package org.flowengine.form.application.formmarket.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 20260730-陈伟华-表单市场发布 DTO
 *
 * 用于：
 *   1) /formMarket/publish 手动发布入口
 *   2) FormDesignApplicationService.saveForm 钩子：保存 form_design 后，
 *      若 shelvesMarket='1'，自动 upsert 到 fe_form_market
 *
 * 字段命名尽量与 form_design 保持一致，方便复用。
 */
@Data
@Schema(description = "表单市场发布 DTO")
public class FormMarketPublishDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @NotBlank(message = "表单ID不能为空")
    @Schema(description = "表单ID（form_design.form_id）")
    private String formId;

    @Schema(description = "表单名称（来自 form_design.form_name）")
    private String formName;

    @Schema(description = "表单简介（来自 form_design.description）")
    private String description;

    @Schema(description = "表单介绍（富文本，来自 form_design.introduce）")
    private String introduce;

    @Schema(description = "封面图 URL")
    private String coverImage;

    @Schema(description = "预览图 URL 列表（逗号分隔）")
    private String preview;

    @Schema(description = "表单内部分类 ID")
    private String formGroup;

    @Schema(description = "市场分类编码")
    private String marketGroup;

    @Schema(description = "市场分类 ID（指向 fe_form_category.id）")
    private String categoryId;

    @Schema(description = "价格（元），0 或 NULL 表示免费")
    private BigDecimal price;

    @Schema(description = "定价时间: 0-永久 1-每年")
    private String pricingTime;

    @Schema(description = "试用天数")
    private Integer canTry;

    @Schema(description = "推荐标记: 0=否 1=是")
    private String recommend;

    @Schema(description = "精品标记: 0=否 1=是")
    private String boutique;

    @Schema(description = "精选标记: 0=否 1=是")
    private String selected;

    @Schema(description = "使用最多标记: 0=否 1=是")
    private String useMost;

    @Schema(description = "最新上架标记: 0=否 1=是")
    private String justIn;

    @Schema(description = "行业")
    private String industry;

    @Schema(description = "类型/标签")
    private String type;

    @Schema(description = "表单版本号")
    private Integer formVersion;

    @Schema(description = "创建人")
    private String createBy;

    @Schema(description = "租户 ID")
    private String tenantId;

    @Schema(description = "创建部门")
    private Long deptId;

    @Schema(description = "上架市场标记: 0=否 1=是")
    private String shelvesMarket;

    @Schema(description = "市场状态: pending-待审核, published-已发布, unpublished-已下架")
    private String marketStatus;

    @Schema(description = "审核状态: pending-待审核, approved-已通过, rejected-已拒绝")
    private String reviewStatus;
}