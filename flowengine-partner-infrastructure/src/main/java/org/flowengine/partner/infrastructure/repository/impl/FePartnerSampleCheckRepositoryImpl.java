package org.flowengine.partner.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerSampleCheck;
import org.flowengine.partner.domain.repository.FePartnerSampleCheckRepository;
import org.flowengine.partner.infrastructure.persistence.FePartnerSampleCheckPO;
import org.flowengine.partner.infrastructure.persistence.converter.FePartnerSampleCheckConverter;
import org.flowengine.partner.infrastructure.persistence.mapper.FePartnerSampleCheckMapper;
import org.flowengine.partner.infrastructure.repository.support.PartnerSortSupport;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 样品验证仓储实现（LambdaQueryWrapper，零 XML、零裸 SQL；逻辑删显式 del_flag）。
 * owner/dept 范围过滤值由应用服务经 PartnerDataScopeResolver 收敛后传入。
 * keyword 对 sampleNo/name/submittedBy 做 OR 模糊（demo samples.vue 关键词口径）。
 */
@Repository
@RequiredArgsConstructor
public class FePartnerSampleCheckRepositoryImpl implements FePartnerSampleCheckRepository {

    private static final Map<String, SFunction<FePartnerSampleCheckPO, ?>> SORT_WHITELIST = new LinkedHashMap<>();

    static {
        SORT_WHITELIST.put("sampleNo", FePartnerSampleCheckPO::getSampleNo);
        SORT_WHITELIST.put("submittedAt", FePartnerSampleCheckPO::getSubmittedAt);
        SORT_WHITELIST.put("round", FePartnerSampleCheckPO::getRound);
        SORT_WHITELIST.put("status", FePartnerSampleCheckPO::getStatus);
        SORT_WHITELIST.put("quantity", FePartnerSampleCheckPO::getQuantity);
    }

    private final FePartnerSampleCheckMapper mapper;

    @Override
    public PageResult<FePartnerSampleCheck> page(Integer pageNum, Integer pageSize, Long ownerId, Long deptId,
                                                 String sampleNo, Long partnerId, String category, String status,
                                                 String keyword, String sort, String orderDirection) {
        LambdaQueryWrapper<FePartnerSampleCheckPO> wrapper = baseWrapper(ownerId, deptId)
            .like(sampleNo != null && !sampleNo.isBlank(), FePartnerSampleCheckPO::getSampleNo, sampleNo)
            .eq(partnerId != null, FePartnerSampleCheckPO::getPartnerId, partnerId)
            .eq(category != null && !category.isBlank(), FePartnerSampleCheckPO::getCategory, category)
            .eq(status != null && !status.isBlank(), FePartnerSampleCheckPO::getStatus, status)
            .and(keyword != null && !keyword.isBlank(), w -> w
                .like(FePartnerSampleCheckPO::getSampleNo, keyword)
                .or().like(FePartnerSampleCheckPO::getName, keyword)
                .or().like(FePartnerSampleCheckPO::getSubmittedBy, keyword));
        PartnerSortSupport.apply(wrapper, sort, orderDirection, SORT_WHITELIST,
            FePartnerSampleCheckPO::getId, FePartnerSampleCheckPO::getSubmittedAt);
        IPage<FePartnerSampleCheckPO> page = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        List<FePartnerSampleCheck> rows = page.getRecords().stream().map(FePartnerSampleCheckConverter::toDomain).toList();
        return PageResult.of(rows, page.getTotal(), pageNum, pageSize);
    }

    @Override
    public FePartnerSampleCheck selectById(Long id) {
        if (id == null) {
            return null;
        }
        FePartnerSampleCheckPO po = mapper.selectOne(new LambdaQueryWrapper<FePartnerSampleCheckPO>()
            .eq(FePartnerSampleCheckPO::getId, id)
            .eq(FePartnerSampleCheckPO::getDelFlag, "0"));
        return FePartnerSampleCheckConverter.toDomain(po);
    }

    @Override
    public int countBySampleNo(String sampleNo) {
        // sampleNo 为 null 时统计全部有效行（系统编号用）；eq(col, null) 会生成 = NULL 恒不命中
        Long count = mapper.selectCount(new LambdaQueryWrapper<FePartnerSampleCheckPO>()
            .eq(sampleNo != null, FePartnerSampleCheckPO::getSampleNo, sampleNo)
            .eq(FePartnerSampleCheckPO::getDelFlag, "0"));
        return count == null ? 0 : count.intValue();
    }

    @Override
    public List<FePartnerSampleCheck> selectByScope(Long ownerId, Long deptId) {
        List<FePartnerSampleCheckPO> list = mapper.selectList(baseWrapper(ownerId, deptId)
            .orderByDesc(FePartnerSampleCheckPO::getSubmittedAt)
            .orderByAsc(FePartnerSampleCheckPO::getId));
        return list.stream().map(FePartnerSampleCheckConverter::toDomain).toList();
    }

    @Override
    public Long insert(FePartnerSampleCheck entity) {
        FePartnerSampleCheckPO persisted = FePartnerSampleCheckConverter.toPO(entity);
        mapper.insert(persisted);
        return persisted.getId();
    }

    @Override
    public int update(FePartnerSampleCheck entity) {
        return mapper.updateById(FePartnerSampleCheckConverter.toPO(entity));
    }

    @Override
    public int deleteByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        return mapper.update(null, new LambdaUpdateWrapper<FePartnerSampleCheckPO>()
            .set(FePartnerSampleCheckPO::getDelFlag, "1")
            .in(FePartnerSampleCheckPO::getId, ids)
            .eq(FePartnerSampleCheckPO::getDelFlag, "0"));
    }

    private LambdaQueryWrapper<FePartnerSampleCheckPO> baseWrapper(Long ownerId, Long deptId) {
        return new LambdaQueryWrapper<FePartnerSampleCheckPO>()
            .eq(FePartnerSampleCheckPO::getDelFlag, "0")
            .eq(ownerId != null, FePartnerSampleCheckPO::getOwnerId, ownerId)
            .eq(deptId != null, FePartnerSampleCheckPO::getDeptId, deptId);
    }
}