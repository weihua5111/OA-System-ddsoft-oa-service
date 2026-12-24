package org.flowengine.system.service;

import java.util.Map;

/** 全局语义搜索端口：权限感知，传统菜单与 Agent 意图入口共用。 */
public interface SearchGovernanceActionPort {
    Map<String, Object> search(String query, String route, String source);
}