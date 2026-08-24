package org.flowengine.admin.application.business.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.business.service.AddressPermissionService;
import org.flowengine.admin.domain.model.business.entity.AddressPermission;
import org.flowengine.admin.infrastructure.business.mapper.AddressPermissionMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;

/**
 * 通讯录权限服务实现
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AddressPermissionServiceImpl implements AddressPermissionService {
    private final AddressPermissionMapper addressPermissionMapper;

    @Override
    public List<AddressPermission> list() {
        return addressPermissionMapper.selectList(null);
    }

    @Override
    public List<AddressPermission> listByConfigType(String configType) {
        return addressPermissionMapper.selectByConfigType(configType);
    }

    @Override
    public List<AddressPermission> listEnabled() {
        return addressPermissionMapper.selectEnabled();
    }

    @Override
    public AddressPermission getById(Long id) {
        return addressPermissionMapper.selectById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean save(AddressPermission entity) {
        if (entity.getId() != null) {
            log.info("更新通讯录权限, id={}, configType={}", entity.getId(), entity.getConfigType());
            return addressPermissionMapper.updateById(entity) > 0;
        } else {
            log.info("新增通讯录权限, configType={}, name={}", entity.getConfigType(), entity.getConfigName());
            return addressPermissionMapper.insert(entity) > 0;
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteById(Long id) {
        log.info("删除通讯录权限, id={}", id);
        return addressPermissionMapper.deleteById(id) > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean enable(Long id) {
        AddressPermission entity = addressPermissionMapper.selectById(id);
        if (entity == null) return false;
        entity.setIsEnabled(AddressPermission.ENABLED);
        log.info("启用通讯录权限, id={}", id);
        return addressPermissionMapper.updateById(entity) > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean disable(Long id) {
        AddressPermission entity = addressPermissionMapper.selectById(id);
        if (entity == null) return false;
        entity.setIsEnabled(AddressPermission.DISABLED);
        log.info("禁用通讯录权限, id={}", id);
        return addressPermissionMapper.updateById(entity) > 0;
    }
}
