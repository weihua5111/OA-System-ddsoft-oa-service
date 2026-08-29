package org.flowengine.common.system.service;

import java.util.Set;

public interface ISysPermissionService {

    Set<String> selectMenuPermsByUserId(Long userId);

    Set<String> selectRolePermsByUserId(Long userId);

    boolean checkPerms(String perm);

    boolean checkRolePerms(String roleKey);
}
