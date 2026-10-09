package org.flowengine.reservation.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import org.flowengine.common.mybatis.handler.AesStringTypeHandler;
import lombok.Data;
import lombok.experimental.Accessors;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;

/**
 * 20261009-chenweihua
 * FeRsvPayChannel 持久化对象（fe_rsv_pay_channel）。
 * 规范 §5.3：表映射注解只允许出现在 infrastructure 侧 PO，领域实体保持零 MyBatis 依赖的纯 POJO。
 */
@Data
@Accessors(chain = true)
@TableName("fe_rsv_pay_channel")
public class FeRsvPayChannelPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String name;

    private String channel;

    @TableField(typeHandler = AesStringTypeHandler.class)
    private String merchantNo;

    @TableField(typeHandler = AesStringTypeHandler.class)
    private String appId;

    @TableField(typeHandler = AesStringTypeHandler.class)
    private String certPath;

    @TableField(typeHandler = AesStringTypeHandler.class)
    private String privateKeyPath;

    private String apiUrl;

    private String notifyUrl;

    private BigDecimal minAmount;

    private BigDecimal feeRate;

    private String settleAccount;

    private String refundSupport;

    private Integer priority;

    private String sandbox;

    private String enabled;

    private String remark;

    private String delFlag;

    private Long createBy;

    private LocalDateTime createTime;

    private Long updateBy;

    private LocalDateTime updateTime;

}
