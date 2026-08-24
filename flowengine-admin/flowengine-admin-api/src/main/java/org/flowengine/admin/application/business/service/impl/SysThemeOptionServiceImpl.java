package org.flowengine.admin.application.business.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.business.service.SysThemeOptionService;
import org.flowengine.admin.domain.model.business.entity.SysThemeOption;
import org.flowengine.admin.infrastructure.business.mapper.SysThemeOptionMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class SysThemeOptionServiceImpl implements SysThemeOptionService {

    private final SysThemeOptionMapper themeOptionMapper;

    @Override
    public SysThemeOption findByUserId(Long userId) {
        return themeOptionMapper.selectByUserId(userId);
    }

    @Override
    public SysThemeOption getById(Long id) {
        return themeOptionMapper.selectById(id);
    }

    @Override
    @Transactional
    public boolean save(SysThemeOption themeOption) {
        if (themeOption.getId() == null) {
            return themeOptionMapper.insert(themeOption) > 0;
        }
        return themeOptionMapper.updateById(themeOption) > 0;
    }

    @Override
    @Transactional
    public boolean deleteById(Long id) {
        return themeOptionMapper.deleteById(id) > 0;
    }

    @Override
    @Transactional
    public boolean setDefault(Long themeId) {
        themeOptionMapper.update(null,
            new com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper<SysThemeOption>()
                .set(SysThemeOption::getUserId, 0L)
        );
        SysThemeOption theme = themeOptionMapper.selectById(themeId);
        if (theme != null) {
            theme.setUserId(0L);
            themeOptionMapper.updateById(theme);
        }
        return true;
    }
}
