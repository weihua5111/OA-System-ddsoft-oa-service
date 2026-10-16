package org.flowengine.workflow.domain.model.definition;

import lombok.Data;
import lombok.Builder;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

import java.time.LocalDateTime;

/**
 * 定时提交规则领域模型
 * 对应 fe_wf_timing_submit_rule 表
 *
 * @author 陈伟华
 * @date 2026-09-04
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TimingSubmitRule {

    /** 主键ID（UUID） */
    private String id;

    /** 流程定义ID */
    private String definitionId;

    /** 流程定义版本号（定时提交配置按版本隔离，2026-10-16） */
    private Integer procVersion;

    /** 是否启用: 0-禁用, 1-启用 */
    private Integer enabled;

    /** 定时规则JSON */
    private String rulesJson;

    /** 步骤默认值JSON */
    private String stepDefaultsJson;

    /** 创建者 */
    private String createBy;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新者 */
    private String updateBy;

    /** 更新时间 */
    private LocalDateTime updateTime;

    /** 租户ID */
    private Long tenantId;

    /** 删除标志 */
    private Integer delFlag;
}
