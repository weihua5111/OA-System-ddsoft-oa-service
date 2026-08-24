package org.flowengine.portal.application.portal.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import lombok.RequiredArgsConstructor;
import org.flowengine.portal.domain.model.entity.PortalAtlas;
import org.flowengine.portal.infrastructure.portal.mapper.PortalAtlasMapper;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class PortalAtlasApplicationService {

    private final PortalAtlasMapper atlasMapper;

    public List<PortalAtlas> list() {
        LambdaQueryWrapper<PortalAtlas> w = Wrappers.lambdaQuery();
        w.eq(PortalAtlas::getDelFlag, "0")
         .orderByAsc(PortalAtlas::getSortNo);
        return atlasMapper.selectList(w);
    }

    public PortalAtlas getById(String id) {
        return atlasMapper.selectById(id);
    }

    public void save(PortalAtlas atlas) {
        if (atlas.getDelFlag() == null) {
            atlas.setDelFlag("0");
        }
        atlasMapper.insert(atlas);
    }

    public void update(PortalAtlas atlas) {
        atlasMapper.updateById(atlas);
    }

    public void delete(String id) {
        atlasMapper.deleteById(id);
    }
}
