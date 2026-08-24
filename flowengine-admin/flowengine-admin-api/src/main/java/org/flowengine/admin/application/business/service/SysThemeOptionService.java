package org.flowengine.admin.application.business.service;

import org.flowengine.admin.domain.model.business.entity.SysThemeOption;

public interface SysThemeOptionService {

    SysThemeOption findByUserId(Long userId);

    SysThemeOption getById(Long id);

    boolean save(SysThemeOption themeOption);

    boolean deleteById(Long id);

    boolean setDefault(Long themeId);
}
