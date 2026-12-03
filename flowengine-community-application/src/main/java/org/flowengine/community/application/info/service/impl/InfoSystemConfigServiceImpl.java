package org.flowengine.community.application.info.service.impl;

import lombok.RequiredArgsConstructor;
import org.flowengine.community.application.info.service.InfoSystemConfigService;
import org.flowengine.community.domain.repository.info.InfoSystemConfigRepository;
import org.springframework.stereotype.Service;

import java.util.Map;

/**
 * 信息系统配置 Service 实现。
 *
 * <p>仅编排 domain 端口，不直接依赖 infrastructure 的 Mapper / PO。</p>
 */
@Service
@RequiredArgsConstructor
public class InfoSystemConfigServiceImpl implements InfoSystemConfigService {

    private final InfoSystemConfigRepository configRepository;

    @Override
    public Map<String, String> getAllConfig() {
        return configRepository.findAllConfig();
    }

    @Override
    public void saveConfig(String configKey, String configValue, String remark) {
        configRepository.save(configKey, configValue, remark);
    }
}
