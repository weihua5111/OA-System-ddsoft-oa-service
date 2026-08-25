package org.flowengine.market.admin.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 产品订单实体
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@TableName("oa_product_order")
public class OaProductOrder implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键ID */
    @TableId(type = IdType.ASSIGN_ID)
    private String id;

    /** 订单编号 */
    private String orderNo;

    /** 产品ID */
    private String productId;

    /** 产品名称 */
    private String productName;

    /** 产品图片 */
    private String productImage;

    /** 价格方案ID */
    private String priceId;

    /** 价格方案名称 */
    private String priceName;

    /** 规格IDs */
    private String specifications;

    /** 规格内容 */
    private String specificationsContent;

    /** 支付单号 */
    private String payOrder;

    /** 微信临时订单号 */
    private String wxTemporaryOrder;

    /** 支付宝临时订单号 */
    private String zfbTemporaryOrder;

    /** 数量 */
    private Integer number;

    /** 单价 */
    private BigDecimal unitPrice;

    /** 总金额 */
    private BigDecimal totalAmount;

    /** 折扣金额 */
    private BigDecimal discountAmount;

    /** 支付金额 */
    private BigDecimal payAmount;

    /** 金额 */
    private BigDecimal amountMoney;

    /** 备注 */
    private String remark;

    /** 订单状态: 0-待支付 1-已支付 2-已完成 3-已退款 4-已取消 */
    private Integer status;

    /** 支付状态: 0-未支付 1-已支付 2-已退款 3-部分退款 */
    private Integer payStatus;

    /** 支付类型: 0-微信 1-支付宝 2-线下 */
    private Integer payType;

    /** 支付方式: 0-微信 1-支付宝 2-线下 3-银行卡 4-余额 5-线下转账 */
    private Integer payMethod;

    /** 支付时间 */
    private LocalDateTime payTime;

    /** 版本ID */
    private String versionId;

    /** 版本名称 */
    private String versionName;

    /** 申请退款说明 */
    private String illustrate;

    /** 附件路径 */
    private String filePath;

    /** 是否直接购买: 0-是 1-否(购物车) */
    private Integer directPurchase;

    /** 分类ID */
    private String categoryId;

    /** 买家ID */
    private String buyerId;

    /** 买家名称 */
    private String buyerName;

    /** 买家电话 */
    private String buyerPhone;

    /** 买家地址 */
    private String buyerAddress;

    /** 核销码 */
    private String verifyCode;

    /** 核销时间 */
    private LocalDateTime writeoffTime;

    /** 核销人 */
    private String writeoffBy;

    /** 来源 */
    private String source;

    /** 订单类型 */
    private String orderType;

    /** 创建者 */
    @TableField(fill = FieldFill.INSERT)
    private String createBy;

    /** 创建人ID */
    private String createById;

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

    // ==================== 兼容旧方法 ====================

    /** 兼容旧方法：获取数量 */
    public Integer getQuantity() {
        return this.number;
    }

    public void setQuantity(Integer quantity) {
        this.number = quantity;
    }

    /** 兼容旧方法：获取来源（Integer） */
    public Integer getSource() {
        if (this.source == null) return null;
        try {
            return Integer.parseInt(this.source);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** 兼容旧方法：设置来源 */
    public void setSource(Integer source) {
        this.source = source != null ? String.valueOf(source) : null;
    }

    /** 兼容旧方法：获取订单类型（Integer） */
    public Integer getOrderType() {
        if (this.orderType == null) return null;
        try {
            return Integer.parseInt(this.orderType);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** 兼容旧方法：设置订单类型 */
    public void setOrderType(Integer orderType) {
        this.orderType = orderType != null ? String.valueOf(orderType) : null;
    }
}
