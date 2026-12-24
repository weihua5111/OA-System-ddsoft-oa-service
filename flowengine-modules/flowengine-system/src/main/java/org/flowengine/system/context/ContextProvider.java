package org.flowengine.system.context;

import java.util.Map;

/** ContextProvider SPI：按 ObjectType 提供最小权限字段集。 */
public interface ContextProvider {
    String objectType();
    Map<String, Object> load(String objectType, Long objectId, String tenantId);
}