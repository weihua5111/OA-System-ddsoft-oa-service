package org.flowengine.partner.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerContact;
import org.flowengine.partner.domain.query.FePartnerContactQuery;
import org.flowengine.partner.domain.repository.FePartnerContactRepository;
import org.flowengine.partner.infrastructure.mapper.FePartnerContactMapper;
import org.flowengine.partner.infrastructure.persistence.FePartnerContactPO;
import org.flowengine.partner.infrastructure.persistence.converter.FePartnerContactConverter;
import org.flowengine.partner.infrastructure.repository.support.PartnerSortSupport;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 伙伴联系人仓储实现。
 * 20261115-chenweihua：显式 del_flag 条件与显式逻辑删除（不加 @TableLogic）。
 * 列表收敛 partner_id IN (可访问伙伴集合)：scopePartnerIds 为 null 时不收敛（超管 all），
 * 应用层保证非 null 时必非空，故 here 直接 in 不会拼出非法 IN ()。
 */
@RequiredArgsConstructor
@Repository
public class FePartnerContactRepositoryImpl implements FePartnerContactRepository {

    private final FePartnerContactMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    private static final Map<String, SFunction<FePartnerContactPO, ?>> SORT_WHITELIST = Map.ofEntries(
            Map.entry("name", FePartnerContactPO::getName),
            Map.entry("createTime", FePartnerContactPO::getCreateTime)
    );

    @Override
    public FePartnerContact selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FePartnerContactPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerContactPO::getId, id)
                .eq(FePartnerContactPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FePartnerContactConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public PageResult<FePartnerContact> selectPage(int pageNum, int pageSize, FePartnerContactQuery query,
                                                   List<Long> scopePartnerIds) {
        LambdaQueryWrapper<FePartnerContactPO> wrapper = buildWrapper(query, scopePartnerIds);
        PartnerSortSupport.apply(wrapper, query == null ? null : query.getSort(),
                query == null ? null : query.getOrderDirection(), SORT_WHITELIST,
                FePartnerContactPO::getId, FePartnerContactPO::getCreateTime);
        Page<FePartnerContactPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FePartnerContactConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public Long insert(FePartnerContact entity) {
        FePartnerContactPO po = FePartnerContactConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int update(FePartnerContact entity) {
        return mapper.updateById(FePartnerContactConverter.toPO(entity));
    }

    @Override
    public int deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<FePartnerContactPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(FePartnerContactPO::getId, ids)
                .eq(FePartnerContactPO::getDelFlag, NOT_DELETED)
                .set(FePartnerContactPO::getDelFlag, DELETED)
                .set(FePartnerContactPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public int clearPrimary(Long partnerId, Long excludeId) {
        if (partnerId == null) {
            return 0;
        }
        LambdaUpdateWrapper<FePartnerContactPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FePartnerContactPO::getPartnerId, partnerId)
                .eq(FePartnerContactPO::getDelFlag, NOT_DELETED)
                .eq(FePartnerContactPO::getIsPrimary, true)
                .ne(excludeId != null, FePartnerContactPO::getId, excludeId)
                .set(FePartnerContactPO::getIsPrimary, false)
                .set(FePartnerContactPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    private LambdaQueryWrapper<FePartnerContactPO> buildWrapper(FePartnerContactQuery query,
                                                                List<Long> scopePartnerIds) {
        LambdaQueryWrapper<FePartnerContactPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerContactPO::getDelFlag, NOT_DELETED);
        // 范围收敛：null 不收敛（超管 all），非空 IN（应用层保证非空）
        wrapper.in(scopePartnerIds != null, FePartnerContactPO::getPartnerId, scopePartnerIds);
        if (query == null) {
            return wrapper;
        }
        wrapper.eq(query.getPartnerId() != null, FePartnerContactPO::getPartnerId, query.getPartnerId())
                .and(StringUtils.isNotBlank(query.getKeyword()), w -> w
                        .like(FePartnerContactPO::getName, query.getKeyword())
                        .or().like(FePartnerContactPO::getPhone, query.getKeyword())
                        .or().like(FePartnerContactPO::getEmail, query.getKeyword()));
        return wrapper;
    }
}