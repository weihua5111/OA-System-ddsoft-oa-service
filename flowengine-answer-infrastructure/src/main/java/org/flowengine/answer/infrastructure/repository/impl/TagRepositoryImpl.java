package org.flowengine.answer.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.answer.domain.common.PageResult;
import org.flowengine.answer.domain.entity.QaTag;
import org.flowengine.answer.domain.repository.TagRepository;
import org.flowengine.answer.infrastructure.mapper.QaTagMapper;
import org.flowengine.answer.infrastructure.persistence.QaTagPO;
import org.flowengine.common.core.utils.StringUtils;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 标签仓储实现。
 * 20261126-chenweihua：selectByName + insert 支撑「按名找或建」，name 局部唯一索引兜底并发重名；
 * incrUseCount 走 setSql 原子增减；热门标签按 use_count 降序。
 */
@Slf4j
@RequiredArgsConstructor
@Repository
public class TagRepositoryImpl implements TagRepository {

    private final QaTagMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    @Override
    public QaTag selectByName(String name) {
        if (StringUtils.isBlank(name)) {
            return null;
        }
        LambdaQueryWrapper<QaTagPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(QaTagPO::getName, name)
                .eq(QaTagPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public boolean insertIfAbsent(QaTag t) {
        QaTagPO po = toPO(t);
        po.setId(IdWorker.getId());
        int rows = mapper.insertIgnore(po);
        if (rows == 1) {
            t.setId(po.getId());
        }
        return rows == 1;
    }

    @Override
    public int incrUseCount(Long id, int delta) {
        LambdaUpdateWrapper<QaTagPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(QaTagPO::getId, id)
                .eq(QaTagPO::getDelFlag, NOT_DELETED)
                .setSql("use_count = use_count + {0}", delta);
        return mapper.update(null, wrapper);
    }

    @Override
    public List<QaTag> selectHot(int limit) {
        if (limit <= 0) {
            return List.of();
        }
        LambdaQueryWrapper<QaTagPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(QaTagPO::getDelFlag, NOT_DELETED)
                .orderByDesc(QaTagPO::getUseCount)
                // limit 为 int 基本类型，拼接无注入面
                .last("LIMIT " + limit);
        return mapper.selectList(wrapper).stream().map(this::toDomain).toList();
    }

    @Override
    public List<QaTag> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        LambdaQueryWrapper<QaTagPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(QaTagPO::getId, ids)
                .eq(QaTagPO::getDelFlag, NOT_DELETED);
        return mapper.selectList(wrapper).stream().map(this::toDomain).toList();
    }

    @Override
    public int softDeleteById(Long id) {
        LambdaUpdateWrapper<QaTagPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(QaTagPO::getId, id)
                .eq(QaTagPO::getDelFlag, NOT_DELETED)
                .set(QaTagPO::getDelFlag, DELETED)
                .set(QaTagPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public PageResult<QaTag> page(String keyword, int pageNum, int pageSize) {
        LambdaQueryWrapper<QaTagPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(QaTagPO::getDelFlag, NOT_DELETED)
                .apply(StringUtils.isNotBlank(keyword), "name LIKE {0}", "%" + SqlLikeEscapes.escape(keyword) + "%")
                .orderByDesc(QaTagPO::getUseCount)
                .orderByDesc(QaTagPO::getCreateTime);
        Page<QaTagPO> p = mapper.selectPage(new Page<>(pageNum, Math.min(pageSize, 100)), wrapper);
        return PageResult.of(p.getRecords().stream().map(this::toDomain).toList(),
                p.getTotal(), pageNum, pageSize);
    }

    private QaTag toDomain(QaTagPO po) {
        if (po == null) {
            return null;
        }
        QaTag t = new QaTag();
        t.setId(po.getId());
        t.setName(po.getName());
        t.setUseCount(po.getUseCount());
        t.setTenantId(po.getTenantId());
        t.setDelFlag(po.getDelFlag());
        t.setCreateBy(po.getCreateBy());
        t.setCreateTime(po.getCreateTime());
        t.setUpdateBy(po.getUpdateBy());
        t.setUpdateTime(po.getUpdateTime());
        return t;
    }

    private QaTagPO toPO(QaTag t) {
        QaTagPO po = new QaTagPO();
        po.setId(t.getId());
        po.setName(t.getName());
        po.setUseCount(t.getUseCount());
        po.setTenantId(t.getTenantId());
        po.setDelFlag(t.getDelFlag());
        po.setCreateBy(t.getCreateBy());
        po.setCreateTime(t.getCreateTime());
        po.setUpdateBy(t.getUpdateBy());
        po.setUpdateTime(t.getUpdateTime());
        return po;
    }
}
