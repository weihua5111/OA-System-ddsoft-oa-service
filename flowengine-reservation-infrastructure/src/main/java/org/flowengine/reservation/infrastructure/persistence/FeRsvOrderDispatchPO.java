package org.flowengine.reservation.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import org.flowengine.common.mybatis.handler.JsonbTypeHandler;
import lombok.Data;
import lombok.experimental.Accessors;
import java.time.LocalDateTime;

/**
 * 20261009-chenweihua
 * FeRsvOrderDispatch 持久化对象（fe_rsv_order_dispatch）。
 * 规范 §5.3：表映射注解只允许出现在 infrastructure 侧 PO，领域实体保持零 MyBatis 依赖的纯 POJO。
 */
@Data
@Accessors(chain = true)
@TableName("fe_rsv_order_dispatch")
public class FeRsvOrderDispatchPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long orderId;

    private Integer seq;

    private Long ruleId;

    private Long fromUserId;

    private String dispatchMode;

    private String strategy;

    private Long toResourceId;

    private Long toUserId;

    @TableField(typeHandler = JsonbTypeHandler.class)
    private String hitTrace;

    private String reason;

    private LocalDateTime dispatchTime;

    private String acceptStatus;

    private LocalDateTime acceptTime;

    private String rejectReason;

}
