package org.flowengine.partner.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerAuditFinding;
import org.flowengine.partner.domain.query.FePartnerAuditFindingQuery;
import org.flowengine.partner.domain.repository.FePartnerAuditFindingRepository;
import org.flowengine.partner.infrastructure.persistence.FePartnerAuditFindingPO;
import org.flowengine.partner.infrastructure.persistence.converter.FePartnerAuditFindingConverter;
import org.flowengine.partner.infrastructure.persistence.mapper.FePartnerAuditFindingMapper;
import org.flowengine.partner.infrastructure.repository.support.PartnerSortSupport;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Map;

/**
 * 审核发现项仓储实现（LambdaQueryWrapper，零 XML、零裸 SQL；逻辑删显式 del_flag）。
 * 20261116-chenweihua：读面补充按 auditId/partnerId/status/severity 过滤。
 */
@RequiredArgsConstructor
@Repository
public class FePartnerAuditFindingRepositoryImpl implements FePartnerAuditFindingRepository {

    private final FePartnerAuditFindingMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    private static final Map<String, SFunction<FePartnerAuditFindingPO, ?>> SORT_WHITELIST = Map.ofEntries(
            Map.entry("findingNo", FePartnerAuditFindingPO::getFindingNo),
            Map.entry("openedAt", FePartnerAuditFindingPO::getOpenedAt),
            Map.entry("dueDate", FePartnerAuditFindingPO::getDueDate),
            Map.entry("status", FePartnerAuditFindingPO::getStatus),
            Map.entry("severity", FePartnerAuditFindingPO::getSeverity),
            Map.entry("createTime", FePartnerAuditFindingPO::getCreateTime)
    );

    @Override
    public PageResult<FePartnerAuditFinding> selectPage(int pageNum, int pageSize, FePartnerAuditFindingQuery query) {
        LambdaQueryWrapper<FePartnerAuditFindingPO> wrapper = new LambdaQueryWrapper<FePartnerAuditFindingPO>()
                .eq(FePartnerAuditFindingPO::getDelFlag, NOT_DELETED)
                .eq(query.getAuditId() != null, FePartnerAuditFindingPO::getAuditId, query.getAuditId())
                .eq(query.getPartnerId() != null, FePartnerAuditFindingPO::getPartnerId, query.getPartnerId())
                .eq(query.getStatus() != null && !query.getStatus().isBlank(), FePartnerAuditFindingPO::getStatus, query.getStatus())
                .eq(query.getSeverity() != null && !query.getSeverity().isBlank(), FePartnerAuditFindingPO::getSeverity, query.getSeverity());
        PartnerSortSupport.apply(wrapper, query.getSort(), query.getOrderDirection(), SORT_WHITELIST,
                FePartnerAuditFindingPO::getId, FePartnerAuditFindingPO::getCreateTime);
        Page<FePartnerAuditFindingPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FePartnerAuditFindingConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public FePartnerAuditFinding selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FePartnerAuditFindingPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerAuditFindingPO::getId, id)
                .eq(FePartnerAuditFindingPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FePartnerAuditFindingConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public Long insert(FePartnerAuditFinding entity) {
        FePartnerAuditFindingPO po = FePartnerAuditFindingConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int update(FePartnerAuditFinding entity) {
        return mapper.updateById(FePartnerAuditFindingConverter.toPO(entity));
    }

    @Override
    public int deleteByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<FePartnerAuditFindingPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(FePartnerAuditFindingPO::getId, ids)
                .eq(FePartnerAuditFindingPO::getDelFlag, NOT_DELETED)
                .set(FePartnerAuditFindingPO::getDelFlag, DELETED)
                .set(FePartnerAuditFindingPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }
}