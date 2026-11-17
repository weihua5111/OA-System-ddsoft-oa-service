package org.flowengine.partner.procurement.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.infrastructure.repository.support.PartnerSortSupport;
import org.flowengine.partner.procurement.domain.entity.FeTenderAudit;
import org.flowengine.partner.procurement.domain.query.FeTenderAuditQuery;
import org.flowengine.partner.procurement.domain.repository.FeTenderAuditRepository;
import org.flowengine.partner.procurement.infrastructure.persistence.FeTenderAuditPO;
import org.flowengine.partner.procurement.infrastructure.persistence.converter.FeTenderAuditConverter;
import org.flowengine.partner.procurement.infrastructure.persistence.mapper.FeTenderAuditMapper;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;

/**
 * 流程审计仓储实现（06 卷）。20261117-chenweihua：append-only ⇒ 仅 insert + 读，无 update/delete；默认 at 倒序；零裸 SQL。
 */
@RequiredArgsConstructor
@Repository
public class FeTenderAuditRepositoryImpl implements FeTenderAuditRepository {

    private final FeTenderAuditMapper mapper;

    private static final String NOT_DELETED = "0";

    private static final Map<String, SFunction<FeTenderAuditPO, ?>> SORT_WHITELIST = Map.ofEntries(
            Map.entry("at", FeTenderAuditPO::getAt),
            Map.entry("action", FeTenderAuditPO::getAction),
            Map.entry("result", FeTenderAuditPO::getResult),
            Map.entry("createTime", FeTenderAuditPO::getCreateTime)
    );

    @Override
    public FeTenderAudit selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FeTenderAuditPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeTenderAuditPO::getId, id).eq(FeTenderAuditPO::getDelFlag, NOT_DELETED);
        return FeTenderAuditConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public PageResult<FeTenderAudit> selectPage(int pageNum, int pageSize, FeTenderAuditQuery query) {
        LambdaQueryWrapper<FeTenderAuditPO> wrapper = buildWrapper(query);
        PartnerSortSupport.apply(wrapper, query == null ? null : query.getSort(),
                query == null ? null : query.getOrderDirection(), SORT_WHITELIST,
                FeTenderAuditPO::getId, FeTenderAuditPO::getAt);
        Page<FeTenderAuditPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FeTenderAuditConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public List<FeTenderAudit> selectAll() {
        LambdaQueryWrapper<FeTenderAuditPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeTenderAuditPO::getDelFlag, NOT_DELETED).orderByAsc(FeTenderAuditPO::getId);
        return mapper.selectList(wrapper).stream().map(FeTenderAuditConverter::toDomain).toList();
    }

    @Override
    public int insert(FeTenderAudit entity) {
        FeTenderAuditPO po = FeTenderAuditConverter.toPO(entity);
        int rows = mapper.insert(po);
        entity.setId(po.getId());
        return rows;
    }

    private LambdaQueryWrapper<FeTenderAuditPO> buildWrapper(FeTenderAuditQuery query) {
        LambdaQueryWrapper<FeTenderAuditPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeTenderAuditPO::getDelFlag, NOT_DELETED);
        if (query == null) {
            return wrapper;
        }
        wrapper.eq(StringUtils.isNotBlank(query.getResult()), FeTenderAuditPO::getResult, query.getResult())
                .eq(StringUtils.isNotBlank(query.getAction()), FeTenderAuditPO::getAction, query.getAction())
                .eq(StringUtils.isNotBlank(query.getRole()), FeTenderAuditPO::getRole, query.getRole())
                .and(StringUtils.isNotBlank(query.getKeyword()), w -> w
                        .like(FeTenderAuditPO::getActor, query.getKeyword())
                        .or().like(FeTenderAuditPO::getTarget, query.getKeyword()));
        return wrapper;
    }
}