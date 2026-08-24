package org.flowengine.admin.application.business.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.business.service.AppBusinessConfigService;
import org.flowengine.admin.domain.model.business.entity.AppBusinessConfig;
import org.flowengine.admin.infrastructure.business.mapper.AppBusinessConfigMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class AppBusinessConfigServiceImpl implements AppBusinessConfigService {
    private final AppBusinessConfigMapper mapper;

    @Override
    public List<AppBusinessConfig> list() { return mapper.selectList(null); }
    @Override
    public List<AppBusinessConfig> listByConfigType(String configType) { return mapper.selectByConfigType(configType); }
    @Override
    public List<AppBusinessConfig> listByParentId(Long parentId) { return mapper.selectByParentId(parentId); }
    @Override
    public AppBusinessConfig getById(Long id) { return mapper.selectById(id); }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean save(AppBusinessConfig entity) {
        if (entity.getId() != null) {
            log.info("更新应用业务配置, id={}", entity.getId());
            return mapper.updateById(entity) > 0;
        } else {
            log.info("新增应用业务配置, name={}", entity.getConfigName());
            return mapper.insert(entity) > 0;
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteById(Long id) { return mapper.deleteById(id) > 0; }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean enable(Long id) {
        AppBusinessConfig e = mapper.selectById(id);
        if (e == null) return false;
        e.setIsShow(AppBusinessConfig.ENABLED);
        return mapper.updateById(e) > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean disable(Long id) {
        AppBusinessConfig e = mapper.selectById(id);
        if (e == null) return false;
        e.setIsShow(AppBusinessConfig.DISABLED);
        return mapper.updateById(e) > 0;
    }
}
