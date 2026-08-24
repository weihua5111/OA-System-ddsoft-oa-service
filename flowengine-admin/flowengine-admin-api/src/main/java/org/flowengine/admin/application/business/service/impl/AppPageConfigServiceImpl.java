package org.flowengine.admin.application.business.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.business.service.AppPageConfigService;
import org.flowengine.admin.domain.model.business.entity.AppPageConfig;
import org.flowengine.admin.infrastructure.business.mapper.AppPageConfigMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class AppPageConfigServiceImpl implements AppPageConfigService {
    private final AppPageConfigMapper mapper;

    @Override
    public List<AppPageConfig> list() { return mapper.selectList(null); }
    @Override
    public List<AppPageConfig> listByEffectPage(String effectPage) { return mapper.selectByEffectPage(effectPage); }
    @Override
    public List<AppPageConfig> listByConfigType(String configType) { return mapper.selectByConfigType(configType); }
    @Override
    public List<AppPageConfig> listEnabled() { return mapper.selectEnabled(); }
    @Override
    public AppPageConfig getById(Long id) { return mapper.selectById(id); }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean save(AppPageConfig entity) {
        if (entity.getId() != null) {
            log.info("更新APP页面配置, id={}", entity.getId());
            return mapper.updateById(entity) > 0;
        } else {
            log.info("新增APP页面配置, name={}", entity.getConfigName());
            return mapper.insert(entity) > 0;
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteById(Long id) { return mapper.deleteById(id) > 0; }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean enable(Long id) {
        AppPageConfig e = mapper.selectById(id);
        if (e == null) return false;
        e.setIsEnabled(AppPageConfig.ENABLED);
        return mapper.updateById(e) > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean disable(Long id) {
        AppPageConfig e = mapper.selectById(id);
        if (e == null) return false;
        e.setIsEnabled(AppPageConfig.DISABLED);
        return mapper.updateById(e) > 0;
    }
}
