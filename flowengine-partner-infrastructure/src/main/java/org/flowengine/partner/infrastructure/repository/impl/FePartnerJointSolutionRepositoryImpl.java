package org.flowengine.partner.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerJointSolution;
import org.flowengine.partner.domain.repository.FePartnerJointSolutionRepository;
import org.flowengine.partner.infrastructure.persistence.FePartnerJointSolutionPO;
import org.flowengine.partner.infrastructure.persistence.converter.FePartnerJointSolutionConverter;
import org.flowengine.partner.infrastructure.persistence.mapper.FePartnerJointSolutionMapper;
import org.flowengine.partner.infrastructure.repository.support.PartnerSortSupport;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Map;

/**
 * 联合方案仓储实现（LambdaQueryWrapper，零 XML、零裸 SQL；逻辑删显式 del_flag）。
 * 20261116-chenweihua：契约未定义方案 list 端点，selectPage 仅标准分页（默认序）。
 */
@RequiredArgsConstructor
@Repository
public class FePartnerJointSolutionRepositoryImpl implements FePartnerJointSolutionRepository {

    private final FePartnerJointSolutionMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    private static final Map<String, SFunction<FePartnerJointSolutionPO, ?>> SORT_WHITELIST = Map.ofEntries(
            Map.entry("solNo", FePartnerJointSolutionPO::getSolNo),
            Map.entry("title", FePartnerJointSolutionPO::getTitle),
            Map.entry("status", FePartnerJointSolutionPO::getStatus),
            Map.entry("amount", FePartnerJointSolutionPO::getAmount),
            Map.entry("createdAt", FePartnerJointSolutionPO::getCreatedAt),
            Map.entry("createTime", FePartnerJointSolutionPO::getCreateTime)
    );

    @Override
    public PageResult<FePartnerJointSolution> selectPage(int pageNum, int pageSize) {
        LambdaQueryWrapper<FePartnerJointSolutionPO> wrapper = new LambdaQueryWrapper<FePartnerJointSolutionPO>()
                .eq(FePartnerJointSolutionPO::getDelFlag, NOT_DELETED);
        PartnerSortSupport.apply(wrapper, null, null, SORT_WHITELIST,
                FePartnerJointSolutionPO::getId, FePartnerJointSolutionPO::getCreateTime);
        Page<FePartnerJointSolutionPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FePartnerJointSolutionConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public FePartnerJointSolution selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FePartnerJointSolutionPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerJointSolutionPO::getId, id)
                .eq(FePartnerJointSolutionPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FePartnerJointSolutionConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public Long insert(FePartnerJointSolution entity) {
        FePartnerJointSolutionPO po = FePartnerJointSolutionConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int update(FePartnerJointSolution entity) {
        return mapper.updateById(FePartnerJointSolutionConverter.toPO(entity));
    }

    @Override
    public int deleteByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<FePartnerJointSolutionPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(FePartnerJointSolutionPO::getId, ids)
                .eq(FePartnerJointSolutionPO::getDelFlag, NOT_DELETED)
                .set(FePartnerJointSolutionPO::getDelFlag, DELETED)
                .set(FePartnerJointSolutionPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }
}