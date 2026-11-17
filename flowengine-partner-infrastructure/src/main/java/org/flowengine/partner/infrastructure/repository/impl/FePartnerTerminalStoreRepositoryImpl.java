package org.flowengine.partner.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerTerminalStore;
import org.flowengine.partner.domain.query.FePartnerTerminalStoreQuery;
import org.flowengine.partner.domain.repository.FePartnerTerminalStoreRepository;
import org.flowengine.partner.infrastructure.persistence.FePartnerTerminalStorePO;
import org.flowengine.partner.infrastructure.persistence.converter.FePartnerTerminalStoreConverter;
import org.flowengine.partner.infrastructure.persistence.mapper.FePartnerTerminalStoreMapper;
import org.flowengine.partner.infrastructure.repository.support.PartnerSortSupport;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;

/**
 * 终端门店仓储实现（LambdaQueryWrapper，零 XML、零裸 SQL；逻辑删显式 del_flag）。
 * 20261116-chenweihua：契约无门店 create/delete 端点，端口只暴露读与整行更新；
 * 父伙伴 owner 档子资源，列表收敛 partner_id IN (可访问伙伴集合)。
 */
@RequiredArgsConstructor
@Repository
public class FePartnerTerminalStoreRepositoryImpl implements FePartnerTerminalStoreRepository {

    private final FePartnerTerminalStoreMapper mapper;

    private static final String NOT_DELETED = "0";

    private static final Map<String, SFunction<FePartnerTerminalStorePO, ?>> SORT_WHITELIST = Map.ofEntries(
            Map.entry("storeNo", FePartnerTerminalStorePO::getStoreNo),
            Map.entry("name", FePartnerTerminalStorePO::getName),
            Map.entry("coveredSkus", FePartnerTerminalStorePO::getCoveredSkus),
            Map.entry("targetSkus", FePartnerTerminalStorePO::getTargetSkus),
            Map.entry("openedAt", FePartnerTerminalStorePO::getOpenedAt),
            Map.entry("createTime", FePartnerTerminalStorePO::getCreateTime)
    );

    @Override
    public FePartnerTerminalStore selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FePartnerTerminalStorePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerTerminalStorePO::getId, id)
                .eq(FePartnerTerminalStorePO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FePartnerTerminalStoreConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public PageResult<FePartnerTerminalStore> selectPage(int pageNum, int pageSize, FePartnerTerminalStoreQuery query,
                                                         List<Long> scopePartnerIds) {
        LambdaQueryWrapper<FePartnerTerminalStorePO> wrapper = buildWrapper(query, scopePartnerIds);
        PartnerSortSupport.apply(wrapper, query == null ? null : query.getSort(),
                query == null ? null : query.getOrderDirection(), SORT_WHITELIST,
                FePartnerTerminalStorePO::getId, FePartnerTerminalStorePO::getCreateTime);
        Page<FePartnerTerminalStorePO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FePartnerTerminalStoreConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public List<FePartnerTerminalStore> selectByPartnerId(Long partnerId) {
        if (partnerId == null) {
            return List.of();
        }
        LambdaQueryWrapper<FePartnerTerminalStorePO> wrapper = new LambdaQueryWrapper<FePartnerTerminalStorePO>()
                .eq(FePartnerTerminalStorePO::getPartnerId, partnerId)
                .eq(FePartnerTerminalStorePO::getDelFlag, NOT_DELETED)
                .orderByDesc(FePartnerTerminalStorePO::getCreateTime)
                .orderByDesc(FePartnerTerminalStorePO::getId);
        return mapper.selectList(wrapper).stream().map(FePartnerTerminalStoreConverter::toDomain).toList();
    }

    @Override
    public int update(FePartnerTerminalStore entity) {
        return mapper.updateById(FePartnerTerminalStoreConverter.toPO(entity));
    }

    private LambdaQueryWrapper<FePartnerTerminalStorePO> buildWrapper(FePartnerTerminalStoreQuery query,
                                                                      List<Long> scopePartnerIds) {
        LambdaQueryWrapper<FePartnerTerminalStorePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerTerminalStorePO::getDelFlag, NOT_DELETED);
        wrapper.in(scopePartnerIds != null, FePartnerTerminalStorePO::getPartnerId, scopePartnerIds);
        if (query == null) {
            return wrapper;
        }
        wrapper.eq(query.getPartnerId() != null, FePartnerTerminalStorePO::getPartnerId, query.getPartnerId())
                .eq(StringUtils.isNotBlank(query.getType()), FePartnerTerminalStorePO::getType, query.getType())
                .eq(StringUtils.isNotBlank(query.getStatus()), FePartnerTerminalStorePO::getStatus, query.getStatus())
                .and(StringUtils.isNotBlank(query.getKeyword()), w -> w
                        .like(FePartnerTerminalStorePO::getStoreNo, query.getKeyword())
                        .or().like(FePartnerTerminalStorePO::getName, query.getKeyword())
                        .or().like(FePartnerTerminalStorePO::getCity, query.getKeyword()));
        return wrapper;
    }
}