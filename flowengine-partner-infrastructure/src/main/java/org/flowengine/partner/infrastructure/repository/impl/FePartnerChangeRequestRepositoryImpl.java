package org.flowengine.partner.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerChangeRequest;
import org.flowengine.partner.domain.query.FePartnerChangeRequestQuery;
import org.flowengine.partner.domain.repository.FePartnerChangeRequestRepository;
import org.flowengine.partner.infrastructure.persistence.FePartnerChangeRequestPO;
import org.flowengine.partner.infrastructure.persistence.converter.FePartnerChangeRequestConverter;
import org.flowengine.partner.infrastructure.persistence.mapper.FePartnerChangeRequestMapper;
import org.flowengine.partner.infrastructure.repository.support.PartnerSortSupport;
import org.springframework.stereotype.Repository;

import java.util.Map;

/**
 * 变更申请仓储实现（LambdaQueryWrapper，零 XML、零裸 SQL；逻辑删显式 del_flag）。
 * 20261116-chenweihua：submit/review/implement ⇒ insert + update（无 version，不做乐观锁）；无删除端点。
 * 默认序 submittedAt DESC → id ASC（DB 分页）。
 */
@RequiredArgsConstructor
@Repository
public class FePartnerChangeRequestRepositoryImpl implements FePartnerChangeRequestRepository {

    private final FePartnerChangeRequestMapper mapper;

    private static final String NOT_DELETED = "0";

    private static final Map<String, SFunction<FePartnerChangeRequestPO, ?>> SORT_WHITELIST = Map.ofEntries(
            Map.entry("changeNo", FePartnerChangeRequestPO::getChangeNo),
            Map.entry("submittedAt", FePartnerChangeRequestPO::getSubmittedAt),
            Map.entry("approvedAt", FePartnerChangeRequestPO::getApprovedAt),
            Map.entry("implementedAt", FePartnerChangeRequestPO::getImplementedAt),
            Map.entry("status", FePartnerChangeRequestPO::getStatus),
            Map.entry("impact", FePartnerChangeRequestPO::getImpact),
            Map.entry("createTime", FePartnerChangeRequestPO::getCreateTime)
    );

    @Override
    public PageResult<FePartnerChangeRequest> selectPage(int pageNum, int pageSize, FePartnerChangeRequestQuery query) {
        boolean hasKeyword = query.getKeyword() != null && !query.getKeyword().isBlank();
        String keyword = hasKeyword ? query.getKeyword().trim() : null;
        LambdaQueryWrapper<FePartnerChangeRequestPO> wrapper = new LambdaQueryWrapper<FePartnerChangeRequestPO>()
                .eq(FePartnerChangeRequestPO::getDelFlag, NOT_DELETED)
                .eq(query.getPartnerId() != null, FePartnerChangeRequestPO::getPartnerId, query.getPartnerId())
                .eq(query.getType() != null && !query.getType().isBlank(), FePartnerChangeRequestPO::getType, query.getType())
                .eq(query.getStatus() != null && !query.getStatus().isBlank(), FePartnerChangeRequestPO::getStatus, query.getStatus())
                .eq(query.getImpact() != null && !query.getImpact().isBlank(), FePartnerChangeRequestPO::getImpact, query.getImpact())
                .and(hasKeyword, w -> w.like(FePartnerChangeRequestPO::getChangeNo, keyword)
                        .or().like(FePartnerChangeRequestPO::getTitle, keyword)
                        .or().like(FePartnerChangeRequestPO::getReason, keyword));
        PartnerSortSupport.apply(wrapper, query.getSort(), query.getOrderDirection(), SORT_WHITELIST,
                FePartnerChangeRequestPO::getId, FePartnerChangeRequestPO::getSubmittedAt);
        Page<FePartnerChangeRequestPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FePartnerChangeRequestConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public FePartnerChangeRequest selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FePartnerChangeRequestPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerChangeRequestPO::getId, id)
                .eq(FePartnerChangeRequestPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FePartnerChangeRequestConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public Long insert(FePartnerChangeRequest entity) {
        FePartnerChangeRequestPO po = FePartnerChangeRequestConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int update(FePartnerChangeRequest entity) {
        return mapper.updateById(FePartnerChangeRequestConverter.toPO(entity));
    }
}
