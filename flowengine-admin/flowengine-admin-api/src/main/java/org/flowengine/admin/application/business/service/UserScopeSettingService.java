package org.flowengine.admin.application.business.service;

import org.flowengine.admin.domain.model.business.entity.UserScopeSetting;

import java.util.List;

/**
 * 用户配置服务
 *
 * @author 陈伟华
 */
public interface UserScopeSettingService {

    List<UserScopeSetting> listByScopeType(String scopeType);

    UserScopeSetting getById(Long id);

    boolean save(UserScopeSetting entity);

    boolean deleteById(Long id);
}