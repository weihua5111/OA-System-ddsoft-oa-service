package org.flowengine.partner.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerLead;
import org.flowengine.partner.domain.query.FePartnerLeadQuery;
import org.flowengine.partner.domain.repository.FePartnerLeadRepository;
import org.flowengine.partner.infrastructure.persistence.FePartnerLeadPO;
import org.flowengine.partner.infrastructure.persistence.converter.FePartnerLeadConverter;
import org.flowengine.partner.infrastructure.persistence.mapper.FePartnerLeadMapper;
import org.flowengine.partner.infrastructure.repository.support.PartnerSortSupport;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Map;

/**
 * 线索仓储实现（LambdaQueryWrapper，零 XML、零裸 SQL；逻辑删显式 del_flag）。
 * 20261116-chenweihua：keyword 对 company/leadNo/contact 三列 OR 模糊；
 * owner/dept 范围过滤值由应用服务经 PartnerDataScopeResolver 收敛后传入。
 */
@RequiredArgsConstructor
@Repository
public class FePartnerLeadRepositoryImpl implements FePartnerLeadRepository {

    private final FePartnerLeadMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    private static final Map<String, SFunction<FePartnerLeadPO, ?>> SORT_WHITELIST = Map.ofEntries(
            Map.entry("leadNo", FePartnerLeadPO::getLeadNo),
            Map.entry("company", FePartnerLeadPO::getCompany),
            Map.entry("contact", FePartnerLeadPO::getContact),
            Map.entry("status", FePartnerLeadPO::getStatus),
            Map.entry("source", FePartnerLeadPO::getSource),
            Map.entry("region", FePartnerLeadPO::getRegion),
            Map.entry("intentLine", FePartnerLeadPO::getIntentLine),
            Map.entry("createdAt", FePartnerLeadPO::getCreatedAt),
            Map.entry("createTime", FePartnerLeadPO::getCreateTime)
    );

    @Override
    public PageResult<FePartnerLead> selectPage(int pageNum, int pageSize, FePartnerLeadQuery query) {
        String keyword = query.getKeyword();
        LambdaQueryWrapper<FePartnerLeadPO> wrapper = new LambdaQueryWrapper<FePartnerLeadPO>()
                .eq(FePartnerLeadPO::getDelFlag, NOT_DELETED)
                .eq(query.getOwnerId() != null, FePartnerLeadPO::getOwnerId, query.getOwnerId())
                .eq(query.getDeptId() != null, FePartnerLeadPO::getDeptId, query.getDeptId())
                .eq(StringUtils.isNotBlank(query.getStatus()), FePartnerLeadPO::getStatus, query.getStatus())
                .eq(StringUtils.isNotBlank(query.getSource()), FePartnerLeadPO::getSource, query.getSource())
                .eq(StringUtils.isNotBlank(query.getRegion()), FePartnerLeadPO::getRegion, query.getRegion())
                .eq(StringUtils.isNotBlank(query.getIntentLine()), FePartnerLeadPO::getIntentLine, query.getIntentLine())
                .and(StringUtils.isNotBlank(keyword), w -> w
                        .like(FePartnerLeadPO::getCompany, keyword)
                        .or().like(FePartnerLeadPO::getLeadNo, keyword)
                        .or().like(FePartnerLeadPO::getContact, keyword));
        PartnerSortSupport.apply(wrapper, query.getSort(), query.getOrderDirection(), SORT_WHITELIST,
                FePartnerLeadPO::getId, FePartnerLeadPO::getCreateTime);
        Page<FePartnerLeadPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FePartnerLeadConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public FePartnerLead selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FePartnerLeadPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerLeadPO::getId, id)
                .eq(FePartnerLeadPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FePartnerLeadConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public Long insert(FePartnerLead entity) {
        FePartnerLeadPO po = FePartnerLeadConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int update(FePartnerLead entity) {
        return mapper.updateById(FePartnerLeadConverter.toPO(entity));
    }

    @Override
    public int deleteByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<FePartnerLeadPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(FePartnerLeadPO::getId, ids)
                .eq(FePartnerLeadPO::getDelFlag, NOT_DELETED)
                .set(FePartnerLeadPO::getDelFlag, DELETED)
                .set(FePartnerLeadPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }
}