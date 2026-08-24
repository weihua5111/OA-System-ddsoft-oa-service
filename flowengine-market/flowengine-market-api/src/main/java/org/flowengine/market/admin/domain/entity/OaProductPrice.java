package org.flowengine.market.admin.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 产品价格方案实体
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@TableName("oa_product_price")
public class OaProductPrice implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键ID */
    @TableId(type = IdType.ASSIGN_ID)
    private String id;

    /** 价格方案编号 */
    private String priceCode;

    /** 价格方案名称 */
    private String priceName;

    /** 选择的产品ID */
    private String productId;

    /** 产品价格类型 */
    private String productPriceType;

    /** 选择的产品名称 */
    private String productName;

    /** 选择的版本ID */
    private String versionId;

    /** 选择的版本名称 */
    private String versionName;

    /** 原价 */
    private BigDecimal originalPrice;

    /** 当前价格 */
    private BigDecimal price;

    /** 已售数量 */
    private Integer soldCount;

    /** 折扣率 */
    private BigDecimal discountRate;

    /** 有效开始时间 */
    private LocalDateTime startTime;

    /** 有效结束时间 */
    private LocalDateTime endTime;

    /** 用户星级开关: 0-关 1-开 */
    private String userStarRatingSwitch;

    /** 版本开关: 0-关 1-开 */
    private String versionSwitch;

    /** 规格内容(JSON) */
    private String content;

    /** 星级系数内容(JSON) */
    private String starRatingContent;

    /** 计价器名称 */
    private String name;

    /** URL */
    private String url;

    /** 是否免登录: 0-否 1-是 */
    private String isLogin;

    /** 状态: 0-上线 1-下线 */
    private Integer status;

    /** 多个文案URL */
    private String copyWritingUrl;

    /** 购物车文案开关: 0-关 1-开 */
    private Integer shoppingCartSwitch;

    /** 购物车文案 */
    private String shoppingCartWriting;

    /** 立即购买文案开关: 0-关 1-开 */
    private Integer buyNowSwitch;

    /** 立即购买文案 */
    private String buyNowWriting;

    /** 自定义按钮文案 */
    private String customButtonWriting;

    /** 自定义按钮开关: 0-关 1-开 */
    private Integer customButtonSwitch;

    /** 独立介绍图开关: 0-关 1-开 */
    private Integer indepenImageSwitch;

    /** 独立介绍图 */
    private String indepenImage;

    /** 促销信息 */
    private String promotionInformation;

    /** 商品简介 */
    private String description;

    /** 运营人员ID */
    private String operateUserId;

    /** 运营人员名称 */
    private String operateUserName;

    /** 核销人员ID */
    private String writeOffUserId;

    /** 核销人员名称 */
    private String writeOffUserName;

    /** 可退款天数 */
    private String refundableDays;

    /** 线下付款通知邮箱 */
    private String paymentNotificationEmail;

    /** 客服ID */
    private String customerServiceId;

    /** 客服名称 */
    private String customerServiceName;

    /** 菜单ID */
    private String menuId;

    /** 优惠价开关: 0-关 1-开 */
    private Integer preferentialPriceSwitch;

    /** 市场价开关: 0-关 1-开 */
    private Integer marketPriceSwitch;

    /** 优惠价文案 */
    private String preferentialPriceCopywriting;

    /** 市场价文案 */
    private String marketPriceCopywriting;

    /** 优惠价提示文案 */
    private String preferentialPricePromptCopywriting;

    /** 市场价提示文案 */
    private String marketPricePromptCopywriting;

    /** 备注 */
    private String remark;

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

    /** 获取当前价格（兼容） */
    public BigDecimal getCurrentPrice() {
        return this.price;
    }

    public void setCurrentPrice(BigDecimal currentPrice) {
        this.price = currentPrice;
    }

    /** 兼容 PriceDTO：获取 ID */
    public Long getId() {
        if (this.id == null) return null;
        try {
            return Long.parseLong(this.id);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** 兼容 PriceDTO：获取 productId */
    public Long getProductId() {
        if (this.productId == null) return null;
        try {
            return Long.parseLong(this.productId);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** 兼容方法：获取 stock */
    public Integer getStock() {
        return 0;
    }

    /** 兼容方法：获取 remarks */
    public String getRemarks() {
        return this.remark;
    }
}
