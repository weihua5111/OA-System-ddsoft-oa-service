package org.flowengine.indicator.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.indicator.domain.model.IndOrgFlat;
import org.flowengine.indicator.domain.repository.IndOrgRepository;
import org.flowengine.indicator.infrastructure.mapper.IndOrgMapper;
import org.flowengine.indicator.infrastructure.persistence.IndOrgPO;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 20261115-chenweihua
 * 组织树仓储实现。ind_org 无 del_flag（组织不逻辑删），按 sort_no 升序返回平铺行。
 */
@RequiredArgsConstructor
@Repository
public class IndOrgRepositoryImpl implements IndOrgRepository {

    private final IndOrgMapper mapper;

    @Override
    public List<IndOrgFlat> findAll() {
        LambdaQueryWrapper<IndOrgPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.orderByAsc(IndOrgPO::getSortNo).orderByAsc(IndOrgPO::getId);
        return mapper.selectList(wrapper).stream().map(po -> {
            IndOrgFlat flat = new IndOrgFlat();
            flat.setId(po.getId());
            flat.setName(po.getName());
            flat.setLevel(po.getLevel() != null ? po.getLevel() : 1);
            flat.setParentId(po.getParentId());
            flat.setSortNo(po.getSortNo() != null ? po.getSortNo() : 0);
            return flat;
        }).toList();
    }
}