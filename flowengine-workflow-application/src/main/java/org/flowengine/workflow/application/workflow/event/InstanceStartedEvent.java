package org.flowengine.workflow.application.workflow.event;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.Set;

/**
 * 流程实例启动成功事件。
 *
 * <p>20260724-新增：三层防御 L3 副作用层异步化 —— 当 {@code fe_wf_inst_info} +
 * {@code fe_wf_inst_step} + {@code fe_wf_step_sign_user} 三张业务表在一个主事务里 commit
 * 成功后，发布该事件。监听器 {@link InstanceStartedEventListener} 在
 * {@code AFTER_COMMIT} 阶段消费，处理通知 / 抄送 / WebSocket 推送等非核心副作用。
 *
 * <p>为什么用事件而不是直接调用：
 * <ul>
 *   <li>通知 / 抄送 / WebSocket 是外部 I/O，可能失败（消息中心不可用、WebSocket 断连），不能放在主事务里；</li>
 *   <li>事件 + AFTER_COMMIT 监听器保证"主事务先 commit，副作用后异步执行"，即使副作用失败也不影响已启动的流程实例；</li>
 *   <li>如需重试，监听器内部加 Spring Retry 即可，不影响主链路。</li>
 * </ul>
 *
 * @author 陈伟华
 * @since 2026-07-24
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InstanceStartedEvent {

    /** 流程实例 ID（即 fe_wf_inst_info.inst_id） */
    private String instId;

    /** 流程定义 ID（proc_info.proc_id） */
    private String procId;

    /** 流程定义 Key（proc_info.proc_key） */
    private String procKey;

    /** 流程发起人 */
    private String starterId;

    /** 第一个步骤的步骤 ID（BPMN 节点 ID） */
    private String firstStepId;

    /** 第一个步骤的步骤名称 */
    private String firstStepName;

    /** 第一个步骤的运行时 taskId（Flowable taskId；BPMN 解析时为虚拟 ID） */
    private String firstTaskId;

    /** 第一个步骤的待办人（主办人 + 经办人，去重） */
    private Set<String> assigneeUsers;

    /** 事件发布时间 */
    private LocalDateTime emittedAt;
}
