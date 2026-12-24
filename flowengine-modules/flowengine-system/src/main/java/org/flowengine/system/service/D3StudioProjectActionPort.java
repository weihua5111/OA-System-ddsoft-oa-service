package org.flowengine.system.service;

import org.flowengine.system.domain.D3StudioProject;

import java.util.List;
import java.util.Map;

/** Studio 项目/页面/画布/组件/模板/素材 能力端口。 */
public interface D3StudioProjectActionPort {

    List<D3StudioProject> query(String status, String bizKey);

    Map<String, Object> save(String bizKey, String payloadJson, String requestKey, boolean aiOriginated);

    Map<String, Object> act(Long id, String action, String payloadJson);
}
