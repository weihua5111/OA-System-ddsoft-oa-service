package org.flowengine.workflow.domain.model.step;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 共享步骤配置领域模型（对应 fe_share_step_config 表）
 * <p>
 * 字段与 {@code ShareStepConfigPO} 逐字同名：这批字段直接经
 * {@code ShareStepController} 的 4 个查询接口以驼峰键返回给前端，
 * 改名即破坏 REST API 契约。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ShareStepConfig {

    /** 主键 */
    private Long id;

    /** 用户ID */
    private Long userId;

    /** 用户名称 */
    private String userName;

    /** 流程定义ID */
    private String procId;

    /** 流程名称 */
    private String procName;

    /** 步骤Key */
    private String stepKey;

    /** 步骤名称 */
    private String stepName;

    /** 步骤配置JSON */
    private String stepConfig;

    /** 共享类型: public=公开, private=私有, department=部门内 */
    private String shareType;

    /** 来源配置ID */
    private Long sourceConfigId;

    /** 删除标记 */
    private Integer delFlag;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新时间 */
    private LocalDateTime updateTime;
}
