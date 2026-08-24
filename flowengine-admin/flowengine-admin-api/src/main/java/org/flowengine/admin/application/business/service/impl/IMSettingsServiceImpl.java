package org.flowengine.admin.application.business.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.business.service.IMSettingsService;
import org.flowengine.admin.domain.model.business.entity.IMSettings;
import org.flowengine.admin.infrastructure.business.mapper.IMSettingsMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class IMSettingsServiceImpl implements IMSettingsService {
    private final IMSettingsMapper mapper;

    @Override
    public List<IMSettings> list() { return mapper.selectList(null); }
    @Override
    public List<IMSettings> listByConfigType(String configType) { return mapper.selectByConfigType(configType); }
    @Override
    public List<IMSettings> listEnabled() { return mapper.selectEnabled(); }
    @Override
    public IMSettings getById(Long id) { return mapper.selectById(id); }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean save(IMSettings entity) {
        if (entity.getId() != null) {
            log.info("更新IM设置, id={}", entity.getId());
            return mapper.updateById(entity) > 0;
        } else {
            log.info("新增IM设置, name={}", entity.getConfigName());
            return mapper.insert(entity) > 0;
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteById(Long id) { return mapper.deleteById(id) > 0; }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean enable(Long id) {
        IMSettings e = mapper.selectById(id);
        if (e == null) return false;
        e.setIsEnabled(IMSettings.ENABLED);
        return mapper.updateById(e) > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean disable(Long id) {
        IMSettings e = mapper.selectById(id);
        if (e == null) return false;
        e.setIsEnabled(IMSettings.DISABLED);
        return mapper.updateById(e) > 0;
    }
}
