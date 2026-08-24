package org.flowengine.workflow.application.workflow.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.flowengine.workflow.application.workflow.enums.StartMode;
import org.flowengine.workflow.application.workflow.enums.TriggerScene;

import java.util.Map;

/**
 * 流程启动后"第一个步骤"初始化的入参上下文。
 *
 * <p>封装最小化参数，避免 service 层直接依赖 ProcessInstanceCreateDTO / ExternalStartDTO 等
 * 具体业务 DTO，便于复用（手动发起、外部发起、定时任务均可调用）。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StartStepInitContext {

    /** 流程实例ID（必填） */
    private String instId;

    /** 流程定义ID（Flowable 形式：xxx:version:deployId），用于查 step_setting */
    private String procId;

    /** 流程定义 Key，用于按 modelId 兼容方式查 step_setting */
    private String procKey;

    /** 发起人 ID（必填，兜底 SYSTEM） */
    private String starterId;

    /** 启动模式：手动/外部，决定待办人来源 */
    private StartMode startMode;

    /** 触发场景（日志/埋点用） */
    private TriggerScene triggerScene;

    /** 流程变量（用于解析表单字段用户等场景） */
    private Map<String, Object> variables;

    /**
     * 业务版本号（20260729-版本化部署）：用于把 step_sign_user 锁到启动时的版本。
     * 即使后续部署了新版本，老实例的 step_sign_user 仍带旧 version，不会被新版本覆盖。
     */
    private Integer procVersion;

    /**
     * 流程定义 DB id（fe_wf_model.id，对应当前实例启动时的最新版本 fe_wf_model 行）。
     * 用于把 step_sign_user.model_id 锁到启动时的 model 行。
     */
    private String modelId;
}