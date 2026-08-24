package org.flowengine.admin.application.business.service;

import org.flowengine.admin.domain.model.business.entity.*;
import java.util.List;

public interface IMSettingsService {
    List<IMSettings> list();
    List<IMSettings> listByConfigType(String configType);
    List<IMSettings> listEnabled();
    IMSettings getById(Long id);
    boolean save(IMSettings entity);
    boolean deleteById(Long id);
    boolean enable(Long id);
    boolean disable(Long id);
}
