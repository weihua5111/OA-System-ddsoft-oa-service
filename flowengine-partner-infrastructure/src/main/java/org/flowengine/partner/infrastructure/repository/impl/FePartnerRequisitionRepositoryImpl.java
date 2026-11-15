package org.flowengine.partner.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerRequisition;
import org.flowengine.partner.domain.repository.FePartnerRequisitionRepository;
import org.flowengine.partner.infrastructure.persistence.FePartnerRequisitionPO;
import org.flowengine.partner.infrastructure.persistence.converter.FePartnerRequisitionConverter;
import org.flowengine.partner.infrastructure.persistence.mapper.FePartnerRequisitionMapper;
import org.flowengine.partner.infrastructure.repository.support.PartnerSortSupport;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 请购单仓储实现（LambdaQueryWrapper，零 XML、零裸 SQL；逻辑删显式 del_flag）。
 * owner/dept 范围过滤值由应用服务经 PartnerDataScopeResolver 收敛后传入。
 */
@Repository
@RequiredArgsConstructor
public class FePartnerRequisitionRepositoryImpl implements FePartnerRequisitionRepository {

    private static final Map<String, SFunction<FePartnerRequisitionPO, ?>> SORT_WHITELIST = new LinkedHashMap<>();

    static {
        SORT_WHITELIST.put("reqNo", FePartnerRequisitionPO::getReqNo);
        SORT_WHITELIST.put("dept", FePartnerRequisitionPO::getDept);
        SORT_WHITELIST.put("material", FePartnerRequisitionPO::getMaterial);
        SORT_WHITELIST.put("needDate", FePartnerRequisitionPO::getNeedDate);
        SORT_WHITELIST.put("budget", FePartnerRequisitionPO::getBudget);
    }

    private final FePartnerRequisitionMapper mapper;

    @Override
    public PageResult<FePartnerRequisition> page(Integer pageNum, Integer pageSize, Long ownerId, Long deptId,
                                                 String reqNo, String dept, String material, String status,
                                                 String sort, String orderDirection) {
        LambdaQueryWrapper<FePartnerRequisitionPO> wrapper = new LambdaQueryWrapper<FePartnerRequisitionPO>()
            .eq(FePartnerRequisitionPO::getDelFlag, "0")
            .eq(ownerId != null, FePartnerRequisitionPO::getOwnerId, ownerId)
            .eq(deptId != null, FePartnerRequisitionPO::getDeptId, deptId)
            .like(reqNo != null && !reqNo.isBlank(), FePartnerRequisitionPO::getReqNo, reqNo)
            .like(dept != null && !dept.isBlank(), FePartnerRequisitionPO::getDept, dept)
            .like(material != null && !material.isBlank(), FePartnerRequisitionPO::getMaterial, material)
            .eq(status != null && !status.isBlank(), FePartnerRequisitionPO::getStatus, status);
        PartnerSortSupport.apply(wrapper, sort, orderDirection, SORT_WHITELIST,
            FePartnerRequisitionPO::getId, FePartnerRequisitionPO::getNeedDate);
        IPage<FePartnerRequisitionPO> page = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        List<FePartnerRequisition> rows = page.getRecords().stream().map(FePartnerRequisitionConverter::toDomain).toList();
        return PageResult.of(rows, page.getTotal(), pageNum, pageSize);
    }

    @Override
    public FePartnerRequisition selectById(Long id) {
        if (id == null) {
            return null;
        }
        FePartnerRequisitionPO po = mapper.selectOne(new LambdaQueryWrapper<FePartnerRequisitionPO>()
            .eq(FePartnerRequisitionPO::getId, id)
            .eq(FePartnerRequisitionPO::getDelFlag, "0"));
        return FePartnerRequisitionConverter.toDomain(po);
    }

    @Override
    public int countByReqNo(String reqNo) {
        // reqNo 为 null 时统计全部有效行（系统编号用）；eq(col, null) 会生成 = NULL 恒不命中
        Long count = mapper.selectCount(new LambdaQueryWrapper<FePartnerRequisitionPO>()
            .eq(reqNo != null, FePartnerRequisitionPO::getReqNo, reqNo)
            .eq(FePartnerRequisitionPO::getDelFlag, "0"));
        return count == null ? 0 : count.intValue();
    }

    @Override
    public Long insert(FePartnerRequisition entity) {
        FePartnerRequisitionPO persisted = FePartnerRequisitionConverter.toPO(entity);
        mapper.insert(persisted);
        return persisted.getId();
    }

    @Override
    public int update(FePartnerRequisition entity) {
        return mapper.updateById(FePartnerRequisitionConverter.toPO(entity));
    }

    @Override
    public int deleteByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        return mapper.update(null, new LambdaUpdateWrapper<FePartnerRequisitionPO>()
            .set(FePartnerRequisitionPO::getDelFlag, "1")
            .in(FePartnerRequisitionPO::getId, ids)
            .eq(FePartnerRequisitionPO::getDelFlag, "0"));
    }
}