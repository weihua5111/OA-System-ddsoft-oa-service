package org.flowengine.partner.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerPosImport;
import org.flowengine.partner.domain.query.FePartnerPosImportQuery;
import org.flowengine.partner.domain.repository.FePartnerPosImportRepository;
import org.flowengine.partner.infrastructure.persistence.FePartnerPosImportPO;
import org.flowengine.partner.infrastructure.persistence.converter.FePartnerPosImportConverter;
import org.flowengine.partner.infrastructure.persistence.mapper.FePartnerPosImportMapper;
import org.flowengine.partner.infrastructure.repository.support.PartnerSortSupport;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Map;

/**
 * POS 导入记录仓储实现（LambdaQueryWrapper，零 XML、零裸 SQL；逻辑删显式 del_flag）。
 * 20261116-chenweihua：owner/dept 范围过滤值由应用服务经 PartnerDataScopeResolver 收敛后传入。
 */
@RequiredArgsConstructor
@Repository
public class FePartnerPosImportRepositoryImpl implements FePartnerPosImportRepository {

    private final FePartnerPosImportMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    private static final Map<String, SFunction<FePartnerPosImportPO, ?>> SORT_WHITELIST = Map.ofEntries(
            Map.entry("partnerId", FePartnerPosImportPO::getPartnerId),
            Map.entry("period", FePartnerPosImportPO::getPeriod),
            Map.entry("fileName", FePartnerPosImportPO::getFileName),
            Map.entry("totalRows", FePartnerPosImportPO::getTotalRows),
            Map.entry("successRows", FePartnerPosImportPO::getSuccessRows),
            Map.entry("errorRows", FePartnerPosImportPO::getErrorRows),
            Map.entry("status", FePartnerPosImportPO::getStatus),
            Map.entry("importTime", FePartnerPosImportPO::getImportTime),
            Map.entry("createTime", FePartnerPosImportPO::getCreateTime)
    );

    @Override
    public PageResult<FePartnerPosImport> selectPage(int pageNum, int pageSize, FePartnerPosImportQuery query) {
        LambdaQueryWrapper<FePartnerPosImportPO> wrapper = new LambdaQueryWrapper<FePartnerPosImportPO>()
                .eq(FePartnerPosImportPO::getDelFlag, NOT_DELETED)
                .eq(query.getOwnerId() != null, FePartnerPosImportPO::getOwnerId, query.getOwnerId())
                .eq(query.getDeptId() != null, FePartnerPosImportPO::getDeptId, query.getDeptId())
                .eq(query.getPartnerId() != null, FePartnerPosImportPO::getPartnerId, query.getPartnerId())
                .eq(StringUtils.isNotBlank(query.getPeriod()), FePartnerPosImportPO::getPeriod, query.getPeriod())
                .eq(StringUtils.isNotBlank(query.getStatus()), FePartnerPosImportPO::getStatus, query.getStatus())
                .like(StringUtils.isNotBlank(query.getKeyword()), FePartnerPosImportPO::getFileName, query.getKeyword());
        PartnerSortSupport.apply(wrapper, query.getSort(), query.getOrderDirection(), SORT_WHITELIST,
                FePartnerPosImportPO::getId, FePartnerPosImportPO::getCreateTime);
        Page<FePartnerPosImportPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FePartnerPosImportConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public FePartnerPosImport selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FePartnerPosImportPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerPosImportPO::getId, id)
                .eq(FePartnerPosImportPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FePartnerPosImportConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public Long insert(FePartnerPosImport entity) {
        FePartnerPosImportPO po = FePartnerPosImportConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int update(FePartnerPosImport entity) {
        return mapper.updateById(FePartnerPosImportConverter.toPO(entity));
    }

    @Override
    public int deleteByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<FePartnerPosImportPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(FePartnerPosImportPO::getId, ids)
                .eq(FePartnerPosImportPO::getDelFlag, NOT_DELETED)
                .set(FePartnerPosImportPO::getDelFlag, DELETED)
                .set(FePartnerPosImportPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }
}
