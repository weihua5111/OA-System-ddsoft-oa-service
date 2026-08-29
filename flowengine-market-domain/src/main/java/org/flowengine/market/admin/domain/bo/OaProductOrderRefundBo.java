package org.flowengine.market.admin.domain.bo;

import lombok.Data;
import lombok.EqualsAndHashCode;
import org.flowengine.common.mybatis.core.page.PageQuery;

/**
 * 产品订单退款 BO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class OaProductOrderRefundBo extends PageQuery {

    /** 主键ID */
    private String id;

    /** 订单ID */
    private String orderId;

    /** 订单编号 */
    private String orderNo;

    /** 类型: 1-申请退款 2-同意退款 3-拒绝退款 */
    private Integer type;

    /** 备注 */
    private String illustrate;

    /** 附件名称 */
    private String fileName;

    /** 附件路径 */
    private String filePath;

    /** 退款金额 */
    private java.math.BigDecimal refundAmount;
}
