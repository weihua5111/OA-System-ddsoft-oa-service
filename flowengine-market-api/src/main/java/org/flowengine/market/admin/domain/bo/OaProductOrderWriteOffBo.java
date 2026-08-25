package org.flowengine.market.admin.domain.bo;

import lombok.Data;
import lombok.EqualsAndHashCode;
import org.flowengine.common.mybatis.core.page.PageQuery;

/**
 * 产品订单核销 BO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class OaProductOrderWriteOffBo extends PageQuery {

    /** 主键ID */
    private String id;

    /** 订单ID */
    private String orderId;

    /** 订单编号 */
    private String orderNo;

    /** 类型: 1-核销 2-反核销 */
    private Integer type;

    /** 备注 */
    private String illustrate;

    /** 附件名称 */
    private String fileName;

    /** 附件路径 */
    private String filePath;
}
