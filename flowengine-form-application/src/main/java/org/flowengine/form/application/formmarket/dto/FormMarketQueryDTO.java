package org.flowengine.form.application.formmarket.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 20260730-陈伟华-表单市场查询 DTO
 *
 * 支持：
 *   - 关键词搜索（keyword，模糊匹配 formName / description / formId）
 *   - 分类筛选（marketGroup = recommend/boutique/selected/...）
 *   - 市场属性筛选（recommend/boutique/selected/useMost/justIn）
 *   - 价格筛选（priceType = free/paid）
 *   - 排序（sortBy = latest/hot/score）
 *   - 行业 / 类型（industry / type）
 *   - 分页（pageNum / pageSize）
 */
@Data
@Schema(description = "表单市场查询 DTO")
public class FormMarketQueryDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "页码（从 1 开始）")
    private Long pageNum = 1L;

    @Schema(description = "每页数量")
    private Long pageSize = 12L;

    @Schema(description = "关键词（模糊搜索 formName / description）")
    private String keyword;

    // ============ 分类 ============

    @Schema(description = "市场分类编码（recommend / boutique / selected / useMost / justIn）")
    private String marketGroup;

    @Schema(description = "内部分类 ID（关联 form_design.form_group）")
    private String categoryId;

    // ============ 市场属性过滤 ============

    @Schema(description = "推荐标记: 1=仅推荐")
    private String recommend;

    @Schema(description = "精品标记: 1=仅精品")
    private String boutique;

    @Schema(description = "精选标记: 1=仅精选")
    private String selected;

    @Schema(description = "使用最多标记: 1=仅使用最多")
    private String useMost;

    @Schema(description = "最新上架标记: 1=仅最新")
    private String justIn;

    // ============ 价格 ============

    @Schema(description = "价格类型: free=免费 paid=付费 all=全部")
    private String priceType;

    @Schema(description = "最低价格（含）")
    private BigDecimal priceMin;

    @Schema(description = "最高价格（含）")
    private BigDecimal priceMax;

    // ============ 排序 ============

    @Schema(description = "排序字段: latest=最新 hot=热门 score=评分 useMost=使用最多（与 sortDirection 组合使用）")
    private String sortBy = "latest";

    @Schema(description = "排序方向: asc/desc")
    private String sortDirection = "desc";

    // ============ 扩展 ============

    @Schema(description = "行业")
    private String industry;

    @Schema(description = "类型/标签")
    private String type;

    @Schema(description = "上架市场标记: 1=仅已上架")
    private String shelvesMarket;

    @Schema(description = "租户 ID")
    private String tenantId;
}