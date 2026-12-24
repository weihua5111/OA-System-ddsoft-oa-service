package org.flowengine.system.service;

import org.flowengine.system.domain.D3DesktopSync;

import java.util.List;
import java.util.Map;

/** 桌面端与 Web 核心一致 能力端口。 */
public interface D3DesktopSyncActionPort {

    List<D3DesktopSync> query(String status, String bizKey);

    Map<String, Object> save(String bizKey, String payloadJson, String requestKey, boolean aiOriginated);

    Map<String, Object> act(Long id, String action, String payloadJson);
}
