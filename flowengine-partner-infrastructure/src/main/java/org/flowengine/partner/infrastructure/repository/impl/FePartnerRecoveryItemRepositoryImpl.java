package org.flowengine.partner.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerRecoveryItem;
import org.flowengine.partner.domain.query.FePartnerRecoveryItemQuery;
import org.flowengine.partner.domain.repository.FePartnerRecoveryItemRepository;
import org.flowengine.partner.infrastructure.persistence.FePartnerRecoveryItemPO;
import org.flowengine.partner.infrastructure.persistence.converter.FePartnerRecoveryItemConverter;
import org.flowengine.partner.infrastructure.persistence.mapper.FePartnerRecoveryItemMapper;
import org.flowengine.partner.infrastructure.repository.support.PartnerSortSupport;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * 资产回收项仓储实现（LambdaQueryWrapper，零 XML、零裸 SQL；逻辑删显式 del_flag）。
 * 20261116-chenweihua：读面补充按 exitId/partnerId/status/type/keyword 过滤（exit 无 owner 列，不做三档收敛）。
 */
@RequiredArgsConstructor
@Repository
public class FePartnerRecoveryItemRepositoryImpl implements FePartnerRecoveryItemRepository {

    private final FePartnerRecoveryItemMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    private static final Map<String, SFunction<FePartnerRecoveryItemPO, ?>> SORT_WHITELIST = Map.ofEntries(
            Map.entry("name", FePartnerRecoveryItemPO::getName),
            Map.entry("quantity", FePartnerRecoveryItemPO::getQuantity),
            Map.entry("amount", FePartnerRecoveryItemPO::getAmount),
            Map.entry("status", FePartnerRecoveryItemPO::getStatus),
            Map.entry("settledAt", FePartnerRecoveryItemPO::getSettledAt),
            Map.entry("createTime", FePartnerRecoveryItemPO::getCreateTime)
    );

    @Override
    public PageResult<FePartnerRecoveryItem> selectPage(int pageNum, int pageSize, FePartnerRecoveryItemQuery query) {
        boolean hasKeyword = query.getKeyword() != null && !query.getKeyword().isBlank();
        String keyword = hasKeyword ? query.getKeyword().trim() : null;
        LambdaQueryWrapper<FePartnerRecoveryItemPO> wrapper = new LambdaQueryWrapper<FePartnerRecoveryItemPO>()
                .eq(FePartnerRecoveryItemPO::getDelFlag, NOT_DELETED)
                .eq(query.getExitId() != null, FePartnerRecoveryItemPO::getExitId, query.getExitId())
                .eq(query.getPartnerId() != null, FePartnerRecoveryItemPO::getPartnerId, query.getPartnerId())
                .eq(query.getStatus() != null && !query.getStatus().isBlank(), FePartnerRecoveryItemPO::getStatus, query.getStatus())
                .eq(query.getType() != null && !query.getType().isBlank(), FePartnerRecoveryItemPO::getType, query.getType())
                .like(hasKeyword, FePartnerRecoveryItemPO::getName, keyword);
        PartnerSortSupport.apply(wrapper, query.getSort(), query.getOrderDirection(), SORT_WHITELIST,
                FePartnerRecoveryItemPO::getId, FePartnerRecoveryItemPO::getCreateTime);
        Page<FePartnerRecoveryItemPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FePartnerRecoveryItemConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public FePartnerRecoveryItem selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FePartnerRecoveryItemPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerRecoveryItemPO::getId, id)
                .eq(FePartnerRecoveryItemPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FePartnerRecoveryItemConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<FePartnerRecoveryItem> selectByExitId(Long exitId) {
        if (exitId == null) {
            return List.of();
        }
        LambdaQueryWrapper<FePartnerRecoveryItemPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerRecoveryItemPO::getExitId, exitId)
                .eq(FePartnerRecoveryItemPO::getDelFlag, NOT_DELETED)
                .orderByAsc(FePartnerRecoveryItemPO::getId);
        return mapper.selectList(wrapper).stream().map(FePartnerRecoveryItemConverter::toDomain).toList();
    }

    @Override
    public Long insert(FePartnerRecoveryItem entity) {
        FePartnerRecoveryItemPO po = FePartnerRecoveryItemConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int update(FePartnerRecoveryItem entity) {
        return mapper.updateById(FePartnerRecoveryItemConverter.toPO(entity));
    }

    @Override
    public int deleteByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<FePartnerRecoveryItemPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(FePartnerRecoveryItemPO::getId, ids)
                .eq(FePartnerRecoveryItemPO::getDelFlag, NOT_DELETED)
                .set(FePartnerRecoveryItemPO::getDelFlag, DELETED)
                .set(FePartnerRecoveryItemPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }
}