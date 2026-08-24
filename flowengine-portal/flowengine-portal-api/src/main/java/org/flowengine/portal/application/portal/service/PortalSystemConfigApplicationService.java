package org.flowengine.portal.application.portal.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import lombok.RequiredArgsConstructor;
import org.flowengine.portal.domain.model.entity.PortalSystemConfig;
import org.flowengine.portal.infrastructure.portal.mapper.PortalSystemConfigMapper;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class PortalSystemConfigApplicationService {

    private final PortalSystemConfigMapper configMapper;

    public List<PortalSystemConfig> list() {
        LambdaQueryWrapper<PortalSystemConfig> w = Wrappers.lambdaQuery();
        w.eq(PortalSystemConfig::getDelFlag, "0")
         .orderByAsc(PortalSystemConfig::getSortNo);
        return configMapper.selectList(w);
    }

    public PortalSystemConfig getById(String id) {
        return configMapper.selectById(id);
    }

    public List<PortalSystemConfig> findByType(String configType) {
        LambdaQueryWrapper<PortalSystemConfig> w = Wrappers.lambdaQuery();
        w.eq(PortalSystemConfig::getConfigType, configType)
         .eq(PortalSystemConfig::getDelFlag, "0")
         .orderByAsc(PortalSystemConfig::getSortNo);
        return configMapper.selectList(w);
    }

    public void save(PortalSystemConfig config) {
        if (config.getDelFlag() == null) {
            config.setDelFlag("0");
        }
        configMapper.insert(config);
    }

    public void update(PortalSystemConfig config) {
        configMapper.updateById(config);
    }

    public void delete(String id) {
        configMapper.deleteById(id);
    }
}
