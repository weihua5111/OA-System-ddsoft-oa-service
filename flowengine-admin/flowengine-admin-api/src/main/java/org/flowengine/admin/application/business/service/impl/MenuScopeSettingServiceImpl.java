package org.flowengine.admin.application.business.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.business.service.MenuScopeSettingService;
import org.flowengine.admin.domain.model.business.entity.MenuScopeSetting;
import org.flowengine.admin.infrastructure.business.mapper.MenuScopeSettingMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 菜单配置服务实现
 *
 * @author 陈伟华
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MenuScopeSettingServiceImpl implements MenuScopeSettingService {

    private final MenuScopeSettingMapper mapper;

    @Override
    public List<MenuScopeSetting> listByScopeType(String scopeType) {
        LambdaQueryWrapper<MenuScopeSetting> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(MenuScopeSetting::getScopeType, scopeType)
               .orderByAsc(MenuScopeSetting::getSort)
               .orderByDesc(MenuScopeSetting::getCreateTime);
        return mapper.selectList(wrapper);
    }

    @Override
    public MenuScopeSetting getById(Long id) {
        return mapper.selectById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean save(MenuScopeSetting entity) {
        if (entity.getId() == null) {
            return mapper.insert(entity) > 0;
        }
        return mapper.updateById(entity) > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteById(Long id) {
        return mapper.deleteById(id) > 0;
    }
}