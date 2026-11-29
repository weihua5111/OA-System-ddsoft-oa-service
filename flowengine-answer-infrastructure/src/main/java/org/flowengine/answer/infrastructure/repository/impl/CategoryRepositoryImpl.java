package org.flowengine.answer.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.answer.domain.entity.QaCategory;
import org.flowengine.answer.domain.repository.CategoryRepository;
import org.flowengine.answer.infrastructure.mapper.QaCategoryMapper;
import org.flowengine.answer.infrastructure.persistence.QaCategoryPO;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 分类仓储实现。
 * 20261126-chenweihua：删除保护（分类下有题禁删）由应用层调 QuestionRepository.countByCategory
 * 判定，本实现不做级联；update 只 set name/sort/status，防整行覆盖。
 */
@Slf4j
@RequiredArgsConstructor
@Repository("answerCategoryRepositoryImpl")
public class CategoryRepositoryImpl implements CategoryRepository {

    private final QaCategoryMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    /** 启用状态 char(1)：0 启用 / 1 停用（迁移默认 '0'） */
    private static final String ENABLED = "0";

    @Override
    public List<QaCategory> selectEnabled() {
        LambdaQueryWrapper<QaCategoryPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(QaCategoryPO::getStatus, ENABLED)
                .eq(QaCategoryPO::getDelFlag, NOT_DELETED)
                .orderByAsc(QaCategoryPO::getSort);
        return mapper.selectList(wrapper).stream().map(this::toDomain).toList();
    }

    @Override
    public List<QaCategory> selectAll() {
        LambdaQueryWrapper<QaCategoryPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(QaCategoryPO::getDelFlag, NOT_DELETED)
                .orderByAsc(QaCategoryPO::getSort)
                .orderByAsc(QaCategoryPO::getId);
        return mapper.selectList(wrapper).stream().map(this::toDomain).toList();
    }

    @Override
    public QaCategory selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<QaCategoryPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(QaCategoryPO::getId, id)
                .eq(QaCategoryPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<QaCategory> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        LambdaQueryWrapper<QaCategoryPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(QaCategoryPO::getId, ids)
                .eq(QaCategoryPO::getDelFlag, NOT_DELETED);
        return mapper.selectList(wrapper).stream().map(this::toDomain).toList();
    }

    @Override
    public int insert(QaCategory c) {
        QaCategoryPO po = toPO(c);
        int rows = mapper.insert(po);
        c.setId(po.getId());
        return rows;
    }

    @Override
    public int update(QaCategory c) {
        LambdaUpdateWrapper<QaCategoryPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(QaCategoryPO::getId, c.getId())
                .eq(QaCategoryPO::getDelFlag, NOT_DELETED)
                .set(QaCategoryPO::getName, c.getName())
                .set(QaCategoryPO::getSort, c.getSort())
                .set(QaCategoryPO::getStatus, c.getStatus())
                .set(QaCategoryPO::getUpdateBy, c.getUpdateBy())
                .set(QaCategoryPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public int softDeleteById(Long id) {
        LambdaUpdateWrapper<QaCategoryPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(QaCategoryPO::getId, id)
                .eq(QaCategoryPO::getDelFlag, NOT_DELETED)
                .set(QaCategoryPO::getDelFlag, DELETED)
                .set(QaCategoryPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public boolean existsByName(String name) {
        LambdaQueryWrapper<QaCategoryPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(QaCategoryPO::getName, name)
                .eq(QaCategoryPO::getDelFlag, NOT_DELETED);
        Long count = mapper.selectCount(wrapper);
        return count != null && count > 0;
    }

    private QaCategory toDomain(QaCategoryPO po) {
        if (po == null) {
            return null;
        }
        QaCategory c = new QaCategory();
        c.setId(po.getId());
        c.setName(po.getName());
        c.setSort(po.getSort());
        c.setStatus(po.getStatus());
        c.setTenantId(po.getTenantId());
        c.setDelFlag(po.getDelFlag());
        c.setCreateBy(po.getCreateBy());
        c.setCreateTime(po.getCreateTime());
        c.setUpdateBy(po.getUpdateBy());
        c.setUpdateTime(po.getUpdateTime());
        return c;
    }

    private QaCategoryPO toPO(QaCategory c) {
        QaCategoryPO po = new QaCategoryPO();
        po.setId(c.getId());
        po.setName(c.getName());
        po.setSort(c.getSort());
        po.setStatus(c.getStatus());
        po.setTenantId(c.getTenantId());
        po.setDelFlag(c.getDelFlag());
        po.setCreateBy(c.getCreateBy());
        po.setCreateTime(c.getCreateTime());
        po.setUpdateBy(c.getUpdateBy());
        po.setUpdateTime(c.getUpdateTime());
        return po;
    }
}
