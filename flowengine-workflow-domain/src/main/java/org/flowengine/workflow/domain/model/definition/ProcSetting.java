package org.flowengine.workflow.domain.model.definition;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 流程设置领域模型 - 对应 fe_wf_setting 表
 * <p>
 * 字段与 {@code ProcSettingPO} 逐字同名同序。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProcSetting {

    private Long id;

    /** 流程定义Key */
    private String procDefKey;

    /** 流程定义名称 */
    private String procDefName;

    /** 设置类型: timeout-超时设置, reminder-催办设置, copy-抄送设置, sign-会签设置 */
    private String settingType;

    /** 设置Key */
    private String settingKey;

    /** 设置值 */
    private String settingValue;

    /** 设置JSON */
    private String settingJson;

    /** 状态: 0-禁用, 1-启用 */
    private Integer status;

    /** 租户ID */
    private Long tenantId;

    /** 创建人 */
    private String createBy;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新人 */
    private String updateBy;

    /** 更新时间 */
    private LocalDateTime updateTime;

    /** 删除标志: 0-正常, 1-已删除 */
    private Integer delFlag;

    /** 备注 */
    private String remark;
}
