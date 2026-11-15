package org.flowengine.partner.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerOrderChange;
import org.flowengine.partner.domain.repository.FePartnerOrderChangeRepository;
import org.flowengine.partner.infrastructure.persistence.FePartnerOrderChangePO;
import org.flowengine.partner.infrastructure.persistence.converter.FePartnerOrderChangeConverter;
import org.flowengine.partner.infrastructure.persistence.mapper.FePartnerOrderChangeMapper;
import org.flowengine.partner.infrastructure.repository.support.PartnerSortSupport;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 订单变更申请仓储实现（LambdaQueryWrapper，零 XML、零裸 SQL；逻辑删显式 del_flag）。
 */
@Repository
@RequiredArgsConstructor
public class FePartnerOrderChangeRepositoryImpl implements FePartnerOrderChangeRepository {

    private static final Map<String, SFunction<FePartnerOrderChangePO, ?>> SORT_WHITELIST = new LinkedHashMap<>();

    static {
        SORT_WHITELIST.put("appliedAt", FePartnerOrderChangePO::getAppliedAt);
        SORT_WHITELIST.put("status", FePartnerOrderChangePO::getStatus);
        SORT_WHITELIST.put("type", FePartnerOrderChangePO::getType);
    }

    private final FePartnerOrderChangeMapper mapper;

    @Override
    public PageResult<FePartnerOrderChange> page(Integer pageNum, Integer pageSize, Long ownerId, Long deptId,
                                                 Long poId, String type, String status,
                                                 String sort, String orderDirection) {
        LambdaQueryWrapper<FePartnerOrderChangePO> wrapper = new LambdaQueryWrapper<FePartnerOrderChangePO>()
            .eq(FePartnerOrderChangePO::getDelFlag, "0")
            .eq(ownerId != null, FePartnerOrderChangePO::getOwnerId, ownerId)
            .eq(deptId != null, FePartnerOrderChangePO::getDeptId, deptId)
            .eq(poId != null, FePartnerOrderChangePO::getPoId, poId)
            .eq(type != null && !type.isBlank(), FePartnerOrderChangePO::getType, type)
            .eq(status != null && !status.isBlank(), FePartnerOrderChangePO::getStatus, status);
        PartnerSortSupport.apply(wrapper, sort, orderDirection, SORT_WHITELIST,
            FePartnerOrderChangePO::getId, FePartnerOrderChangePO::getAppliedAt);
        IPage<FePartnerOrderChangePO> page = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        List<FePartnerOrderChange> rows = page.getRecords().stream().map(FePartnerOrderChangeConverter::toDomain).toList();
        return PageResult.of(rows, page.getTotal(), pageNum, pageSize);
    }

    @Override
    public List<FePartnerOrderChange> selectByPoId(Long poId) {
        if (poId == null) {
            return List.of();
        }
        return mapper.selectList(new LambdaQueryWrapper<FePartnerOrderChangePO>()
                .eq(FePartnerOrderChangePO::getPoId, poId)
                .eq(FePartnerOrderChangePO::getDelFlag, "0")
                .orderByDesc(FePartnerOrderChangePO::getAppliedAt)
                .orderByDesc(FePartnerOrderChangePO::getId))
            .stream().map(FePartnerOrderChangeConverter::toDomain).toList();
    }

    @Override
    public FePartnerOrderChange selectById(Long id) {
        if (id == null) {
            return null;
        }
        FePartnerOrderChangePO po = mapper.selectOne(new LambdaQueryWrapper<FePartnerOrderChangePO>()
            .eq(FePartnerOrderChangePO::getId, id)
            .eq(FePartnerOrderChangePO::getDelFlag, "0"));
        return FePartnerOrderChangeConverter.toDomain(po);
    }

    @Override
    public Long insert(FePartnerOrderChange change) {
        FePartnerOrderChangePO po = FePartnerOrderChangeConverter.toPO(change);
        mapper.insert(po);
        return po.getId();
    }

    @Override
    public int update(FePartnerOrderChange change) {
        return mapper.updateById(FePartnerOrderChangeConverter.toPO(change));
    }

    @Override
    public int deleteByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        return mapper.update(null, new LambdaUpdateWrapper<FePartnerOrderChangePO>()
            .set(FePartnerOrderChangePO::getDelFlag, "1")
            .in(FePartnerOrderChangePO::getId, ids)
            .eq(FePartnerOrderChangePO::getDelFlag, "0"));
    }

    @Override
    public int deleteByPoId(Long poId) {
        if (poId == null) {
            return 0;
        }
        return mapper.update(null, new LambdaUpdateWrapper<FePartnerOrderChangePO>()
            .set(FePartnerOrderChangePO::getDelFlag, "1")
            .eq(FePartnerOrderChangePO::getPoId, poId)
            .eq(FePartnerOrderChangePO::getDelFlag, "0"));
    }
}
