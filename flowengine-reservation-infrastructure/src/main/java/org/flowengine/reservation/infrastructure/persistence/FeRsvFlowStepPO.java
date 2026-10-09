package org.flowengine.reservation.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 20261009-chenweihua
 * FeRsvFlowStep 持久化对象（fe_rsv_flow_step）。
 * 规范 §5.3：表映射注解只允许出现在 infrastructure 侧 PO，领域实体保持零 MyBatis 依赖的纯 POJO。
 */
@Data
@Accessors(chain = true)
@TableName("fe_rsv_flow_step")
public class FeRsvFlowStepPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long templateId;

    private Integer stepNo;

    private String stepKey;

    private String enabled;

    private String autoSkip;

    private String executorType;

    private Integer timeoutMinutes;

    private Integer sort;

}
