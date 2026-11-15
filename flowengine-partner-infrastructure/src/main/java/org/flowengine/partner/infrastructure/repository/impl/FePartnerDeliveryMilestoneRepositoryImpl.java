package org.flowengine.partner.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerDeliveryMilestone;
import org.flowengine.partner.domain.repository.FePartnerDeliveryMilestoneRepository;
import org.flowengine.partner.infrastructure.persistence.FePartnerDeliveryMilestonePO;
import org.flowengine.partner.infrastructure.persistence.converter.FePartnerDeliveryMilestoneConverter;
import org.flowengine.partner.infrastructure.persistence.mapper.FePartnerDeliveryMilestoneMapper;
import org.flowengine.partner.infrastructure.repository.support.PartnerSortSupport;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 交付里程碑仓储实现（LambdaQueryWrapper，零 XML、零裸 SQL；逻辑删显式 del_flag）。
 */
@Repository
@RequiredArgsConstructor
public class FePartnerDeliveryMilestoneRepositoryImpl implements FePartnerDeliveryMilestoneRepository {

    private static final Map<String, SFunction<FePartnerDeliveryMilestonePO, ?>> SORT_WHITELIST = new LinkedHashMap<>();

    static {
        SORT_WHITELIST.put("planDate", FePartnerDeliveryMilestonePO::getPlanDate);
        SORT_WHITELIST.put("actualDate", FePartnerDeliveryMilestonePO::getActualDate);
        SORT_WHITELIST.put("status", FePartnerDeliveryMilestonePO::getStatus);
        SORT_WHITELIST.put("name", FePartnerDeliveryMilestonePO::getName);
    }

    private final FePartnerDeliveryMilestoneMapper mapper;

    @Override
    public PageResult<FePartnerDeliveryMilestone> page(Integer pageNum, Integer pageSize, Long ownerId, Long deptId,
                                                       Long poId, String status, String name,
                                                       String sort, String orderDirection) {
        LambdaQueryWrapper<FePartnerDeliveryMilestonePO> wrapper = new LambdaQueryWrapper<FePartnerDeliveryMilestonePO>()
            .eq(FePartnerDeliveryMilestonePO::getDelFlag, "0")
            .eq(ownerId != null, FePartnerDeliveryMilestonePO::getOwnerId, ownerId)
            .eq(deptId != null, FePartnerDeliveryMilestonePO::getDeptId, deptId)
            .eq(poId != null, FePartnerDeliveryMilestonePO::getPoId, poId)
            .eq(status != null && !status.isBlank(), FePartnerDeliveryMilestonePO::getStatus, status)
            .like(name != null && !name.isBlank(), FePartnerDeliveryMilestonePO::getName, name);
        PartnerSortSupport.apply(wrapper, sort, orderDirection, SORT_WHITELIST,
            FePartnerDeliveryMilestonePO::getId, FePartnerDeliveryMilestonePO::getPlanDate);
        IPage<FePartnerDeliveryMilestonePO> page = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        List<FePartnerDeliveryMilestone> rows = page.getRecords().stream().map(FePartnerDeliveryMilestoneConverter::toDomain).toList();
        return PageResult.of(rows, page.getTotal(), pageNum, pageSize);
    }

    @Override
    public List<FePartnerDeliveryMilestone> selectByPoId(Long poId) {
        if (poId == null) {
            return List.of();
        }
        return mapper.selectList(new LambdaQueryWrapper<FePartnerDeliveryMilestonePO>()
                .eq(FePartnerDeliveryMilestonePO::getPoId, poId)
                .eq(FePartnerDeliveryMilestonePO::getDelFlag, "0")
                .orderByAsc(FePartnerDeliveryMilestonePO::getPlanDate)
                .orderByAsc(FePartnerDeliveryMilestonePO::getId))
            .stream().map(FePartnerDeliveryMilestoneConverter::toDomain).toList();
    }

    @Override
    public FePartnerDeliveryMilestone selectById(Long id) {
        if (id == null) {
            return null;
        }
        FePartnerDeliveryMilestonePO po = mapper.selectOne(new LambdaQueryWrapper<FePartnerDeliveryMilestonePO>()
            .eq(FePartnerDeliveryMilestonePO::getId, id)
            .eq(FePartnerDeliveryMilestonePO::getDelFlag, "0"));
        return FePartnerDeliveryMilestoneConverter.toDomain(po);
    }

    @Override
    public Long insert(FePartnerDeliveryMilestone milestone) {
        FePartnerDeliveryMilestonePO po = FePartnerDeliveryMilestoneConverter.toPO(milestone);
        mapper.insert(po);
        return po.getId();
    }

    @Override
    public int update(FePartnerDeliveryMilestone milestone) {
        return mapper.updateById(FePartnerDeliveryMilestoneConverter.toPO(milestone));
    }

    @Override
    public int deleteByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        return mapper.update(null, new LambdaUpdateWrapper<FePartnerDeliveryMilestonePO>()
            .set(FePartnerDeliveryMilestonePO::getDelFlag, "1")
            .in(FePartnerDeliveryMilestonePO::getId, ids)
            .eq(FePartnerDeliveryMilestonePO::getDelFlag, "0"));
    }

    @Override
    public int deleteByPoId(Long poId) {
        if (poId == null) {
            return 0;
        }
        return mapper.update(null, new LambdaUpdateWrapper<FePartnerDeliveryMilestonePO>()
            .set(FePartnerDeliveryMilestonePO::getDelFlag, "1")
            .eq(FePartnerDeliveryMilestonePO::getPoId, poId)
            .eq(FePartnerDeliveryMilestonePO::getDelFlag, "0"));
    }
}
