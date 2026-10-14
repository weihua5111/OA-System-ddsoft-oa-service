package org.flowengine.workflow.domain.model.form;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 关联表单（MoreForm）领域模型（对应 fe_wf_more_form 表）
 * <p>
 * 用于记录流程实例关联的多个业务表单元数据。
 * 字段与 {@code MoreFormPO} 逐字同名同序，不做任何改名。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MoreForm {

    /** 主键ID */
    private Long id;

    /** 流程实例ID */
    private String instId;

    /** 流程定义ID（模型标识） */
    private String procId;

    /** 步骤定义Key */
    private String stepId;

    /** 业务表单ID */
    private Long formId;

    /** 业务表单版本号 */
    private Integer formVersion;

    /** 业务表单名称 */
    private String formName;

    /** 创建人ID */
    private Long createUserId;

    /** 创建人登录名 */
    private String createUserName;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新时间 */
    private LocalDateTime updateTime;

    /** 删除标志: 0-正常, 1-已删除 */
    private Integer delFlag;
}
