package org.flowengine.market.admin.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 产品订单核销 VO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class OaProductOrderWriteOffVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键ID */
    private String id;

    /** 订单ID */
    private String orderId;

    /** 订单编号 */
    private String orderNo;

    /** 类型: 1-核销 2-反核销 */
    private Integer type;

    /** 类型名称 */
    private String typeName;

    /** 备注 */
    private String illustrate;

    /** 附件名称 */
    private String fileName;

    /** 附件路径 */
    private String filePath;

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
