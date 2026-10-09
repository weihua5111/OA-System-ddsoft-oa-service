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
 * FeRsvWaiting 持久化对象（fe_rsv_waiting）。
 * 规范 §5.3：表映射注解只允许出现在 infrastructure 侧 PO，领域实体保持零 MyBatis 依赖的纯 POJO。
 */
@Data
@Accessors(chain = true)
@TableName("fe_rsv_waiting")
public class FeRsvWaitingPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long serviceId;

    private Long resourceId;

    private Long slotId;

    private Long userId;

    private Long deptId;

    private Integer seq;

    private String status;

    private LocalDateTime offerTime;

    private LocalDateTime offerExpireTime;

    private Integer notifyCount;

    private Long orderId;

    private String delFlag;

    private Long createBy;

    private LocalDateTime createTime;

    private Long updateBy;

    private LocalDateTime updateTime;

}
