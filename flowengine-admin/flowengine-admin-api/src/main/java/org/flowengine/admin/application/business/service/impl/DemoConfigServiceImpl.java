package org.flowengine.admin.application.business.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.business.service.DemoConfigService;
import org.flowengine.admin.domain.model.business.entity.DemoConfig;
import org.flowengine.admin.infrastructure.business.mapper.DemoConfigMapper;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 演示模式配置服务实现
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DemoConfigServiceImpl implements DemoConfigService {

    private final DemoConfigMapper demoConfigMapper;

    @Override
    @Cacheable(value = "demo:config", key = "'main'")
    public DemoConfig getConfig() {
        return demoConfigMapper.selectEnabled();
    }

    @Override
    public List<DemoConfig> list() {
        return demoConfigMapper.selectAll();
    }

    @Override
    public DemoConfig getById(Long id) {
        return demoConfigMapper.selectById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean save(DemoConfig entity) {
        if (entity.getId() != null) {
            return demoConfigMapper.updateById(entity) > 0;
        } else {
            return demoConfigMapper.insert(entity) > 0;
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteById(Long id) {
        return demoConfigMapper.deleteById(id) > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean enable(Long id) {
        DemoConfig config = new DemoConfig();
        config.setId(id);
        config.setEnabled("1");
        return demoConfigMapper.updateById(config) > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean disable(Long id) {
        DemoConfig config = new DemoConfig();
        config.setId(id);
        config.setEnabled("0");
        return demoConfigMapper.updateById(config) > 0;
    }

    @Override
    public boolean isEnabled() {
        DemoConfig config = demoConfigMapper.selectEnabled();
        return config != null && "1".equals(config.getEnabled());
    }
}
