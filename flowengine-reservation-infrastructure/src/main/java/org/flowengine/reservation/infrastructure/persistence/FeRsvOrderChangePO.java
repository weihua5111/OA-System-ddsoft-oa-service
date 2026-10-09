package org.flowengine.reservation.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;
import java.time.LocalDateTime;

/**
 * 20261009-chenweihua
 * FeRsvOrderChange 持久化对象（fe_rsv_order_change）。
 * 规范 §5.3：表映射注解只允许出现在 infrastructure 侧 PO，领域实体保持零 MyBatis 依赖的纯 POJO。
 */
@Data
@Accessors(chain = true)
@TableName("fe_rsv_order_change")
public class FeRsvOrderChangePO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long orderId;

    private String changeType;

    private LocalDateTime oldStartTime;

    private LocalDateTime oldEndTime;

    private LocalDateTime newStartTime;

    private LocalDateTime newEndTime;

    private Long oldProviderId;

    private Long newProviderId;

    private String reason;

    private Long operatorId;

    private String operatorRole;

}
