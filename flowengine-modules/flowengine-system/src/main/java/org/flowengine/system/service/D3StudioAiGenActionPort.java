package org.flowengine.system.service;

import org.flowengine.system.domain.D3StudioAiGen;

import java.util.List;
import java.util.Map;

/** Studio AI 生成/编辑/发布/代码导出 能力端口。 */
public interface D3StudioAiGenActionPort {

    List<D3StudioAiGen> query(String status, String bizKey);

    Map<String, Object> save(String bizKey, String payloadJson, String requestKey, boolean aiOriginated);

    Map<String, Object> act(Long id, String action, String payloadJson);
}
