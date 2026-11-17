package org.flowengine.partner.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerIncentiveTxn;
import org.flowengine.partner.domain.query.FePartnerIncentiveTxnQuery;
import org.flowengine.partner.domain.repository.FePartnerIncentiveTxnRepository;
import org.flowengine.partner.infrastructure.persistence.FePartnerIncentiveTxnPO;
import org.flowengine.partner.infrastructure.persistence.converter.FePartnerIncentiveTxnConverter;
import org.flowengine.partner.infrastructure.persistence.mapper.FePartnerIncentiveTxnMapper;
import org.flowengine.partner.infrastructure.repository.support.PartnerSortSupport;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * 激励交易流水仓储实现（LambdaQueryWrapper，零 XML、零裸 SQL；逻辑删显式 del_flag）。
 * 20261116-chenweihua：列表 owner 收敛；selectByPeriodAndType 为公司全量（计提引擎取数）。
 */
@RequiredArgsConstructor
@Repository
public class FePartnerIncentiveTxnRepositoryImpl implements FePartnerIncentiveTxnRepository {

    private final FePartnerIncentiveTxnMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    private static final Map<String, SFunction<FePartnerIncentiveTxnPO, ?>> SORT_WHITELIST = Map.ofEntries(
            Map.entry("partnerId", FePartnerIncentiveTxnPO::getPartnerId),
            Map.entry("txnType", FePartnerIncentiveTxnPO::getTxnType),
            Map.entry("period", FePartnerIncentiveTxnPO::getPeriod),
            Map.entry("product", FePartnerIncentiveTxnPO::getProduct),
            Map.entry("qty", FePartnerIncentiveTxnPO::getQty),
            Map.entry("amount", FePartnerIncentiveTxnPO::getAmount),
            Map.entry("txnDate", FePartnerIncentiveTxnPO::getTxnDate),
            Map.entry("createTime", FePartnerIncentiveTxnPO::getCreateTime)
    );

    @Override
    public PageResult<FePartnerIncentiveTxn> selectPage(int pageNum, int pageSize, FePartnerIncentiveTxnQuery query) {
        LambdaQueryWrapper<FePartnerIncentiveTxnPO> wrapper = new LambdaQueryWrapper<FePartnerIncentiveTxnPO>()
                .eq(FePartnerIncentiveTxnPO::getDelFlag, NOT_DELETED)
                .eq(query.getOwnerId() != null, FePartnerIncentiveTxnPO::getOwnerId, query.getOwnerId())
                .eq(query.getDeptId() != null, FePartnerIncentiveTxnPO::getDeptId, query.getDeptId())
                .eq(query.getPartnerId() != null, FePartnerIncentiveTxnPO::getPartnerId, query.getPartnerId())
                .eq(StringUtils.isNotBlank(query.getTxnType()), FePartnerIncentiveTxnPO::getTxnType, query.getTxnType())
                .eq(StringUtils.isNotBlank(query.getPeriod()), FePartnerIncentiveTxnPO::getPeriod, query.getPeriod())
                .and(StringUtils.isNotBlank(query.getKeyword()), w -> w
                        .like(FePartnerIncentiveTxnPO::getProduct, query.getKeyword())
                        .or().like(FePartnerIncentiveTxnPO::getSourceDoc, query.getKeyword()));
        PartnerSortSupport.apply(wrapper, query.getSort(), query.getOrderDirection(), SORT_WHITELIST,
                FePartnerIncentiveTxnPO::getId, FePartnerIncentiveTxnPO::getCreateTime);
        Page<FePartnerIncentiveTxnPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FePartnerIncentiveTxnConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public FePartnerIncentiveTxn selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FePartnerIncentiveTxnPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerIncentiveTxnPO::getId, id)
                .eq(FePartnerIncentiveTxnPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FePartnerIncentiveTxnConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<FePartnerIncentiveTxn> selectByPeriodAndType(String period, String txnType) {
        LambdaQueryWrapper<FePartnerIncentiveTxnPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerIncentiveTxnPO::getDelFlag, NOT_DELETED)
                .eq(FePartnerIncentiveTxnPO::getPeriod, period)
                .eq(FePartnerIncentiveTxnPO::getTxnType, txnType)
                .orderByAsc(FePartnerIncentiveTxnPO::getPartnerId)
                .orderByAsc(FePartnerIncentiveTxnPO::getId);
        return mapper.selectList(wrapper).stream().map(FePartnerIncentiveTxnConverter::toDomain).toList();
    }

    @Override
    public Long insert(FePartnerIncentiveTxn entity) {
        FePartnerIncentiveTxnPO po = FePartnerIncentiveTxnConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int update(FePartnerIncentiveTxn entity) {
        return mapper.updateById(FePartnerIncentiveTxnConverter.toPO(entity));
    }

    @Override
    public int deleteByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<FePartnerIncentiveTxnPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(FePartnerIncentiveTxnPO::getId, ids)
                .eq(FePartnerIncentiveTxnPO::getDelFlag, NOT_DELETED)
                .set(FePartnerIncentiveTxnPO::getDelFlag, DELETED)
                .set(FePartnerIncentiveTxnPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }
}
