package org.flowengine.market.admin.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 产品订单退款 VO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class OaProductOrderRefundVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键ID */
    private String id;

    /** 订单ID */
    private String orderId;

    /** 订单编号 */
    private String orderNo;

    /** 类型: 1-申请退款 2-同意退款 3-拒绝退款 */
    private Integer type;

    /** 类型名称 */
    private String typeName;

    /** 备注 */
    private String illustrate;

    /** 附件名称 */
    private String fileName;

    /** 附件路径 */
    private String filePath;

    /** 退款金额 */
    private BigDecimal refundAmount;

    /** 创建者 */
    private String createBy;

    /** 创建人ID */
    private String createById;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新者 */
    private String updateBy;

    /** 更新时间 */
    private LocalDateTime updateTime;
}
