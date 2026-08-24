package org.flowengine.workflow.application.permission.dto;

import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 步骤权限配置DTO
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
public class StepPermissionDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 流程定义ID
     */
    private String processDefId;

    /**
     * 步骤Key
     */
    private String stepKey;

    /**
     * 权限配置
     */
    private PermissionConfig config;
}
