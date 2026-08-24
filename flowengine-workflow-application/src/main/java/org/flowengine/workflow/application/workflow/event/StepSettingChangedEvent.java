package org.flowengine.workflow.application.workflow.event;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 步骤配置变更事件 —— 保存后由 {@code StepSettingCommandApplicationService} 推送。
 *
 * <p>【20260806-P1-fix #F2】用于解耦 application 与 api 模块的 SSE 推送逻辑：
 * <ul>
 *   <li>publish 端：{@code StepSettingCommandApplicationService.save(...)} → {@code publishEvent(new StepSettingChangedEvent(modelId, procVersion))}</li>
 *   <li>subscribe 端：{@code StepSettingChangeStreamController} 上的 {@code @EventListener} 方法接收并广播给 SSE 订阅者</li>
 * </ul>
 *
 * <p>事件在事务提交后发布（默认 Spring 行为），确保订阅者能看到已落库的数据。
 *
 * @author 陈伟华
 * @since 2026-08-06
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class StepSettingChangedEvent {

    /** 发生变更的流程模型 ID */
    private String modelId;

    /** 流程版本号 */
    private Integer procVersion;

    /**
     * 快捷构造。
     */
    public static StepSettingChangedEvent of(String modelId, Integer procVersion) {
        return new StepSettingChangedEvent(modelId, procVersion);
    }
}
