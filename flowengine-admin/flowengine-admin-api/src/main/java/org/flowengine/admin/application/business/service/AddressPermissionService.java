package org.flowengine.admin.application.business.service;

import org.flowengine.admin.domain.model.business.entity.AddressPermission;
import java.util.List;

/**
 * 通讯录权限服务接口
 */
public interface AddressPermissionService {
    List<AddressPermission> list();
    List<AddressPermission> listByConfigType(String configType);
    List<AddressPermission> listEnabled();
    AddressPermission getById(Long id);
    boolean save(AddressPermission entity);
    boolean deleteById(Long id);
    boolean enable(Long id);
    boolean disable(Long id);
}
