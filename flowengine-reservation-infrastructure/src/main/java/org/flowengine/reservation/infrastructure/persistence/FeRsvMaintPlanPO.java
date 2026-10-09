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
 * FeRsvMaintPlan 持久化对象（fe_rsv_maint_plan）。
 * 规范 §5.3：表映射注解只允许出现在 infrastructure 侧 PO，领域实体保持零 MyBatis 依赖的纯 POJO。
 */
@Data
@Accessors(chain = true)
@TableName("fe_rsv_maint_plan")
public class FeRsvMaintPlanPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String code;

    private String name;

    private Long serviceId;

    private Long assetId;

    private String freq;

    @TableField(typeHandler = JsonbTypeHandler.class)
    private String weekDays;

    @TableField(typeHandler = JsonbTypeHandler.class)
    private String monthDays;

    private Integer generateAheadDays;

    private String assigneeRule;

    private Long assigneeUserId;

    private String skipIfExist;

    private LocalDateTime lastGenerateTime;

    private LocalDateTime nextGenerateTime;

    private String status;

    private String delFlag;

    private Long createBy;

    private LocalDateTime createTime;

    private Long updateBy;

    private LocalDateTime updateTime;

}
