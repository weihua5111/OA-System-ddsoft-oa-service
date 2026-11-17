package org.flowengine.partner.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerChangeLog;
import org.flowengine.partner.domain.query.FePartnerChangeLogQuery;
import org.flowengine.partner.domain.repository.FePartnerChangeLogRepository;
import org.flowengine.partner.infrastructure.mapper.FePartnerChangeLogMapper;
import org.flowengine.partner.infrastructure.persistence.FePartnerChangeLogPO;
import org.flowengine.partner.infrastructure.persistence.converter.FePartnerChangeLogConverter;
import org.flowengine.partner.infrastructure.repository.support.PartnerSortSupport;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;

/**
 * 伙伴变更流水仓储实现。
 * 20261115-chenweihua：显式 del_flag 条件（不加 @TableLogic）。
 * <b>只写不改</b>：不提供 update / deleteByIds（契约 01 卷 §1.6，端口层已杜绝）。
 * 列表收敛 partner_id IN (可访问伙伴集合)：scopePartnerIds 为 null 时不收敛（超管 all）。
 */
@RequiredArgsConstructor
@Repository
public class FePartnerChangeLogRepositoryImpl implements FePartnerChangeLogRepository {

    private final FePartnerChangeLogMapper mapper;

    private static final String NOT_DELETED = "0";

    private static final Map<String, SFunction<FePartnerChangeLogPO, ?>> SORT_WHITELIST = Map.ofEntries(
            Map.entry("createTime", FePartnerChangeLogPO::getCreateTime)
    );

    @Override
    public FePartnerChangeLog selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FePartnerChangeLogPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerChangeLogPO::getId, id)
                .eq(FePartnerChangeLogPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FePartnerChangeLogConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public PageResult<FePartnerChangeLog> selectPage(int pageNum, int pageSize, FePartnerChangeLogQuery query,
                                                     List<Long> scopePartnerIds) {
        LambdaQueryWrapper<FePartnerChangeLogPO> wrapper = buildWrapper(query, scopePartnerIds);
        PartnerSortSupport.apply(wrapper, query == null ? null : query.getSort(),
                query == null ? null : query.getOrderDirection(), SORT_WHITELIST,
                FePartnerChangeLogPO::getId, FePartnerChangeLogPO::getCreateTime);
        Page<FePartnerChangeLogPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FePartnerChangeLogConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public Long insert(FePartnerChangeLog entity) {
        FePartnerChangeLogPO po = FePartnerChangeLogConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public List<FePartnerChangeLog> selectByPartnerId(Long partnerId) {
        if (partnerId == null) {
            return List.of();
        }
        LambdaQueryWrapper<FePartnerChangeLogPO> wrapper = new LambdaQueryWrapper<FePartnerChangeLogPO>()
            .eq(FePartnerChangeLogPO::getPartnerId, partnerId)
            .eq(FePartnerChangeLogPO::getDelFlag, NOT_DELETED)
            .orderByAsc(FePartnerChangeLogPO::getCreateTime)
            .orderByAsc(FePartnerChangeLogPO::getId);
        return mapper.selectList(wrapper).stream().map(FePartnerChangeLogConverter::toDomain).toList();
    }

    private LambdaQueryWrapper<FePartnerChangeLogPO> buildWrapper(FePartnerChangeLogQuery query,
                                                                  List<Long> scopePartnerIds) {
        LambdaQueryWrapper<FePartnerChangeLogPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerChangeLogPO::getDelFlag, NOT_DELETED);
        wrapper.in(scopePartnerIds != null, FePartnerChangeLogPO::getPartnerId, scopePartnerIds);
        if (query == null) {
            return wrapper;
        }
        wrapper.eq(query.getPartnerId() != null, FePartnerChangeLogPO::getPartnerId, query.getPartnerId())
                .eq(StringUtils.isNotBlank(query.getChangeType()), FePartnerChangeLogPO::getChangeType, query.getChangeType())
                .and(StringUtils.isNotBlank(query.getKeyword()), w -> w
                        .like(FePartnerChangeLogPO::getFieldName, query.getKeyword())
                        .or().like(FePartnerChangeLogPO::getOperator, query.getKeyword()));
        return wrapper;
    }
}