package org.flowengine.admin.application.business.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.business.service.RoleScopeSettingService;
import org.flowengine.admin.domain.model.business.entity.RoleScopeSetting;
import org.flowengine.admin.infrastructure.business.mapper.RoleScopeSettingMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 角色配置服务实现
 *
 * @author 陈伟华
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RoleScopeSettingServiceImpl implements RoleScopeSettingService {

    private final RoleScopeSettingMapper mapper;

    @Override
    public List<RoleScopeSetting> listByScopeType(String scopeType) {
        LambdaQueryWrapper<RoleScopeSetting> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(RoleScopeSetting::getScopeType, scopeType)
               .orderByAsc(RoleScopeSetting::getSort)
               .orderByDesc(RoleScopeSetting::getCreateTime);
        return mapper.selectList(wrapper);
    }

    @Override
    public RoleScopeSetting getById(Long id) {
        return mapper.selectById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean save(RoleScopeSetting entity) {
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