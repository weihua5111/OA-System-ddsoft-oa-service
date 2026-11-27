package org.flowengine.wiki.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.wiki.domain.entity.WikiSpace;
import org.flowengine.wiki.domain.repository.SpaceRepository;
import org.flowengine.wiki.infrastructure.mapper.WikiSpaceMapper;
import org.flowengine.wiki.infrastructure.persistence.WikiSpacePO;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 空间仓储实现。
 * 20261127-chenweihua：update 只 set 允许列，防整行覆盖；所有语句都带 del_flag='0'。
 */
@RequiredArgsConstructor
@Repository
public class SpaceRepositoryImpl implements SpaceRepository {

    private final WikiSpaceMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";
    private static final String ENABLED = "0";

    @Override
    public List<WikiSpace> selectAll() {
        return listByEnabled(null);
    }

    @Override
    public List<WikiSpace> selectEnabled() {
        return listByEnabled(ENABLED);
    }

    @Override
    public WikiSpace selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<WikiSpacePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WikiSpacePO::getId, id)
                .eq(WikiSpacePO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public int insert(WikiSpace space) {
        WikiSpacePO po = toPO(space);
        int rows = mapper.insert(po);
        space.setId(po.getId());
        return rows;
    }

    @Override
    public int update(WikiSpace space) {
        LambdaUpdateWrapper<WikiSpacePO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(WikiSpacePO::getId, space.getId())
                .eq(WikiSpacePO::getDelFlag, NOT_DELETED)
                .set(WikiSpacePO::getName, space.getName())
                .set(WikiSpacePO::getDescription, space.getDescription())
                .set(WikiSpacePO::getIcon, space.getIcon())
                .set(WikiSpacePO::getSort, space.getSort())
                .set(WikiSpacePO::getStatus, space.getStatus())
                .set(WikiSpacePO::getUpdateBy, space.getUpdateBy())
                .set(WikiSpacePO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public int softDeleteById(Long id) {
        LambdaUpdateWrapper<WikiSpacePO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(WikiSpacePO::getId, id)
                .eq(WikiSpacePO::getDelFlag, NOT_DELETED)
                .set(WikiSpacePO::getDelFlag, DELETED)
                .set(WikiSpacePO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public boolean existsByName(String name, Long excludeId) {
        LambdaQueryWrapper<WikiSpacePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WikiSpacePO::getName, name)
                .eq(WikiSpacePO::getDelFlag, NOT_DELETED)
                .ne(excludeId != null, WikiSpacePO::getId, excludeId);
        Long count = mapper.selectCount(wrapper);
        return count != null && count > 0;
    }

    /** status 为 null 时查全部；否则按状态过滤（前台只取启用） */
    private List<WikiSpace> listByEnabled(String status) {
        LambdaQueryWrapper<WikiSpacePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(status != null, WikiSpacePO::getStatus, status)
                .eq(WikiSpacePO::getDelFlag, NOT_DELETED)
                .orderByAsc(WikiSpacePO::getSort)
                .orderByAsc(WikiSpacePO::getId);
        return mapper.selectList(wrapper).stream().map(this::toDomain).toList();
    }

    private WikiSpace toDomain(WikiSpacePO po) {
        if (po == null) {
            return null;
        }
        WikiSpace s = new WikiSpace();
        s.setId(po.getId());
        s.setName(po.getName());
        s.setDescription(po.getDescription());
        s.setIcon(po.getIcon());
        s.setSort(po.getSort());
        s.setStatus(po.getStatus());
        s.setTenantId(po.getTenantId());
        s.setDelFlag(po.getDelFlag());
        s.setCreateBy(po.getCreateBy());
        s.setCreateTime(po.getCreateTime());
        s.setUpdateBy(po.getUpdateBy());
        s.setUpdateTime(po.getUpdateTime());
        return s;
    }

    private WikiSpacePO toPO(WikiSpace s) {
        WikiSpacePO po = new WikiSpacePO();
        po.setId(s.getId());
        po.setName(s.getName());
        po.setDescription(s.getDescription());
        po.setIcon(s.getIcon());
        po.setSort(s.getSort());
        po.setStatus(s.getStatus());
        po.setTenantId(s.getTenantId());
        po.setDelFlag(s.getDelFlag());
        po.setCreateBy(s.getCreateBy());
        po.setCreateTime(s.getCreateTime());
        po.setUpdateBy(s.getUpdateBy());
        po.setUpdateTime(s.getUpdateTime());
        return po;
    }
}
