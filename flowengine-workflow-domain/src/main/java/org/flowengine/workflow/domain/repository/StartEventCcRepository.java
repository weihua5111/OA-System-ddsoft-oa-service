package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.instance.StartEventCc;

import java.util.List;

/**
 * 流程开始事件抄送配置仓储接口（domain 端口）。
 *
 * <p>20261014-A0-2 第 6 批新增：把 EventCcApplicationService 对 infrastructure
 * StartEventCcMapper/StartEventCcPO 的依赖收敛为领域语义，出参统一用领域模型
 * {@link StartEventCc}。只放当前真正被调用的方法（绞杀者模式）。
 *
 * <p><b>为什么不与 {@link EndEventCcRepository} 合并成一个接口</b>：两者是两张表
 * （fe_wf_start_event_cc / fe_wf_end_event_cc），触发时机也不同（流程启动成功 vs 流程办结），
 * 混在一个接口里会让调用方误以为同源。拆分先例见
 * {@link FlowLedgerConfigRepository} 与 {@link FlowLedgerColumnRepository}。
 *
 * <p>删除可见性过滤（{@code del_flag = 0 OR del_flag IS NULL}）由 infrastructure 侧适配器决定，
 * 端口不再重复表达。
 *
 * @author chenweihua
 * @since JDK 25
 */
public interface StartEventCcRepository {

    /**
     * 根据流程定义ID查询开始事件抄送人列表（按 id 升序）。
     *
     * @param procId 流程定义ID
     * @return 抄送配置列表；未命中时返回空列表
     */
    List<StartEventCc> findByProcId(String procId);
}