package org.flowengine.workflow.application.workflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;
import java.util.Map;

/**
 * 外部启动流程DTO
 */
@Data
@Schema(description = "外部启动流程")
public class ExternalStartDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 流程ID */
    @Schema(description = "流程ID")
    private String procId;

    /** 流程实例ID */
    @Schema(description = "流程实例ID")
    private String instId;

    /** 业务数据JSON */
    @Schema(description = "业务数据JSON")
    private String businessData;

    /** 表单数据JSON */
    @Schema(description = "表单数据JSON")
    private String formData;

    /** 启动人登录名 */
    @Schema(description = "启动人登录名")
    private String loginName;

    /** 业务键 */
    @Schema(description = "业务键")
    private String businessKey;

    /** 业务类型 */
    @Schema(description = "业务类型")
    private String businessType;

    /** 标题 */
    @Schema(description = "标题")
    private String title;

    /** API密钥 */
    @Schema(description = "API密钥")
    private String apiKey;

    /** 流程变量 */
    @Schema(description = "流程变量")
    private Map<String, Object> variables;
}
