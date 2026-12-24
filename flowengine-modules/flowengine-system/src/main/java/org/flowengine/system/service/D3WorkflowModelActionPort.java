package org.flowengine.system.service;

import org.flowengine.system.domain.SysD3WorkflowModel;

import java.util.List;
import java.util.Map;

/** D3-01-01 Workflow 模型/设计器/步骤/变量/权限 能力端口。 */
public interface D3WorkflowModelActionPort {

    List<SysD3WorkflowModel> query(String status, String modelKey);

    Map<String, Object> validate(String modelJson);

    Map<String, Object> save(String modelJson, String requestKey, boolean aiOriginated);

    Map<String, Object> publish(Long id, boolean aiOriginated);

    Map<String, Object> registry();

    Map<String, Object> render(Long id);
}
