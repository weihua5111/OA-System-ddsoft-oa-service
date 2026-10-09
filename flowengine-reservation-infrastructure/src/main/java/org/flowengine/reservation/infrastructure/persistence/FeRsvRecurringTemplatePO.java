package org.flowengine.reservation.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import org.flowengine.common.mybatis.handler.JsonbTypeHandler;
import lombok.Data;
import lombok.experimental.Accessors;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 20261009-chenweihua
 * FeRsvRecurringTemplate 持久化对象（fe_rsv_recurring_template）。
 * 规范 §5.3：表映射注解只允许出现在 infrastructure 侧 PO，领域实体保持零 MyBatis 依赖的纯 POJO。
 */
@Data
@Accessors(chain = true)
@TableName("fe_rsv_recurring_template")
public class FeRsvRecurringTemplatePO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String name;

    private Long serviceId;

    private Long resourceId;

    private String freq;

    @TableField(typeHandler = JsonbTypeHandler.class)
    private String weekDays;

    @TableField(typeHandler = JsonbTypeHandler.class)
    private String monthDays;

    private Integer repeatCount;

    private LocalDateTime startDate;

    private LocalDateTime endDate;

    private Long baseSlotRuleId;

    private String applicantType;

    private Long applicantUserId;

    private Long externalId;

    private String skipConflict;

    private LocalDate lastGenerateDate;

    private String status;

    private String remark;

    private String delFlag;

    private Long createBy;

    private LocalDateTime createTime;

    private Long updateBy;

    private LocalDateTime updateTime;

}
