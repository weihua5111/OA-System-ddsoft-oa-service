package org.flowengine.partner.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerKnowledge;
import org.flowengine.partner.domain.repository.FePartnerKnowledgeRepository;
import org.flowengine.partner.infrastructure.persistence.FePartnerKnowledgePO;
import org.flowengine.partner.infrastructure.persistence.converter.FePartnerKnowledgeConverter;
import org.flowengine.partner.infrastructure.persistence.mapper.FePartnerKnowledgeMapper;
import org.flowengine.partner.infrastructure.repository.support.PartnerSortSupport;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Map;

/**
 * 知识库条目仓储实现（LambdaQueryWrapper，零 XML、零裸 SQL；逻辑删显式 del_flag）。
 * 20261116-chenweihua：契约 list 无筛选参数，selectPage 不带 query；只读投影无归属收敛。
 */
@RequiredArgsConstructor
@Repository
public class FePartnerKnowledgeRepositoryImpl implements FePartnerKnowledgeRepository {

    private final FePartnerKnowledgeMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    private static final Map<String, SFunction<FePartnerKnowledgePO, ?>> SORT_WHITELIST = Map.ofEntries(
            Map.entry("code", FePartnerKnowledgePO::getCode),
            Map.entry("category", FePartnerKnowledgePO::getCategory),
            Map.entry("updatedAt", FePartnerKnowledgePO::getUpdatedAt),
            Map.entry("createTime", FePartnerKnowledgePO::getCreateTime)
    );

    @Override
    public PageResult<FePartnerKnowledge> selectPage(int pageNum, int pageSize) {
        LambdaQueryWrapper<FePartnerKnowledgePO> wrapper = new LambdaQueryWrapper<FePartnerKnowledgePO>()
                .eq(FePartnerKnowledgePO::getDelFlag, NOT_DELETED);
        PartnerSortSupport.apply(wrapper, null, null, SORT_WHITELIST,
                FePartnerKnowledgePO::getId, FePartnerKnowledgePO::getCreateTime);
        Page<FePartnerKnowledgePO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FePartnerKnowledgeConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public FePartnerKnowledge selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FePartnerKnowledgePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerKnowledgePO::getId, id)
                .eq(FePartnerKnowledgePO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FePartnerKnowledgeConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public Long insert(FePartnerKnowledge entity) {
        FePartnerKnowledgePO po = FePartnerKnowledgeConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int update(FePartnerKnowledge entity) {
        return mapper.updateById(FePartnerKnowledgeConverter.toPO(entity));
    }

    @Override
    public int deleteByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<FePartnerKnowledgePO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(FePartnerKnowledgePO::getId, ids)
                .eq(FePartnerKnowledgePO::getDelFlag, NOT_DELETED)
                .set(FePartnerKnowledgePO::getDelFlag, DELETED)
                .set(FePartnerKnowledgePO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }
}