package org.flowengine.admin.application.business.service;

import org.flowengine.admin.domain.model.business.entity.DeptScopeSetting;

import java.util.List;

/**
 * 部门配置服务
 *
 * @author 陈伟华
 */
public interface DeptScopeSettingService {

    List<DeptScopeSetting> listByScopeType(String scopeType);

    DeptScopeSetting getById(Long id);

    boolean save(DeptScopeSetting entity);

    boolean deleteById(Long id);
}