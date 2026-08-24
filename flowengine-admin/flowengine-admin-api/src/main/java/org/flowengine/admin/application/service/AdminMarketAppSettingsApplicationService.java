package org.flowengine.admin.application.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import lombok.RequiredArgsConstructor;
import org.flowengine.admin.domain.entity.AdminMarketAppSettings;
import org.flowengine.admin.infrastructure.mapper.AdminMarketAppSettingsMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class AdminMarketAppSettingsApplicationService {

    private final AdminMarketAppSettingsMapper marketAppSettingsMapper;

    public List<AdminMarketAppSettings> list(String name) {
        LambdaQueryWrapper<AdminMarketAppSettings> w = Wrappers.lambdaQuery();
        if (name != null && !name.isBlank()) {
            w.like(AdminMarketAppSettings::getName, name);
        }
        w.orderByDesc(AdminMarketAppSettings::getCreateTime);
        return marketAppSettingsMapper.selectList(w);
    }

    public AdminMarketAppSettings getById(String id) {
        return marketAppSettingsMapper.selectById(id);
    }

    @Transactional(rollbackFor = Exception.class)
    public AdminMarketAppSettings save(AdminMarketAppSettings settings, String userId) {
        LocalDateTime now = LocalDateTime.now();
        if (settings.getId() == null || settings.getId().isBlank()) {
            settings.setCreateBy(userId);
            settings.setCreateTime(now);
            settings.setUpdateBy(userId);
            settings.setUpdateTime(now);
            if (settings.getDelFlag() == null) {
                settings.setDelFlag("0");
            }
            marketAppSettingsMapper.insert(settings);
        } else {
            settings.setUpdateBy(userId);
            settings.setUpdateTime(now);
            marketAppSettingsMapper.updateById(settings);
        }
        return settings;
    }

    @Transactional(rollbackFor = Exception.class)
    public boolean delete(String id) {
        return marketAppSettingsMapper.deleteById(id) > 0;
    }
}
