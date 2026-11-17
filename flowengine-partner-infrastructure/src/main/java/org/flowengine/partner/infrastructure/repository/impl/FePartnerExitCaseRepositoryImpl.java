package org.flowengine.partner.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerExitCase;
import org.flowengine.partner.domain.query.FePartnerExitCaseQuery;
import org.flowengine.partner.domain.repository.FePartnerExitCaseRepository;
import org.flowengine.partner.infrastructure.persistence.FePartnerExitCasePO;
import org.flowengine.partner.infrastructure.persistence.converter.FePartnerExitCaseConverter;
import org.flowengine.partner.infrastructure.persistence.mapper.FePartnerExitCaseMapper;
import org.flowengine.partner.infrastructure.repository.support.PartnerSortSupport;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * 退出案件仓储实现（LambdaQueryWrapper，零 XML、零裸 SQL；逻辑删显式 del_flag）。
 * 20261116-chenweihua：读面补充按 partnerId/status/type/keyword 过滤（exit 无 owner 列，不做三档收敛）。
 */
@RequiredArgsConstructor
@Repository
public class FePartnerExitCaseRepositoryImpl implements FePartnerExitCaseRepository {

    private final FePartnerExitCaseMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    private static final Map<String, SFunction<FePartnerExitCasePO, ?>> SORT_WHITELIST = Map.ofEntries(
            Map.entry("exitNo", FePartnerExitCasePO::getExitNo),
            Map.entry("initiatedAt", FePartnerExitCasePO::getInitiatedAt),
            Map.entry("approvedAt", FePartnerExitCasePO::getApprovedAt),
            Map.entry("completedAt", FePartnerExitCasePO::getCompletedAt),
            Map.entry("status", FePartnerExitCasePO::getStatus),
            Map.entry("createTime", FePartnerExitCasePO::getCreateTime)
    );

    @Override
    public PageResult<FePartnerExitCase> selectPage(int pageNum, int pageSize, FePartnerExitCaseQuery query) {
        boolean hasKeyword = query.getKeyword() != null && !query.getKeyword().isBlank();
        String keyword = hasKeyword ? query.getKeyword().trim() : null;
        LambdaQueryWrapper<FePartnerExitCasePO> wrapper = new LambdaQueryWrapper<FePartnerExitCasePO>()
                .eq(FePartnerExitCasePO::getDelFlag, NOT_DELETED)
                .eq(query.getPartnerId() != null, FePartnerExitCasePO::getPartnerId, query.getPartnerId())
                .eq(query.getStatus() != null && !query.getStatus().isBlank(), FePartnerExitCasePO::getStatus, query.getStatus())
                .eq(query.getType() != null && !query.getType().isBlank(), FePartnerExitCasePO::getType, query.getType())
                .and(hasKeyword, w -> w.like(FePartnerExitCasePO::getExitNo, keyword)
                        .or().like(FePartnerExitCasePO::getReason, keyword));
        PartnerSortSupport.apply(wrapper, query.getSort(), query.getOrderDirection(), SORT_WHITELIST,
                FePartnerExitCasePO::getId, FePartnerExitCasePO::getCreateTime);
        Page<FePartnerExitCasePO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FePartnerExitCaseConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public FePartnerExitCase selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FePartnerExitCasePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerExitCasePO::getId, id)
                .eq(FePartnerExitCasePO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FePartnerExitCaseConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<FePartnerExitCase> selectByPartnerId(Long partnerId) {
        if (partnerId == null) {
            return List.of();
        }
        LambdaQueryWrapper<FePartnerExitCasePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerExitCasePO::getPartnerId, partnerId)
                .eq(FePartnerExitCasePO::getDelFlag, NOT_DELETED)
                .orderByAsc(FePartnerExitCasePO::getId);
        return mapper.selectList(wrapper).stream().map(FePartnerExitCaseConverter::toDomain).toList();
    }

    @Override
    public Long insert(FePartnerExitCase entity) {
        FePartnerExitCasePO po = FePartnerExitCaseConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int update(FePartnerExitCase entity) {
        return mapper.updateById(FePartnerExitCaseConverter.toPO(entity));
    }

    @Override
    public int deleteByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<FePartnerExitCasePO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(FePartnerExitCasePO::getId, ids)
                .eq(FePartnerExitCasePO::getDelFlag, NOT_DELETED)
                .set(FePartnerExitCasePO::getDelFlag, DELETED)
                .set(FePartnerExitCasePO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }
}