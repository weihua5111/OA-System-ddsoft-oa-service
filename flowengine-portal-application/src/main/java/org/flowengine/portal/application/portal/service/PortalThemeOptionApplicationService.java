package org.flowengine.portal.application.portal.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import lombok.RequiredArgsConstructor;
import org.flowengine.portal.domain.model.entity.PortalThemeOption;
import org.flowengine.portal.infrastructure.portal.mapper.PortalThemeOptionMapper;
import org.springframework.stereotype.Service;

import java.util.List;

@Service("portalPortalThemeOptionApplicationService")
@RequiredArgsConstructor
public class PortalThemeOptionApplicationService {

    private final PortalThemeOptionMapper themeMapper;

    public List<PortalThemeOption> list() {
        LambdaQueryWrapper<PortalThemeOption> w = Wrappers.lambdaQuery();
        w.eq(PortalThemeOption::getDelFlag, "0");
        return themeMapper.selectList(w);
    }

    public PortalThemeOption getById(String id) {
        return themeMapper.selectById(id);
    }

    public void save(PortalThemeOption theme) {
        if (theme.getDelFlag() == null) {
            theme.setDelFlag("0");
        }
        themeMapper.insert(theme);
    }

    public void update(PortalThemeOption theme) {
        themeMapper.updateById(theme);
    }

    public void delete(String id) {
        themeMapper.deleteById(id);
    }
}

