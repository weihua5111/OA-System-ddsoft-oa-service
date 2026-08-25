package org.flowengine.portal.application.portal.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import lombok.RequiredArgsConstructor;
import org.flowengine.portal.domain.model.entity.PortalHomeNavigation;
import org.flowengine.portal.infrastructure.portal.mapper.PortalHomeNavigationMapper;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class PortalHomeNavigationApplicationService {

    private final PortalHomeNavigationMapper navMapper;

    public List<PortalHomeNavigation> list() {
        LambdaQueryWrapper<PortalHomeNavigation> w = Wrappers.lambdaQuery();
        w.eq(PortalHomeNavigation::getDelFlag, "0")
         .orderByAsc(PortalHomeNavigation::getSortNo);
        return navMapper.selectList(w);
    }

    public PortalHomeNavigation getById(String id) {
        return navMapper.selectById(id);
    }

    public void save(PortalHomeNavigation nav) {
        if (nav.getDelFlag() == null) {
            nav.setDelFlag("0");
        }
        navMapper.insert(nav);
    }

    public void update(PortalHomeNavigation nav) {
        navMapper.updateById(nav);
    }

    public void delete(String id) {
        navMapper.deleteById(id);
    }
}
