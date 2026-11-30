package org.flowengine.domain.service;

import java.util.Set;

/**
 * 菜单领域服务接口
 *
 */
public interface ISysMenuDomainService {

    /**
     * 根据用户ID查询菜单权限标识列表
     */
    Set<String> selectMenuPermsByUserId(Long userId);
}
