package org.flowengine.system.service;

import java.util.List;
import java.util.Map;

/** 本体注册中心端口：严格 Schema 校验、SemVer 版本、影响分析。 */
public interface OntologyRegistryActionPort {
    Map<String, Object> register(String kind, String code, String version, Map<String, Object> payload);
    Map<String, Object> activate(String kind, String code, String version);
    List<Map<String, Object>> list(String kind, String code, String status);
    Map<String, Object> get(String kind, String code, String version);
    Map<String, Object> diff(String kind, String code, String fromVersion, String toVersion);
    Map<String, Object> impact(String kind, String code);
}