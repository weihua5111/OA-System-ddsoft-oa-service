package org.flowengine.market.admin.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 产品价格变更日志实体
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@TableName("oa_product_price_log")
public class OaProductPriceLog implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键ID */
    @TableId(type = IdType.ASSIGN_ID)
    private String id;

    /** 价格方案ID */
    private String priceId;

    /** 操作类型: 1-创建 2-更新 3-上线 4-下线 */
    private Integer operateType;

    /** 原价格 */
    private BigDecimal originalPrice;

    /** 新价格 */
    private BigDecimal newPrice;

    /** 变更原因 */
    private String changeReason;

    /** 操作人ID */
    private String operateUserId;

    /** 操作人姓名 */
    private String operateUserName;

    /** 操作时间 */
    private LocalDateTime operateTime;

    /** 创建时间 */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /** 更新时间 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}
