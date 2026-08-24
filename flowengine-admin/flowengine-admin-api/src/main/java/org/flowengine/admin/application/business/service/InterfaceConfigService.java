package org.flowengine.admin.application.business.service;

import org.flowengine.admin.domain.model.business.entity.InterfaceConfig;
import java.util.List;

/**
 * 接口/SQL配置服务接口
 */
public interface InterfaceConfigService {
    List<InterfaceConfig> list();
    List<InterfaceConfig> listByConfigType(String configType);
    List<InterfaceConfig> listEnabled();
    InterfaceConfig getById(Long id);
    boolean save(InterfaceConfig entity);
    boolean deleteById(Long id);
    boolean enable(Long id);
    boolean disable(Long id);
    boolean testConnection(Long id);
    boolean incrementUsage(Long id);
}
