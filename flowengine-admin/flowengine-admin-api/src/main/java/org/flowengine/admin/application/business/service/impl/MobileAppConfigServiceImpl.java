package org.flowengine.admin.application.business.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.business.service.MobileAppConfigService;
import org.flowengine.admin.domain.model.business.entity.MobileAppConfig;
import org.flowengine.admin.infrastructure.business.mapper.MobileAppConfigMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 移动端整体配置服务实现
 *
 * @author 陈伟华
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MobileAppConfigServiceImpl implements MobileAppConfigService {

    private final MobileAppConfigMapper mapper;

    @Override
    public MobileAppConfig get() {
        return mapper.selectSingleton();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean save(MobileAppConfig entity) {
        MobileAppConfig current = mapper.selectSingleton();
        if (current == null) {
            return mapper.insert(entity) > 0;
        }
        entity.setId(current.getId());
        return mapper.updateById(entity) > 0;
    }
}