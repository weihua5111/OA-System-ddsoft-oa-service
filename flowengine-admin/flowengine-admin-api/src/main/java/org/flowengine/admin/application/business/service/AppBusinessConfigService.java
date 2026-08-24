package org.flowengine.admin.application.business.service;

import org.flowengine.admin.domain.model.business.entity.*;
import java.util.List;

public interface AppBusinessConfigService {
    List<AppBusinessConfig> list();
    List<AppBusinessConfig> listByConfigType(String configType);
    List<AppBusinessConfig> listByParentId(Long parentId);
    AppBusinessConfig getById(Long id);
    boolean save(AppBusinessConfig entity);
    boolean deleteById(Long id);
    boolean enable(Long id);
    boolean disable(Long id);
}
