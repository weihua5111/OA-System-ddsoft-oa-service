package org.flowengine.system.service;

import org.flowengine.system.domain.SysD2AiProjection;

import java.util.List;
import java.util.Map;

/** D2-01-01 真双轨能力端口。 */
public interface D2WorkbenchActionPort {

    List<SysD2AiProjection> query(String status);

    Map<String, Object> save(String bizKey, String payloadJson, String requestKey);

    Map<String, Object> applyAiView(String viewMode, String cardsJson, String requestKey);

    /**
     * 将 AI 生成视图固定为传统卡片（workbench.layout.pin）：
     * viewMode 固定 CLASSIC，委派既有工作台保存链路并落 AI 侧投影与 WorkbenchAiViewPinned 事件。
     */
    Map<String, Object> pin(String cardsJson, String requestKey);
}
