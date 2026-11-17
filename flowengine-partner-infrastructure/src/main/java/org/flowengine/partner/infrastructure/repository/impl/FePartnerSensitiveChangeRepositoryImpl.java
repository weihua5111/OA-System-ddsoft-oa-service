package org.flowengine.partner.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerSensitiveChange;
import org.flowengine.partner.domain.enums.PartnerSensitiveStatusEnum;
import org.flowengine.partner.domain.query.FePartnerSensitiveChangeQuery;
import org.flowengine.partner.domain.repository.FePartnerSensitiveChangeRepository;
import org.flowengine.partner.infrastructure.persistence.FePartnerSensitiveChangePO;
import org.flowengine.partner.infrastructure.persistence.converter.FePartnerSensitiveChangeConverter;
import org.flowengine.partner.infrastructure.persistence.mapper.FePartnerSensitiveChangeMapper;
import org.flowengine.partner.infrastructure.repository.support.PartnerSortSupport;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 伙伴敏感变更仓储实现。
 * 20261116-chenweihua：显式 del_flag 条件与显式逻辑删除（不加 @TableLogic）。
 * 列表收敛 partner_id IN (可访问伙伴集合)：scopePartnerIds 为 null 时不收敛（超管 all）。
 */
@RequiredArgsConstructor
@Repository
public class FePartnerSensitiveChangeRepositoryImpl implements FePartnerSensitiveChangeRepository {

    private final FePartnerSensitiveChangeMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    private static final Map<String, SFunction<FePartnerSensitiveChangePO, ?>> SORT_WHITELIST = Map.ofEntries(
            Map.entry("submitTime", FePartnerSensitiveChangePO::getSubmitTime),
            Map.entry("approveTime", FePartnerSensitiveChangePO::getApproveTime),
            Map.entry("createTime", FePartnerSensitiveChangePO::getCreateTime)
    );

    @Override
    public FePartnerSensitiveChange selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FePartnerSensitiveChangePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerSensitiveChangePO::getId, id)
                .eq(FePartnerSensitiveChangePO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FePartnerSensitiveChangeConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public PageResult<FePartnerSensitiveChange> selectPage(int pageNum, int pageSize, FePartnerSensitiveChangeQuery query,
                                                           List<Long> scopePartnerIds) {
        LambdaQueryWrapper<FePartnerSensitiveChangePO> wrapper = buildWrapper(query, scopePartnerIds);
        PartnerSortSupport.apply(wrapper, query == null ? null : query.getSort(),
                query == null ? null : query.getOrderDirection(), SORT_WHITELIST,
                FePartnerSensitiveChangePO::getId, FePartnerSensitiveChangePO::getCreateTime);
        Page<FePartnerSensitiveChangePO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FePartnerSensitiveChangeConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public Long insert(FePartnerSensitiveChange entity) {
        FePartnerSensitiveChangePO po = FePartnerSensitiveChangeConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int update(FePartnerSensitiveChange entity) {
        return mapper.updateById(FePartnerSensitiveChangeConverter.toPO(entity));
    }

    @Override
    public int deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<FePartnerSensitiveChangePO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(FePartnerSensitiveChangePO::getId, ids)
                .eq(FePartnerSensitiveChangePO::getDelFlag, NOT_DELETED)
                .set(FePartnerSensitiveChangePO::getDelFlag, DELETED)
                .set(FePartnerSensitiveChangePO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public FePartnerSensitiveChange selectPendingByPartnerIdAndFieldType(Long partnerId, String fieldType) {
        if (partnerId == null || StringUtils.isBlank(fieldType)) {
            return null;
        }
        LambdaQueryWrapper<FePartnerSensitiveChangePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerSensitiveChangePO::getPartnerId, partnerId)
                .eq(FePartnerSensitiveChangePO::getFieldType, fieldType)
                .eq(FePartnerSensitiveChangePO::getStatus, PartnerSensitiveStatusEnum.PENDING.getCode())
                .eq(FePartnerSensitiveChangePO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FePartnerSensitiveChangeConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<FePartnerSensitiveChange> selectByPartnerIds(List<Long> partnerIds) {
        if (partnerIds != null && partnerIds.isEmpty()) {
            return List.of();
        }
        LambdaQueryWrapper<FePartnerSensitiveChangePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerSensitiveChangePO::getDelFlag, NOT_DELETED)
                .in(partnerIds != null, FePartnerSensitiveChangePO::getPartnerId, partnerIds)
                .orderByAsc(FePartnerSensitiveChangePO::getCreateTime)
                .orderByAsc(FePartnerSensitiveChangePO::getId);
        return mapper.selectList(wrapper).stream().map(FePartnerSensitiveChangeConverter::toDomain).toList();
    }

    private LambdaQueryWrapper<FePartnerSensitiveChangePO> buildWrapper(FePartnerSensitiveChangeQuery query,
                                                                        List<Long> scopePartnerIds) {
        LambdaQueryWrapper<FePartnerSensitiveChangePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerSensitiveChangePO::getDelFlag, NOT_DELETED);
        wrapper.in(scopePartnerIds != null, FePartnerSensitiveChangePO::getPartnerId, scopePartnerIds);
        if (query == null) {
            return wrapper;
        }
        wrapper.eq(query.getPartnerId() != null, FePartnerSensitiveChangePO::getPartnerId, query.getPartnerId())
                .eq(StringUtils.isNotBlank(query.getFieldType()), FePartnerSensitiveChangePO::getFieldType, query.getFieldType())
                .eq(StringUtils.isNotBlank(query.getStatus()), FePartnerSensitiveChangePO::getStatus, query.getStatus())
                .and(StringUtils.isNotBlank(query.getKeyword()), w -> w
                        .like(FePartnerSensitiveChangePO::getSubmitter, query.getKeyword())
                        .or().like(FePartnerSensitiveChangePO::getApprover, query.getKeyword())
                        .or().like(FePartnerSensitiveChangePO::getReason, query.getKeyword()));
        return wrapper;
    }
}
