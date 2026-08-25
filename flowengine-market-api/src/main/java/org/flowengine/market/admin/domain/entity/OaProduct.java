package org.flowengine.market.admin.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 产品实体
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@TableName("oa_product")
public class OaProduct implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键ID */
    @TableId(type = IdType.ASSIGN_ID)
    private String id;

    /** 公司名称 */
    private String companyName;

    /** 栏目名称 */
    private String columnName;

    /** 产品类型 */
    private String productType;

    /** 介绍图 */
    private String introduceImg;

    /** 产品名称 */
    private String productName;

    /** 子分类 */
    private String sonType;

    /** URL */
    private String url;

    /** 描述 */
    private String des;

    /** 版本介绍(JSON) */
    private String versionIntroduction;

    /** 版本差别介绍(JSON) */
    private String introductionVersionDifferences;

    /** 是否免登录: 0-否 1-是 */
    private String isLogin;

    /** 列表展示的版本 */
    private String version;

    /** 菜单ID */
    private String menuId;

    /** 类型 */
    private String type;

    /** 客服ID */
    private String customerServiceId;

    /** 客服名称 */
    private String customerServiceName;

    /** 状态: 0-下架 1-上架 */
    private Integer status;

    /** 分类ID */
    private String categoryId;

    /** 产品编码 */
    private String productCode;

    /** 规格/规格(JSON) */
    private String spec;

    /** 图片URL */
    private String imageUrl;

    /** 单位 */
    private String unit;

    /** 描述 */
    private String description;

    /** 原价 */
    private BigDecimal originalPrice;

    /** 现价/当前价格 */
    private BigDecimal currentPrice;

    /** 成本价 */
    private BigDecimal costPrice;

    /** 库存 */
    private Integer stock;

    /** 已售数量 */
    private Integer soldCount;

    /** 分类名称 */
    private String categoryName;

    /** 备注 */
    private String remarks;

    /** 排序 */
    private Integer sort;

    /** 创建者 */
    @TableField(fill = FieldFill.INSERT)
    private String createBy;

    /** 创建时间 */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /** 更新者 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private String updateBy;

    /** 更新时间 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    /** 删除标志: 0-正常 1-删除 */
    @TableLogic
    private Integer delFlag;

    // ==================== 兼容方法 ====================

    /** 兼容方法：设置单位 */
    public void setUnit(String unit) {
        this.unit = unit;
    }

    /** 兼容方法：设置描述 */
    public void setDescription(String description) {
        this.description = description;
    }

    /** 兼容方法：设置原价 */
    public void setOriginalPrice(BigDecimal originalPrice) {
        this.originalPrice = originalPrice;
    }

    /** 兼容方法：设置当前价格 */
    public void setCurrentPrice(BigDecimal currentPrice) {
        this.currentPrice = currentPrice;
    }

    /** 兼容方法：设置成本价 */
    public void setCostPrice(BigDecimal costPrice) {
        this.costPrice = costPrice;
    }

    /** 兼容方法：设置库存(int) */
    public void setStock(int stock) {
        this.stock = stock;
    }

    /** 兼容方法：设置已售数量(int) */
    public void setSoldCount(int soldCount) {
        this.soldCount = soldCount;
    }

    /** 兼容方法：设置分类名称 */
    public void setCategoryName(String categoryName) {
        this.categoryName = categoryName;
    }

    /** 兼容方法：获取分类ID (Long -> String) */
    public Long getCategoryIdAsLong() {
        if (this.categoryId == null) return null;
        try {
            return Long.parseLong(this.categoryId);
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
