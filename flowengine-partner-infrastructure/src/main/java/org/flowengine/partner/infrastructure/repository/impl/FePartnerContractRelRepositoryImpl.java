package org.flowengine.partner.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerContractRel;
import org.flowengine.partner.domain.query.FePartnerContractRelQuery;
import org.flowengine.partner.domain.repository.FePartnerContractRelRepository;
import org.flowengine.partner.infrastructure.mapper.FePartnerContractRelMapper;
import org.flowengine.partner.infrastructure.persistence.FePartnerContractRelPO;
import org.flowengine.partner.infrastructure.persistence.converter.FePartnerContractRelConverter;
import org.flowengine.partner.infrastructure.repository.support.PartnerSortSupport;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 伙伴合同/客户关联仓储实现。
 * 20261115-chenweihua：显式 del_flag 条件与显式逻辑删除（不加 @TableLogic）。
 * 列表收敛 partner_id IN (可访问伙伴集合)：scopePartnerIds 为 null 时不收敛（超管 all）。
 */
@RequiredArgsConstructor
@Repository
public class FePartnerContractRelRepositoryImpl implements FePartnerContractRelRepository {

    private final FePartnerContractRelMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    private static final Map<String, SFunction<FePartnerContractRelPO, ?>> SORT_WHITELIST = Map.ofEntries(
            Map.entry("contractNo", FePartnerContractRelPO::getContractNo),
            Map.entry("signDate", FePartnerContractRelPO::getSignDate),
            Map.entry("expireDate", FePartnerContractRelPO::getExpireDate),
            Map.entry("createTime", FePartnerContractRelPO::getCreateTime)
    );

    @Override
    public FePartnerContractRel selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FePartnerContractRelPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerContractRelPO::getId, id)
                .eq(FePartnerContractRelPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FePartnerContractRelConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public PageResult<FePartnerContractRel> selectPage(int pageNum, int pageSize, FePartnerContractRelQuery query,
                                                       List<Long> scopePartnerIds) {
        LambdaQueryWrapper<FePartnerContractRelPO> wrapper = buildWrapper(query, scopePartnerIds);
        PartnerSortSupport.apply(wrapper, query == null ? null : query.getSort(),
                query == null ? null : query.getOrderDirection(), SORT_WHITELIST,
                FePartnerContractRelPO::getId, FePartnerContractRelPO::getCreateTime);
        Page<FePartnerContractRelPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FePartnerContractRelConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public Long insert(FePartnerContractRel entity) {
        FePartnerContractRelPO po = FePartnerContractRelConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int update(FePartnerContractRel entity) {
        return mapper.updateById(FePartnerContractRelConverter.toPO(entity));
    }

    @Override
    public int deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<FePartnerContractRelPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(FePartnerContractRelPO::getId, ids)
                .eq(FePartnerContractRelPO::getDelFlag, NOT_DELETED)
                .set(FePartnerContractRelPO::getDelFlag, DELETED)
                .set(FePartnerContractRelPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public List<FePartnerContractRel> selectByPartnerId(Long partnerId) {
        if (partnerId == null) {
            return List.of();
        }
        LambdaQueryWrapper<FePartnerContractRelPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerContractRelPO::getPartnerId, partnerId)
                .eq(FePartnerContractRelPO::getDelFlag, NOT_DELETED)
                .orderByAsc(FePartnerContractRelPO::getCreateTime)
                .orderByAsc(FePartnerContractRelPO::getId);
        return mapper.selectList(wrapper).stream().map(FePartnerContractRelConverter::toDomain).toList();
    }

    @Override
    public int reassignPartnerId(Long fromPartnerId, Long toPartnerId) {
        if (fromPartnerId == null || toPartnerId == null || fromPartnerId.equals(toPartnerId)) {
            return 0;
        }
        LambdaUpdateWrapper<FePartnerContractRelPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FePartnerContractRelPO::getPartnerId, fromPartnerId)
                .eq(FePartnerContractRelPO::getDelFlag, NOT_DELETED)
                .set(FePartnerContractRelPO::getPartnerId, toPartnerId)
                .set(FePartnerContractRelPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    private LambdaQueryWrapper<FePartnerContractRelPO> buildWrapper(FePartnerContractRelQuery query,
                                                                    List<Long> scopePartnerIds) {
        LambdaQueryWrapper<FePartnerContractRelPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerContractRelPO::getDelFlag, NOT_DELETED);
        wrapper.in(scopePartnerIds != null, FePartnerContractRelPO::getPartnerId, scopePartnerIds);
        if (query == null) {
            return wrapper;
        }
        wrapper.eq(query.getPartnerId() != null, FePartnerContractRelPO::getPartnerId, query.getPartnerId())
                .eq(StringUtils.isNotBlank(query.getContractType()), FePartnerContractRelPO::getContractType, query.getContractType())
                .eq(StringUtils.isNotBlank(query.getStatus()), FePartnerContractRelPO::getStatus, query.getStatus())
                .and(StringUtils.isNotBlank(query.getKeyword()), w -> w
                        .like(FePartnerContractRelPO::getContractNo, query.getKeyword())
                        .or().like(FePartnerContractRelPO::getContractName, query.getKeyword()));
        return wrapper;
    }
}
