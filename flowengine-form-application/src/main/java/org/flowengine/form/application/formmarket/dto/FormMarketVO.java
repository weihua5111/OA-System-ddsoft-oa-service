package org.flowengine.form.application.formmarket.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 20260730-陈伟华-表单市场 VO
 *
 * 对应前端 FormMarketVo。前端用到的字段全部在这里：
 *   id / formId / formName / description / coverImage / preview / introduce /
 *   formGroup / marketGroup / categoryId /
 *   marketStatus / reviewStatus /
 *   shelvesMarket / recommend / boutique / selected / useMost / justIn /
 *   price / isFree / pricingTime / canTry /
 *   industry / type / formVersion /
 *   viewCount / useCount / score / favoriteCount / isFavorited /
 *   createBy / createTime / updateTime / tenantId
 */
@Data
@Schema(description = "表单市场 VO")
public class FormMarketVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    // ============ 基础信息 ============

    @Schema(description = "市场记录 ID")
    private Long id;

    @Schema(description = "表单 ID（关联 form_design.form_id）")
    private String formId;

    @Schema(description = "表单名称")
    private String formName;

    @Schema(description = "表单简介（来自 form_design.description）")
    private String description;

    @Schema(description = "表单介绍（富文本，来自 form_design.introduce）")
    private String introduce;

    @Schema(description = "封面图 URL")
    private String coverImage;

    @Schema(description = "预览图 URL 列表（逗号分隔）")
    private String preview;

    // ============ 分类 ============

    @Schema(description = "表单内部分类 ID")
    private String formGroup;

    @Schema(description = "市场分类编码（recommend / boutique / selected / useMost / justIn）")
    private String marketGroup;

    @Schema(description = "市场分类 ID（关联 fe_form_category.id）")
    private String categoryId;

    // ============ 状态 ============

    @Schema(description = "市场状态: pending-待审核, published-已发布, unpublished-已下架")
    private String marketStatus;

    @Schema(description = "审核状态: pending-待审核, approved-已通过, rejected-已拒绝")
    private String reviewStatus;

    @Schema(description = "审核意见")
    private String reviewComment;

    @Schema(description = "审核人")
    private String reviewBy;

    @Schema(description = "审核时间")
    private LocalDateTime reviewTime;

    // ============ 市场属性（"上架市场"勾选项的字段） ============

    @Schema(description = "上架市场标记: 0=否 1=是")
    private String shelvesMarket;

    @Schema(description = "小编推荐标记: 0=否 1=是")
    private String recommend;

    @Schema(description = "精品表单标记: 0=否 1=是")
    private String boutique;

    @Schema(description = "行业精选标记: 0=否 1=是")
    private String selected;

    @Schema(description = "使用最多标记: 0=否 1=是")
    private String useMost;

    @Schema(description = "最新上架标记: 0=否 1=是")
    private String justIn;

    // ============ 定价 ============

    @Schema(description = "价格（元）")
    private BigDecimal price;

    @Schema(description = "是否免费（price == 0 或 NULL）")
    private Boolean isFree;

    @Schema(description = "定价时间: 0=永久 1=每年")
    private String pricingTime;

    @Schema(description = "试用天数")
    private Integer canTry;

    // ============ 扩展属性 ============

    @Schema(description = "行业")
    private String industry;

    @Schema(description = "类型/标签")
    private String type;

    @Schema(description = "表单版本号")
    private Integer formVersion;

    // ============ 统计 ============

    @Schema(description = "浏览次数")
    private Integer viewCount;

    @Schema(description = "使用次数")
    private Integer useCount;

    @Schema(description = "评分")
    private BigDecimal score;

    @Schema(description = "收藏数量")
    private Integer favoriteCount;

    @Schema(description = "当前用户是否已收藏（每次请求由 service 注入）")
    private Boolean isFavorited;

    // ============ 审计 ============

    @Schema(description = "创建人")
    private String createBy;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;

    @Schema(description = "更新时间")
    private LocalDateTime updateTime;

    @Schema(description = "租户 ID")
    private String tenantId;
}