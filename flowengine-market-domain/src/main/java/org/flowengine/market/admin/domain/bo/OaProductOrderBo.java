package org.flowengine.market.admin.domain.bo;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.flowengine.common.mybatis.core.page.PageQuery;

import java.math.BigDecimal;

/**
 * 产品订单 BO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class OaProductOrderBo extends PageQuery {

    /** 主键ID */
    private String id;

    /** 订单编号 */
    private String orderNo;

    /** 产品ID */
    private String productId;

    /** 产品名称 */
    private String productName;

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

    /** 数量 */
    @NotBlank(message = "数量不能为空")
    private Integer number;

    /** 金额 */
    private BigDecimal amountMoney;

    /** 备注 */
    private String remark;

    /** 状态: 0-待支付 1-已支付 2-已完成 3-已退款 4-已取消 */
    private Integer status;

    /** 支付类型: 0-微信 1-支付宝 2-线下 */
    private Integer payType;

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

    /** 创建者ID */
    private String createById;

    /** 开始时间 */
    private String startTime;

    /** 结束时间 */
    private String endTime;
}
