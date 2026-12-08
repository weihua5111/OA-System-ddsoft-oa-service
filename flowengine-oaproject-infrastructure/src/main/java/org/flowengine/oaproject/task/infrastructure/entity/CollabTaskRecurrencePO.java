package org.flowengine.oaproject.task.infrastructure.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;
import org.flowengine.oaproject.task.domain.model.CollabTaskRecurrence;

/**
 * 周期任务持久化实体（collab_task_recurrence，B-P2-06）
 *
 * <p>freq：daily/weekly/monthly；rule_json 存扩展规则。
 *
 */
@Data
@TableName("collab_task_recurrence")
public class CollabTaskRecurrencePO implements CollabTaskRecurrence, Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 关联任务ID */
    private Long taskId;

    /** 周期维度 daily/weekly/monthly */
    private String freq;

    /** 间隔周期数（如每2周 interval_num=2,freq=weekly） */
    private Integer intervalNum;

    /** 周几 1-7 逗号分隔 */
    private String dayOfWeek;

    /** 每月几号 */
    private Integer dayOfMonth;

    /** 生效开始日期 */
    private LocalDate startDate;

    /** 生效结束日期（可空） */
    private LocalDate endDate;

    /** 扩展规则 JSON */
    private String ruleJson;

    /** 是否启用 1启用/0停用 */
    private Integer enabled;

    /** 最近一次生成实例的日期（生成引擎水位，P1-04） */
    private LocalDate lastGenDate;

    /** 创建人 */
    private Long createBy;

    /** 创建时间 */
    private LocalDateTime createTime;
}