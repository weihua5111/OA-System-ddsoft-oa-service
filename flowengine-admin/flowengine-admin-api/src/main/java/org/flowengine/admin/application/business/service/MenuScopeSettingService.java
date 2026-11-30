package org.flowengine.admin.application.business.service;

import org.flowengine.admin.domain.model.business.entity.MenuScopeSetting;

import java.util.List;

/**
 * 菜单配置服务
 *
 */
public interface MenuScopeSettingService {

    List<MenuScopeSetting> listByScopeType(String scopeType);

    MenuScopeSetting getById(Long id);

    boolean save(MenuScopeSetting entity);

    boolean deleteById(Long id);
}