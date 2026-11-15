package org.flowengine.partner.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerQualityCheck;
import org.flowengine.partner.domain.repository.FePartnerQualityCheckRepository;
import org.flowengine.partner.infrastructure.persistence.FePartnerQualityCheckPO;
import org.flowengine.partner.infrastructure.persistence.converter.FePartnerQualityCheckConverter;
import org.flowengine.partner.infrastructure.persistence.mapper.FePartnerQualityCheckMapper;
import org.flowengine.partner.infrastructure.repository.support.PartnerSortSupport;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 质检记录仓储实现（LambdaQueryWrapper，零 XML、零裸 SQL；逻辑删显式 del_flag）。
 */
@Repository
@RequiredArgsConstructor
public class FePartnerQualityCheckRepositoryImpl implements FePartnerQualityCheckRepository {

    private static final Map<String, SFunction<FePartnerQualityCheckPO, ?>> SORT_WHITELIST = new LinkedHashMap<>();

    static {
        SORT_WHITELIST.put("checkedAt", FePartnerQualityCheckPO::getCheckedAt);
        SORT_WHITELIST.put("result", FePartnerQualityCheckPO::getResult);
        SORT_WHITELIST.put("inspectedQty", FePartnerQualityCheckPO::getInspectedQty);
    }

    private final FePartnerQualityCheckMapper mapper;

    @Override
    public PageResult<FePartnerQualityCheck> page(Integer pageNum, Integer pageSize, Long ownerId, Long deptId,
                                                  Long poId, Long asnId, Long partnerId, String result,
                                                  String sort, String orderDirection) {
        LambdaQueryWrapper<FePartnerQualityCheckPO> wrapper = new LambdaQueryWrapper<FePartnerQualityCheckPO>()
            .eq(FePartnerQualityCheckPO::getDelFlag, "0")
            .eq(ownerId != null, FePartnerQualityCheckPO::getOwnerId, ownerId)
            .eq(deptId != null, FePartnerQualityCheckPO::getDeptId, deptId)
            .eq(poId != null, FePartnerQualityCheckPO::getPoId, poId)
            .eq(asnId != null, FePartnerQualityCheckPO::getAsnId, asnId)
            .eq(partnerId != null, FePartnerQualityCheckPO::getPartnerId, partnerId)
            .eq(result != null && !result.isBlank(), FePartnerQualityCheckPO::getResult, result);
        PartnerSortSupport.apply(wrapper, sort, orderDirection, SORT_WHITELIST,
            FePartnerQualityCheckPO::getId, FePartnerQualityCheckPO::getCheckedAt);
        IPage<FePartnerQualityCheckPO> page = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        List<FePartnerQualityCheck> rows = page.getRecords().stream().map(FePartnerQualityCheckConverter::toDomain).toList();
        return PageResult.of(rows, page.getTotal(), pageNum, pageSize);
    }

    @Override
    public List<FePartnerQualityCheck> selectByPoId(Long poId) {
        if (poId == null) {
            return List.of();
        }
        return mapper.selectList(new LambdaQueryWrapper<FePartnerQualityCheckPO>()
                .eq(FePartnerQualityCheckPO::getPoId, poId)
                .eq(FePartnerQualityCheckPO::getDelFlag, "0")
                .orderByDesc(FePartnerQualityCheckPO::getCheckedAt)
                .orderByDesc(FePartnerQualityCheckPO::getId))
            .stream().map(FePartnerQualityCheckConverter::toDomain).toList();
    }

    @Override
    public List<FePartnerQualityCheck> selectByAsnId(Long asnId) {
        if (asnId == null) {
            return List.of();
        }
        return mapper.selectList(new LambdaQueryWrapper<FePartnerQualityCheckPO>()
                .eq(FePartnerQualityCheckPO::getAsnId, asnId)
                .eq(FePartnerQualityCheckPO::getDelFlag, "0")
                .orderByDesc(FePartnerQualityCheckPO::getCheckedAt)
                .orderByDesc(FePartnerQualityCheckPO::getId))
            .stream().map(FePartnerQualityCheckConverter::toDomain).toList();
    }

    @Override
    public FePartnerQualityCheck selectById(Long id) {
        if (id == null) {
            return null;
        }
        FePartnerQualityCheckPO po = mapper.selectOne(new LambdaQueryWrapper<FePartnerQualityCheckPO>()
            .eq(FePartnerQualityCheckPO::getId, id)
            .eq(FePartnerQualityCheckPO::getDelFlag, "0"));
        return FePartnerQualityCheckConverter.toDomain(po);
    }

    @Override
    public Long insert(FePartnerQualityCheck check) {
        FePartnerQualityCheckPO po = FePartnerQualityCheckConverter.toPO(check);
        mapper.insert(po);
        return po.getId();
    }

    @Override
    public int update(FePartnerQualityCheck check) {
        return mapper.updateById(FePartnerQualityCheckConverter.toPO(check));
    }

    @Override
    public int deleteByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        return mapper.update(null, new LambdaUpdateWrapper<FePartnerQualityCheckPO>()
            .set(FePartnerQualityCheckPO::getDelFlag, "1")
            .in(FePartnerQualityCheckPO::getId, ids)
            .eq(FePartnerQualityCheckPO::getDelFlag, "0"));
    }

    @Override
    public int deleteByPoId(Long poId) {
        if (poId == null) {
            return 0;
        }
        return mapper.update(null, new LambdaUpdateWrapper<FePartnerQualityCheckPO>()
            .set(FePartnerQualityCheckPO::getDelFlag, "1")
            .eq(FePartnerQualityCheckPO::getPoId, poId)
            .eq(FePartnerQualityCheckPO::getDelFlag, "0"));
    }

    @Override
    public int deleteByAsnId(Long asnId) {
        if (asnId == null) {
            return 0;
        }
        return mapper.update(null, new LambdaUpdateWrapper<FePartnerQualityCheckPO>()
            .set(FePartnerQualityCheckPO::getDelFlag, "1")
            .eq(FePartnerQualityCheckPO::getAsnId, asnId)
            .eq(FePartnerQualityCheckPO::getDelFlag, "0"));
    }
}
