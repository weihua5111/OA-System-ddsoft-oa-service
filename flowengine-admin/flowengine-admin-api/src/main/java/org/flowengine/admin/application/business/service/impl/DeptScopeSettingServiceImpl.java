package org.flowengine.admin.application.business.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.business.service.DeptScopeSettingService;
import org.flowengine.admin.domain.model.business.entity.DeptScopeSetting;
import org.flowengine.admin.infrastructure.business.mapper.DeptScopeSettingMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 部门配置服务实现
 *
 * @author 陈伟华
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DeptScopeSettingServiceImpl implements DeptScopeSettingService {

    private final DeptScopeSettingMapper mapper;

    @Override
    public List<DeptScopeSetting> listByScopeType(String scopeType) {
        LambdaQueryWrapper<DeptScopeSetting> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(DeptScopeSetting::getScopeType, scopeType)
               .orderByAsc(DeptScopeSetting::getSort)
               .orderByDesc(DeptScopeSetting::getCreateTime);
        return mapper.selectList(wrapper);
    }

    @Override
    public DeptScopeSetting getById(Long id) {
        return mapper.selectById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean save(DeptScopeSetting entity) {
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