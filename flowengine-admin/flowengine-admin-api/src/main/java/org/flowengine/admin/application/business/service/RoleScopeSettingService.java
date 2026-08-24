package org.flowengine.admin.application.business.service;

import org.flowengine.admin.domain.model.business.entity.RoleScopeSetting;

import java.util.List;

/**
 * 角色配置服务
 *
 * @author 陈伟华
 */
public interface RoleScopeSettingService {

    List<RoleScopeSetting> listByScopeType(String scopeType);

    RoleScopeSetting getById(Long id);

    boolean save(RoleScopeSetting entity);

    boolean deleteById(Long id);
}