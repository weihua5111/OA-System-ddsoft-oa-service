package org.flowengine.workflow.infrastructure.workflow.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 定时提交规则配置实体
 * 用于存储流程模型的定时提交规则配置，支持多条定时规则和步骤默认值
 *
 * @author 陈伟华
 * @since 2026-07-14
 */
@Data
@TableName("fe_wf_timing_submit_rule")
public class TimingSubmitRulePO {

    /**
     * 主键ID(UUID)
     */
    @TableId(type = IdType.ASSIGN_UUID)
    private String id;

    /**
     * 流程定义ID(fe_wf_process_definition.definition_id)
     */
    @TableField("definition_id")
    private String definitionId;

    /**
     * 流程定义版本号
     * 2026-10-16 新增：定时提交配置按版本隔离，编辑 V1 不再影响 V2..Vn
     */
    @TableField("proc_version")
    private Integer procVersion;

    /**
     * 是否启用: 0-禁用, 1-启用
     */
    @TableField("enabled")
    private Integer enabled;

    /**
     * 定时规则JSON数组
     * 每条规则包含: timingType/hour/minute/weekDays/monthDays/months/yearlyDays/weekNumbers/monthlyWeekDays
     */
    @TableField("rules_json")
    private String rulesJson;

    /**
     * 步骤字段默认值JSON数组
     * 每项包含: stepKey/stepName/fields
     */
    @TableField("step_defaults_json")
    private String stepDefaultsJson;

    /**
     * 创建者
     */
    @TableField("create_by")
    private String createBy;

    /**
     * 创建时间
     */
    @TableField("create_time")
    private LocalDateTime createTime;

    /**
     * 更新者
     */
    @TableField("update_by")
    private String updateBy;

    /**
     * 更新时间
     */
    @TableField("update_time")
    private LocalDateTime updateTime;

    /**
     * 租户ID
     */
    @TableField("tenant_id")
    private Long tenantId;

    /**
     * 删除标志: 0-未删除, 1-已删除
     */
    @TableField("del_flag")
    private Integer delFlag;
}
