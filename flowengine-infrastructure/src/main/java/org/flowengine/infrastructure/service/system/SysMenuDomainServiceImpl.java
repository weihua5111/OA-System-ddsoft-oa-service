package org.flowengine.infrastructure.service.system;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.system.service.ISysMenuService;
import org.flowengine.domain.service.ISysMenuDomainService;
import org.springframework.stereotype.Service;

import java.util.Set;

/**
 * 系统菜单领域服务实现
 *
 * @author 陈伟华
 * @date 2026-04-08
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SysMenuDomainServiceImpl implements ISysMenuDomainService {

    private final ISysMenuService menuService;

    @Override
    public Set<String> selectMenuPermsByUserId(Long userId) {
        return menuService.selectMenuPermsByUserId(userId);
    }
}