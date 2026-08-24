package org.flowengine.workflow.application.workflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 草稿保存回调DTO
 * 用于接收前端草稿保存后的回调数据
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Schema(description = "草稿保存回调DTO")
@Data
public class SaveDraftCallbackDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 流程定义ID
     */
    @Schema(description = "流程定义ID")
    private String procId;

    /**
     * 流程定义Key
     */
    @Schema(description = "流程定义Key")
    private String procKey;

    /**
     * 流程实例ID（草稿发起后生成）
     */
    @Schema(description = "流程实例ID")
    private String instId;

    /**
     * 发起人ID
     */
    @Schema(description = "发起人ID")
    private String userId;

    /**
     * 发起人名称
     */
    @Schema(description = "发起人名称")
    private String userName;

    /**
     * 流程标题/名称
     */
    @Schema(description = "流程标题/名称")
    private String title;

    /**
     * 草稿数据（JSON格式）
     */
    @Schema(description = "草稿数据（JSON格式）")
    private String draftData;

    /**
     * 紧急程度: general-普通, urgent-紧急, very_urgent-非常紧急
     */
    @Schema(description = "紧急程度: general-普通, urgent-紧急, very_urgent-非常紧急")
    private String urgency;

    /**
     * 业务主键
     */
    @Schema(description = "业务主键")
    private String businessKey;

    /**
     * 业务类型
     */
    @Schema(description = "业务类型")
    private String businessType;

    /**
     * 部门ID
     */
    @Schema(description = "部门ID")
    private String deptId;

    /**
     * 保存时间
     */
    @Schema(description = "保存时间")
    private LocalDateTime saveTime;

    /**
     * 是否自动保存（true=自动保存，false=手动保存）
     */
    @Schema(description = "是否自动保存")
    private Boolean autoSave;
}
