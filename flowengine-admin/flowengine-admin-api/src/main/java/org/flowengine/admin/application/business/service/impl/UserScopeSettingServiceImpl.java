package org.flowengine.admin.application.business.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.business.service.UserScopeSettingService;
import org.flowengine.admin.domain.model.business.entity.UserScopeSetting;
import org.flowengine.admin.infrastructure.business.mapper.UserScopeSettingMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 用户配置服务实现
 *
 * @author 陈伟华
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UserScopeSettingServiceImpl implements UserScopeSettingService {

    private final UserScopeSettingMapper mapper;

    @Override
    public List<UserScopeSetting> listByScopeType(String scopeType) {
        LambdaQueryWrapper<UserScopeSetting> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(UserScopeSetting::getScopeType, scopeType)
               .orderByAsc(UserScopeSetting::getSort)
               .orderByDesc(UserScopeSetting::getCreateTime);
        return mapper.selectList(wrapper);
    }

    @Override
    public UserScopeSetting getById(Long id) {
        return mapper.selectById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean save(UserScopeSetting entity) {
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