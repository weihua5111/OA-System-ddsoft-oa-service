package org.flowengine.admin.application.business.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.business.service.LoginPageConfigService;
import org.flowengine.admin.domain.model.business.entity.LoginPageConfig;
import org.flowengine.admin.infrastructure.business.mapper.LoginPageConfigMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;

/**
 * 登录页配置服务实现
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class LoginPageConfigServiceImpl implements LoginPageConfigService {
    private final LoginPageConfigMapper loginPageConfigMapper;

    @Override
    public List<LoginPageConfig> list() {
        return loginPageConfigMapper.selectList(null);
    }

    @Override
    public List<LoginPageConfig> listByConfigType(String configType) {
        return loginPageConfigMapper.selectByConfigType(configType);
    }

    @Override
    public List<LoginPageConfig> listEnabled() {
        return loginPageConfigMapper.selectEnabled();
    }

    @Override
    public LoginPageConfig getById(Long id) {
        return loginPageConfigMapper.selectById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean save(LoginPageConfig entity) {
        if (entity.getId() != null) {
            log.info("更新登录页配置, id={}, configType={}", entity.getId(), entity.getConfigType());
            return loginPageConfigMapper.updateById(entity) > 0;
        } else {
            log.info("新增登录页配置, configType={}, name={}", entity.getConfigType(), entity.getConfigName());
            return loginPageConfigMapper.insert(entity) > 0;
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteById(Long id) {
        log.info("删除登录页配置, id={}", id);
        return loginPageConfigMapper.deleteById(id) > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean enable(Long id) {
        LoginPageConfig entity = loginPageConfigMapper.selectById(id);
        if (entity == null) return false;
        entity.setIsEnabled(LoginPageConfig.ENABLED);
        log.info("启用登录页配置, id={}", id);
        return loginPageConfigMapper.updateById(entity) > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean disable(Long id) {
        LoginPageConfig entity = loginPageConfigMapper.selectById(id);
        if (entity == null) return false;
        entity.setIsEnabled(LoginPageConfig.DISABLED);
        log.info("禁用登录页配置, id={}", id);
        return loginPageConfigMapper.updateById(entity) > 0;
    }
}
