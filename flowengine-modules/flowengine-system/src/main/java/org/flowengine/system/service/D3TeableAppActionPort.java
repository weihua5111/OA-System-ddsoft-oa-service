package org.flowengine.system.service;

import org.flowengine.system.domain.D3TeableApp;

import java.util.List;
import java.util.Map;

/** Teable/低代码/超级业务/应用管理 能力端口。 */
public interface D3TeableAppActionPort {

    List<D3TeableApp> query(String status, String bizKey);

    Map<String, Object> save(String bizKey, String payloadJson, String requestKey, boolean aiOriginated);

    Map<String, Object> act(Long id, String action, String payloadJson);
}
