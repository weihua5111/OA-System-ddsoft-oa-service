package org.flowengine.common.core.service;

import java.util.List;

/**
 * Role service interface
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface RoleService {
    List selectRoleList(Object role);
    List selectRoleAll();
}
