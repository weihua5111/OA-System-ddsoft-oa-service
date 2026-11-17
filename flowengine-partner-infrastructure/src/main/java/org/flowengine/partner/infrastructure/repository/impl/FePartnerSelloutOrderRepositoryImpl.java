package org.flowengine.partner.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerSelloutOrder;
import org.flowengine.partner.domain.query.FePartnerSelloutOrderQuery;
import org.flowengine.partner.domain.repository.FePartnerSelloutOrderRepository;
import org.flowengine.partner.infrastructure.persistence.FePartnerSelloutOrderPO;
import org.flowengine.partner.infrastructure.persistence.converter.FePartnerSelloutOrderConverter;
import org.flowengine.partner.infrastructure.persistence.mapper.FePartnerSelloutOrderMapper;
import org.flowengine.partner.infrastructure.repository.support.PartnerSortSupport;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;

/**
 * 终端动销订单仓储实现（LambdaQueryWrapper，零 XML、零裸 SQL；逻辑删显式 del_flag）。
 * 20261116-chenweihua：父伙伴 owner 档子资源，列表收敛 partner_id IN (可访问伙伴集合)。
 */
@RequiredArgsConstructor
@Repository
public class FePartnerSelloutOrderRepositoryImpl implements FePartnerSelloutOrderRepository {

    private final FePartnerSelloutOrderMapper mapper;

    private static final String NOT_DELETED = "0";

    private static final Map<String, SFunction<FePartnerSelloutOrderPO, ?>> SORT_WHITELIST = Map.ofEntries(
            Map.entry("orderNo", FePartnerSelloutOrderPO::getOrderNo),
            Map.entry("orderDate", FePartnerSelloutOrderPO::getOrderDate),
            Map.entry("qty", FePartnerSelloutOrderPO::getQty),
            Map.entry("amount", FePartnerSelloutOrderPO::getAmount),
            Map.entry("createTime", FePartnerSelloutOrderPO::getCreateTime)
    );

    @Override
    public FePartnerSelloutOrder selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FePartnerSelloutOrderPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerSelloutOrderPO::getId, id)
                .eq(FePartnerSelloutOrderPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FePartnerSelloutOrderConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public PageResult<FePartnerSelloutOrder> selectPage(int pageNum, int pageSize, FePartnerSelloutOrderQuery query,
                                                        List<Long> scopePartnerIds) {
        LambdaQueryWrapper<FePartnerSelloutOrderPO> wrapper = buildWrapper(query, scopePartnerIds);
        PartnerSortSupport.apply(wrapper, query == null ? null : query.getSort(),
                query == null ? null : query.getOrderDirection(), SORT_WHITELIST,
                FePartnerSelloutOrderPO::getId, FePartnerSelloutOrderPO::getCreateTime);
        Page<FePartnerSelloutOrderPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FePartnerSelloutOrderConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public long countAll() {
        Long count = mapper.selectCount(new LambdaQueryWrapper<FePartnerSelloutOrderPO>()
                .eq(FePartnerSelloutOrderPO::getDelFlag, NOT_DELETED));
        return count == null ? 0L : count;
    }

    @Override
    public Long insert(FePartnerSelloutOrder entity) {
        FePartnerSelloutOrderPO po = FePartnerSelloutOrderConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int update(FePartnerSelloutOrder entity) {
        return mapper.updateById(FePartnerSelloutOrderConverter.toPO(entity));
    }

    private LambdaQueryWrapper<FePartnerSelloutOrderPO> buildWrapper(FePartnerSelloutOrderQuery query,
                                                                     List<Long> scopePartnerIds) {
        LambdaQueryWrapper<FePartnerSelloutOrderPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerSelloutOrderPO::getDelFlag, NOT_DELETED);
        wrapper.in(scopePartnerIds != null, FePartnerSelloutOrderPO::getPartnerId, scopePartnerIds);
        if (query == null) {
            return wrapper;
        }
        wrapper.eq(query.getPartnerId() != null, FePartnerSelloutOrderPO::getPartnerId, query.getPartnerId())
                .eq(query.getStoreId() != null, FePartnerSelloutOrderPO::getStoreId, query.getStoreId())
                .eq(StringUtils.isNotBlank(query.getStatus()), FePartnerSelloutOrderPO::getStatus, query.getStatus())
                .and(StringUtils.isNotBlank(query.getKeyword()), w -> w
                        .like(FePartnerSelloutOrderPO::getOrderNo, query.getKeyword())
                        .or().like(FePartnerSelloutOrderPO::getSku, query.getKeyword()));
        return wrapper;
    }
}