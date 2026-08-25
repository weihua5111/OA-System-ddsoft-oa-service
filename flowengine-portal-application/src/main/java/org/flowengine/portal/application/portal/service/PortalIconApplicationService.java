package org.flowengine.portal.application.portal.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import lombok.RequiredArgsConstructor;
import org.flowengine.portal.domain.model.entity.PortalIcon;
import org.flowengine.portal.infrastructure.portal.mapper.PortalIconCollectionMapper;
import org.flowengine.portal.infrastructure.portal.mapper.PortalIconMapper;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class PortalIconApplicationService {

    private final PortalIconMapper iconMapper;
    private final PortalIconCollectionMapper collectionMapper;

    public List<PortalIcon> list(String name, String type, String isFavorite) {
        LambdaQueryWrapper<PortalIcon> w = Wrappers.lambdaQuery();
        if (name != null && !name.isBlank()) {
            w.like(PortalIcon::getName, name);
        }
        if (type != null && !type.isBlank()) {
            w.eq(PortalIcon::getType, type);
        }
        w.eq(PortalIcon::getDelFlag, "0").orderByAsc(PortalIcon::getCreateTime);
        List<PortalIcon> icons = iconMapper.selectList(w);
        if ("1".equals(isFavorite)) {
            icons.forEach(i -> i.setCollection(true));
        }
        return icons;
    }

    public PortalIcon getById(String id) {
        return iconMapper.selectById(id);
    }

    public void save(PortalIcon icon, String userId) {
        icon.setCreateBy(userId);
        icon.setDelFlag("0");
        iconMapper.insert(icon);
    }

    public boolean delete(String id) {
        return iconMapper.deleteById(id) > 0;
    }
}
