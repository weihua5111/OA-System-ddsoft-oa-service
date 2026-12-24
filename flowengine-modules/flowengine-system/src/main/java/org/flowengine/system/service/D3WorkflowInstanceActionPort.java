package org.flowengine.system.service;

import org.flowengine.system.domain.SysD3WorkflowInstance;

import java.util.List;
import java.util.Map;

/** D3-01-02 Workflow 实例/审批/待办/撤回/转办/打印 能力端口。 */
public interface D3WorkflowInstanceActionPort {

    Map<String, Object> start(Map<String, Object> spec, String requestKey);

    List<SysD3WorkflowInstance> query(String status, String modelKey);

    List<SysD3WorkflowInstance> todo();

    Map<String, Object> approve(Long id, String comment);

    Map<String, Object> reject(Long id, String comment);

    Map<String, Object> transfer(Long id, Long toUserId);

    Map<String, Object> withdraw(Long id);

    Map<String, Object> urge(Long id);

    Map<String, Object> flowChart(Long id);

    Map<String, Object> print(Long id);
}
