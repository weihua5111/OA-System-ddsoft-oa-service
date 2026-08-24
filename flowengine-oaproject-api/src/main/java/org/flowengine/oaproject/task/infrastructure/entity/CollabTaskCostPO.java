package org.flowengine.oaproject.task.infrastructure.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 成本台账持久化实体（collab_task_cost，B-P4-02）
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@TableName("collab_task_cost")
public class CollabTaskCostPO implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 关联任务ID */
    private Long taskId;

    /** 成本类型 labor/material/outsourcing/other */
    private String costType;

    /** 实际金额 */
    private BigDecimal amount;

    /** 预估金额 */
    private BigDecimal estAmount;

    /** 币种 */
    private String currency;

    /** 描述 */
    private String description;

    /** 发生日期 */
    private LocalDate costDate;

    private Long createBy;

    private LocalDateTime createTime;

    @TableLogic
    private Integer delFlag;
}