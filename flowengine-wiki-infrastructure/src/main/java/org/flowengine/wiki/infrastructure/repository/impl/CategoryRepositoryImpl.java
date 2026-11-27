package org.flowengine.wiki.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.wiki.domain.entity.WikiCategory;
import org.flowengine.wiki.domain.repository.CategoryRepository;
import org.flowengine.wiki.infrastructure.mapper.WikiCategoryMapper;
import org.flowengine.wiki.infrastructure.persistence.WikiCategoryPO;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 目录仓储实现。
 * 20261127-chenweihua：update 只 set name/sort/parentId（改父节点即「移动」，环路校验在应用层）。
 */
@RequiredArgsConstructor
@Repository
public class CategoryRepositoryImpl implements CategoryRepository {

    private final WikiCategoryMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    @Override
    public List<WikiCategory> selectBySpaceId(Long spaceId) {
        if (spaceId == null) {
            return List.of();
        }
        LambdaQueryWrapper<WikiCategoryPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WikiCategoryPO::getSpaceId, spaceId)
                .eq(WikiCategoryPO::getDelFlag, NOT_DELETED)
                .orderByAsc(WikiCategoryPO::getSort)
                .orderByAsc(WikiCategoryPO::getId);
        return mapper.selectList(wrapper).stream().map(this::toDomain).toList();
    }

    @Override
    public WikiCategory selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<WikiCategoryPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WikiCategoryPO::getId, id)
                .eq(WikiCategoryPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<WikiCategory> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        LambdaQueryWrapper<WikiCategoryPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(WikiCategoryPO::getId, ids)
                .eq(WikiCategoryPO::getDelFlag, NOT_DELETED);
        return mapper.selectList(wrapper).stream().map(this::toDomain).toList();
    }

    @Override
    public int insert(WikiCategory category) {
        WikiCategoryPO po = toPO(category);
        int rows = mapper.insert(po);
        category.setId(po.getId());
        return rows;
    }

    @Override
    public int update(WikiCategory category) {
        LambdaUpdateWrapper<WikiCategoryPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(WikiCategoryPO::getId, category.getId())
                .eq(WikiCategoryPO::getDelFlag, NOT_DELETED)
                .set(WikiCategoryPO::getName, category.getName())
                .set(WikiCategoryPO::getSort, category.getSort())
                .set(WikiCategoryPO::getParentId, category.getParentId())
                .set(WikiCategoryPO::getUpdateBy, category.getUpdateBy())
                .set(WikiCategoryPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public int softDeleteById(Long id) {
        LambdaUpdateWrapper<WikiCategoryPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(WikiCategoryPO::getId, id)
                .eq(WikiCategoryPO::getDelFlag, NOT_DELETED)
                .set(WikiCategoryPO::getDelFlag, DELETED)
                .set(WikiCategoryPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public boolean existsChild(Long parentId) {
        if (parentId == null) {
            return false;
        }
        LambdaQueryWrapper<WikiCategoryPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WikiCategoryPO::getParentId, parentId)
                .eq(WikiCategoryPO::getDelFlag, NOT_DELETED);
        Long count = mapper.selectCount(wrapper);
        return count != null && count > 0;
    }

    @Override
    public boolean existsByName(Long spaceId, Long parentId, String name, Long excludeId) {
        LambdaQueryWrapper<WikiCategoryPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WikiCategoryPO::getSpaceId, spaceId)
                .eq(WikiCategoryPO::getParentId, parentId)
                .eq(WikiCategoryPO::getName, name)
                .eq(WikiCategoryPO::getDelFlag, NOT_DELETED)
                .ne(excludeId != null, WikiCategoryPO::getId, excludeId);
        Long count = mapper.selectCount(wrapper);
        return count != null && count > 0;
    }

    @Override
    public int countBySpaceId(Long spaceId) {
        if (spaceId == null) {
            return 0;
        }
        LambdaQueryWrapper<WikiCategoryPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WikiCategoryPO::getSpaceId, spaceId)
                .eq(WikiCategoryPO::getDelFlag, NOT_DELETED);
        Long count = mapper.selectCount(wrapper);
        return count == null ? 0 : count.intValue();
    }

    private WikiCategory toDomain(WikiCategoryPO po) {
        if (po == null) {
            return null;
        }
        WikiCategory c = new WikiCategory();
        c.setId(po.getId());
        c.setSpaceId(po.getSpaceId());
        c.setParentId(po.getParentId());
        c.setName(po.getName());
        c.setSort(po.getSort());
        c.setTenantId(po.getTenantId());
        c.setDelFlag(po.getDelFlag());
        c.setCreateBy(po.getCreateBy());
        c.setCreateTime(po.getCreateTime());
        c.setUpdateBy(po.getUpdateBy());
        c.setUpdateTime(po.getUpdateTime());
        return c;
    }

    private WikiCategoryPO toPO(WikiCategory c) {
        WikiCategoryPO po = new WikiCategoryPO();
        po.setId(c.getId());
        po.setSpaceId(c.getSpaceId());
        po.setParentId(c.getParentId());
        po.setName(c.getName());
        po.setSort(c.getSort());
        po.setTenantId(c.getTenantId());
        po.setDelFlag(c.getDelFlag());
        po.setCreateBy(c.getCreateBy());
        po.setCreateTime(c.getCreateTime());
        po.setUpdateBy(c.getUpdateBy());
        po.setUpdateTime(c.getUpdateTime());
        return po;
    }
}
