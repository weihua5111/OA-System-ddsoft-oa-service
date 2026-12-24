package org.flowengine.system.service;

import org.flowengine.system.domain.D3FormDesign;

import java.util.List;
import java.util.Map;

/** 表单设计/应用/数据/字段生命周期 能力端口。 */
public interface D3FormDesignActionPort {

    List<D3FormDesign> query(String status, String bizKey);

    Map<String, Object> save(String bizKey, String payloadJson, String requestKey, boolean aiOriginated);

    Map<String, Object> act(Long id, String action, String payloadJson);
}
