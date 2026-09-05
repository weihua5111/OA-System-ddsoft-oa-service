package org.flowengine.workflow.domain.model.definition;

import lombok.Data;
import lombok.Builder;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

import java.time.LocalDateTime;

/**
 * 流程按钮配置领域模型
 * 
 * 开发时间：2026-09-05
 * 作者：chenweihua
 * 职责：表示流程中的按钮配置信息
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FlowButtonConfig {

    /** 主键 */
    private Long id;

    /** 按钮ID */
    private Long buttonId;

    /** 流程定义ID */
    private String definitionId;

    /** 步骤ID */
    private Long stepId;

    /** 流程ID */
    private String procId;

    /** 按钮类型 */
    private String buttonType;

    /** 按钮编码 */
    private String buttonCode;

    /** 按钮名称 */
    private String buttonName;

    /** 按钮图标 */
    private String buttonIcon;

    /** 按钮颜色 */
    private String buttonColor;

    /** 按钮动作 */
    private String buttonAction;

    /** 动作参数 */
    private String actionParams;

    /** 是否可见 */
    private Integer isVisible;

    /** 是否启用 */
    private Integer isEnabled;

    /** 排序 */
    private Integer sortOrder;

    /** 创建人 */
    private String createBy;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新人 */
    private String updateBy;

    /** 更新时间 */
    private LocalDateTime updateTime;

    /** 删除标志 */
    private Integer delFlag;

    /** 备注 */
    private String remark;

    /** 配置信息 */
    private String config;

    /** 是否可见 */
    public boolean isVisible() {
        return isVisible != null && isVisible == 1;
    }

    /** 是否启用 */
    public boolean isEnabled() {
        return isEnabled != null && isEnabled == 1;
    }

    /** 是否已删除 */
    public boolean isDeleted() {
        return delFlag != null && delFlag == 1;
    }
}