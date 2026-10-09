package org.flowengine.reservation.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * 20261009-chenweihua
 * FeRsvSlotException 持久化对象（fe_rsv_slot_exception）。
 * 规范 §5.3：表映射注解只允许出现在 infrastructure 侧 PO，领域实体保持零 MyBatis 依赖的纯 POJO。
 */
@Data
@Accessors(chain = true)
@TableName("fe_rsv_slot_exception")
public class FeRsvSlotExceptionPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long serviceId;

    private Long resourceId;

    private LocalDate exceptionDate;

    private String exceptionType;

    private LocalTime timeFrom;

    private LocalTime timeTo;

    private Integer capacity;

    private String reason;

    private String delFlag;

    private Long createBy;

    private LocalDateTime createTime;

    private Long updateBy;

    private LocalDateTime updateTime;

}
