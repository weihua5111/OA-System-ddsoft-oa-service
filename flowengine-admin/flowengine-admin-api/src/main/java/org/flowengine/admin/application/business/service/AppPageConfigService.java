package org.flowengine.admin.application.business.service;

import org.flowengine.admin.domain.model.business.entity.*;
import java.util.List;

public interface AppPageConfigService {
    List<AppPageConfig> list();
    List<AppPageConfig> listByEffectPage(String effectPage);
    List<AppPageConfig> listByConfigType(String configType);
    List<AppPageConfig> listEnabled();
    AppPageConfig getById(Long id);
    boolean save(AppPageConfig entity);
    boolean deleteById(Long id);
    boolean enable(Long id);
    boolean disable(Long id);
}
