package org.flowengine.admin.application.business.service;

import org.flowengine.admin.domain.model.business.entity.*;
import java.util.List;

public interface FaAppConfigService {
    List<FaAppConfig> list();
    List<FaAppConfig> listByConfigType(String configType);
    List<FaAppConfig> listByEffectPage(String effectPage);
    List<FaAppConfig> listEnabled();
    FaAppConfig getById(Long id);
    boolean save(FaAppConfig entity);
    boolean deleteById(Long id);
    boolean enable(Long id);
    boolean disable(Long id);
}
