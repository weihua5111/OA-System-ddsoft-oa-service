package org.flowengine.application.form.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Positive;

import java.io.Serializable;
import java.util.List;

/**
 * 20260328-陈伟华-表单分页查询DTO
 *
 * @author 陈伟华
 */
@Schema(description = "表单分页查询")
public class FormDesignQueryDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "表单名称")
    private String formName;

    @Schema(description = "表单分组")
    private String formGroup;

    @Schema(description = "描述")
    private String description;

    @Schema(description = "行业")
    private String industry;

    @Schema(description = "类型")
    private String type;

    @Schema(description = "上架市场")
    private String shelvesMarket;

    @Schema(description = "市场分组")
    private String marketGroup;

    @Schema(description = "定价")
    private String pricing;

    @Schema(description = "可试用")
    private String canTry;

    @Schema(description = "推荐")
    private String recommend;

    @Schema(description = "精品")
    private String boutique;

    @Schema(description = "排序字段")
    private String orderBy;

    @Positive(message = "页码必须为正数")
    @Schema(description = "页码")
    private Integer pageNo;

    @Positive(message = "每页条数必须为正数")
    @Schema(description = "每页条数")
    private Integer pageSize;

    @Schema(description = "市场ID")
    private Long marketId;

    @Schema(description = "表单ID列表")
    private List<Integer> formIds;

    /**
     * 限定创建人（用户ID）。为 null 表示不按创建人过滤。
     *
     * 这个字段由服务端根据登录身份自行填充，不从请求体接收，
     * 避免客户端伪造 userId 越权查看他人的表单。
     */
    @Schema(description = "创建人ID（服务端内部填充，外部传入无效）", accessMode = Schema.AccessMode.READ_ONLY)
    private String createBy;

    /**
     * 是否只查当前用户创建的表单。
     *
     * 非管理员在查询表单列表时置为 true，配合 createBy 形成「只看自己的」约束；
     * 管理员保持 false，可查看全部表单。
     */
    @Schema(description = "是否仅查询本人创建的表单", accessMode = Schema.AccessMode.READ_ONLY)
    private Boolean onlyMine;

    public FormDesignQueryDTO() {
        this.orderBy = "create_date desc";
        this.pageNo = 1;
        this.pageSize = 10;
    }

    public String getFormName() { return formName; }
    public void setFormName(String formName) { this.formName = formName; }

    public String getFormGroup() { return formGroup; }
    public void setFormGroup(String formGroup) { this.formGroup = formGroup; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getIndustry() { return industry; }
    public void setIndustry(String industry) { this.industry = industry; }

    public String getType() { return type; }
    public void setType(String type) { this.type = type; }

    public String getShelvesMarket() { return shelvesMarket; }
    public void setShelvesMarket(String shelvesMarket) { this.shelvesMarket = shelvesMarket; }

    public String getMarketGroup() { return marketGroup; }
    public void setMarketGroup(String marketGroup) { this.marketGroup = marketGroup; }

    public String getPricing() { return pricing; }
    public void setPricing(String pricing) { this.pricing = pricing; }

    public String getCanTry() { return canTry; }
    public void setCanTry(String canTry) { this.canTry = canTry; }

    public String getRecommend() { return recommend; }
    public void setRecommend(String recommend) { this.recommend = recommend; }

    public String getBoutique() { return boutique; }
    public void setBoutique(String boutique) { this.boutique = boutique; }

    public String getOrderBy() { return orderBy; }
    public void setOrderBy(String orderBy) { this.orderBy = orderBy; }

    public Integer getPageNo() { return pageNo; }
    public void setPageNo(Integer pageNo) {
        this.pageNo = (pageNo == null || pageNo < 1) ? 1 : pageNo;
    }

    public Integer getPageSize() { return pageSize; }
    public void setPageSize(Integer pageSize) {
        this.pageSize = (pageSize == null || pageSize < 1) ? 10 : pageSize;
    }

    public Long getMarketId() { return marketId; }
    public void setMarketId(Long marketId) { this.marketId = marketId; }

    public List<Integer> getFormIds() { return formIds; }
    public void setFormIds(List<Integer> formIds) { this.formIds = formIds; }

    public String getCreateBy() { return createBy; }
    public void setCreateBy(String createBy) { this.createBy = createBy; }

    public Boolean getOnlyMine() { return onlyMine; }
    public void setOnlyMine(Boolean onlyMine) { this.onlyMine = onlyMine; }
}
