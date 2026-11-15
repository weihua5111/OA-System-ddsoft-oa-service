package org.flowengine.partner.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerBlacklist;
import org.flowengine.partner.domain.enums.PartnerBlacklistStatusEnum;
import org.flowengine.partner.domain.query.FePartnerBlacklistQuery;
import org.flowengine.partner.domain.repository.FePartnerBlacklistRepository;
import org.flowengine.partner.infrastructure.mapper.FePartnerBlacklistMapper;
import org.flowengine.partner.infrastructure.persistence.FePartnerBlacklistPO;
import org.flowengine.partner.infrastructure.persistence.converter.FePartnerBlacklistConverter;
import org.flowengine.partner.infrastructure.repository.support.PartnerSortSupport;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 伙伴黑名单/灰名单仓储实现。
 * 20261115-chenweihua：显式 del_flag 条件与显式逻辑删除（不加 @TableLogic）。
 * 列表收敛 partner_id IN (可访问伙伴集合)：scopePartnerIds 为 null 时不收敛（超管 all）。
 * selectActiveByPartnerId 与部分唯一索引 uk_partner_blacklist_active 同口径（del_flag=0 且 status=active）。
 */
@RequiredArgsConstructor
@Repository
public class FePartnerBlacklistRepositoryImpl implements FePartnerBlacklistRepository {

    private final FePartnerBlacklistMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    private static final Map<String, SFunction<FePartnerBlacklistPO, ?>> SORT_WHITELIST = Map.ofEntries(
            Map.entry("effectiveDate", FePartnerBlacklistPO::getEffectiveDate),
            Map.entry("createTime", FePartnerBlacklistPO::getCreateTime),
            Map.entry("partnerName", FePartnerBlacklistPO::getPartnerName)
    );

    @Override
    public FePartnerBlacklist selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FePartnerBlacklistPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerBlacklistPO::getId, id)
                .eq(FePartnerBlacklistPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FePartnerBlacklistConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public FePartnerBlacklist selectActiveByPartnerId(Long partnerId) {
        if (partnerId == null) {
            return null;
        }
        LambdaQueryWrapper<FePartnerBlacklistPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerBlacklistPO::getPartnerId, partnerId)
                .eq(FePartnerBlacklistPO::getStatus, PartnerBlacklistStatusEnum.ACTIVE.getCode())
                .eq(FePartnerBlacklistPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FePartnerBlacklistConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public PageResult<FePartnerBlacklist> selectPage(int pageNum, int pageSize, FePartnerBlacklistQuery query,
                                                     List<Long> scopePartnerIds) {
        LambdaQueryWrapper<FePartnerBlacklistPO> wrapper = buildWrapper(query, scopePartnerIds);
        PartnerSortSupport.apply(wrapper, query == null ? null : query.getSort(),
                query == null ? null : query.getOrderDirection(), SORT_WHITELIST,
                FePartnerBlacklistPO::getId, FePartnerBlacklistPO::getCreateTime);
        Page<FePartnerBlacklistPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FePartnerBlacklistConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public Long insert(FePartnerBlacklist entity) {
        FePartnerBlacklistPO po = FePartnerBlacklistConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int update(FePartnerBlacklist entity) {
        return mapper.updateById(FePartnerBlacklistConverter.toPO(entity));
    }

    @Override
    public int deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<FePartnerBlacklistPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(FePartnerBlacklistPO::getId, ids)
                .eq(FePartnerBlacklistPO::getDelFlag, NOT_DELETED)
                .set(FePartnerBlacklistPO::getDelFlag, DELETED)
                .set(FePartnerBlacklistPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    private LambdaQueryWrapper<FePartnerBlacklistPO> buildWrapper(FePartnerBlacklistQuery query,
                                                                  List<Long> scopePartnerIds) {
        LambdaQueryWrapper<FePartnerBlacklistPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerBlacklistPO::getDelFlag, NOT_DELETED);
        wrapper.in(scopePartnerIds != null, FePartnerBlacklistPO::getPartnerId, scopePartnerIds);
        if (query == null) {
            return wrapper;
        }
        wrapper.eq(query.getPartnerId() != null, FePartnerBlacklistPO::getPartnerId, query.getPartnerId())
                .eq(StringUtils.isNotBlank(query.getType()), FePartnerBlacklistPO::getType, query.getType())
                .eq(StringUtils.isNotBlank(query.getStatus()), FePartnerBlacklistPO::getStatus, query.getStatus())
                .and(StringUtils.isNotBlank(query.getKeyword()), w -> w
                        .like(FePartnerBlacklistPO::getPartnerName, query.getKeyword())
                        .or().like(FePartnerBlacklistPO::getReason, query.getKeyword()));
        return wrapper;
    }
}