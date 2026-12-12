package org.flowengine.workflow.domain.gateway;

import java.util.List;
import java.util.Map;

/**
 * Flowable 信号事件网关（domain 端口，wfapi1 M3 api 层瘦身）。
 *
 * <p><b>为什么存在</b>：{@code SignalEventController} 此前直接注入 infrastructure 模块的
 * {@code SignalEventService}，是 M3 workflow 的同域反向边来源之一。本接口把控制器
 * 实际调用到的 5 个引擎动作提升为 domain 端口，实现类只加 implements、实现体零改动
 * （cm1 幂等端口化同口径），Spring 注入的仍是同一 Bean 实例。
 *
 * <p><b>方法集取调用方实际用到的最小子集</b>：两参 {@code sendSignal} 重载控制器
 * 未调用，刻意不进端口。异常不吞：IllegalArgumentException 原文透传 /
 * RuntimeException 前缀文案由控制器承载。
 */
public interface SignalEventGateway {

    /** 发送信号事件（指定执行实例），返回发送结果（键集由引擎侧承载）。 */
    Map<String, Object> sendSignal(String signalName, String executionId, Map<String, Object> variables);

    /** 全局广播信号事件，返回发送结果（键集由引擎侧承载）。 */
    Map<String, Object> sendSignalGlobal(String signalName, Map<String, Object> variables);

    /** 查询所有信号订阅（按信号名模糊匹配，nameLike 可空）。 */
    List<Map<String, Object>> listSignalSubscriptions(String signalNameLike);

    /** 按流程实例查询该实例的信号订阅。 */
    List<Map<String, Object>> listSignalSubscriptionsByProcessInstance(String processInstanceId);

    /** 统计某信号订阅数。 */
    long countSignalSubscriptions(String signalName);
}