package org.flowengine.system.service;

import java.util.List;
import java.util.Map;

/** AI 治理台账（接入域登记 / FDE 场景台账）端口。20261226-chenweihua */
public interface AiGovernanceLedgerActionPort {

    List<Map<String, Object>> listRegistries(String stage, String keyword);

    Map<String, Object> createRegistry(Map<String, Object> body);

    Map<String, Object> updateRegistry(String domainCode, Map<String, Object> body);

    List<Map<String, Object>> listScenes(String domainCode, String stage, String keyword);

    Map<String, Object> createScene(Map<String, Object> body);

    Map<String, Object> updateScene(String sceneCode, Map<String, Object> body);
}
