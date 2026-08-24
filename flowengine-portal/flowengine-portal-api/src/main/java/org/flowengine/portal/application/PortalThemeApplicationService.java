package org.flowengine.portal.application;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import lombok.RequiredArgsConstructor;
import org.flowengine.portal.infrastructure.portal.mapper.PortalThemeOptionMapper;
import org.flowengine.portal.domain.model.entity.PortalThemeOption;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class PortalThemeApplicationService {

    private final PortalThemeOptionMapper themeMapper;

    public List<PortalThemeOption> findTheme(String userId) {
        LambdaQueryWrapper<PortalThemeOption> w = Wrappers.lambdaQuery();
        if (userId != null && !userId.isBlank()) {
            w.eq(PortalThemeOption::getOwnerUserId, userId);
        }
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

    public boolean update(PortalThemeOption theme) {
        return themeMapper.updateById(theme) > 0;
    }
}
