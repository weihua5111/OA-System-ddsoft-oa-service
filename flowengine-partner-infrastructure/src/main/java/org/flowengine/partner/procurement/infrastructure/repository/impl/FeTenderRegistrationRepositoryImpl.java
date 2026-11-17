package org.flowengine.partner.procurement.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.infrastructure.repository.support.PartnerSortSupport;
import org.flowengine.partner.procurement.domain.entity.FeTenderRegistration;
import org.flowengine.partner.procurement.domain.query.FeTenderRegistrationQuery;
import org.flowengine.partner.procurement.domain.repository.FeTenderRegistrationRepository;
import org.flowengine.partner.procurement.infrastructure.persistence.FeTenderRegistrationPO;
import org.flowengine.partner.procurement.infrastructure.persistence.converter.FeTenderRegistrationConverter;
import org.flowengine.partner.procurement.infrastructure.persistence.mapper.FeTenderRegistrationMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * 投标报名仓储实现（06 卷）。20261117-chenweihua：供应商工作台按 supplierId 过滤；selectByLotIdAndSupplierId 判重。
 */
@RequiredArgsConstructor
@Repository
public class FeTenderRegistrationRepositoryImpl implements FeTenderRegistrationRepository {

    private final FeTenderRegistrationMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    private static final Map<String, SFunction<FeTenderRegistrationPO, ?>> SORT_WHITELIST = Map.ofEntries(
            Map.entry("appliedAt", FeTenderRegistrationPO::getAppliedAt),
            Map.entry("status", FeTenderRegistrationPO::getStatus),
            Map.entry("createTime", FeTenderRegistrationPO::getCreateTime)
    );

    @Override
    public FeTenderRegistration selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FeTenderRegistrationPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeTenderRegistrationPO::getId, id).eq(FeTenderRegistrationPO::getDelFlag, NOT_DELETED);
        return FeTenderRegistrationConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public PageResult<FeTenderRegistration> selectPage(int pageNum, int pageSize, FeTenderRegistrationQuery query) {
        LambdaQueryWrapper<FeTenderRegistrationPO> wrapper = buildWrapper(query);
        PartnerSortSupport.apply(wrapper, query == null ? null : query.getSort(),
                query == null ? null : query.getOrderDirection(), SORT_WHITELIST,
                FeTenderRegistrationPO::getId, FeTenderRegistrationPO::getAppliedAt);
        Page<FeTenderRegistrationPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FeTenderRegistrationConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public List<FeTenderRegistration> selectAll() {
        LambdaQueryWrapper<FeTenderRegistrationPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeTenderRegistrationPO::getDelFlag, NOT_DELETED).orderByAsc(FeTenderRegistrationPO::getId);
        return mapper.selectList(wrapper).stream().map(FeTenderRegistrationConverter::toDomain).toList();
    }

    @Override
    public List<FeTenderRegistration> selectByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        LambdaQueryWrapper<FeTenderRegistrationPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeTenderRegistrationPO::getDelFlag, NOT_DELETED).in(FeTenderRegistrationPO::getId, ids)
                .orderByAsc(FeTenderRegistrationPO::getId);
        return mapper.selectList(wrapper).stream().map(FeTenderRegistrationConverter::toDomain).toList();
    }

    @Override
    public List<FeTenderRegistration> selectByLotId(Long lotId) {
        if (lotId == null) {
            return List.of();
        }
        LambdaQueryWrapper<FeTenderRegistrationPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeTenderRegistrationPO::getDelFlag, NOT_DELETED).eq(FeTenderRegistrationPO::getLotId, lotId)
                .orderByAsc(FeTenderRegistrationPO::getId);
        return mapper.selectList(wrapper).stream().map(FeTenderRegistrationConverter::toDomain).toList();
    }

    @Override
    public List<FeTenderRegistration> selectBySupplierId(Long supplierId) {
        if (supplierId == null) {
            return List.of();
        }
        LambdaQueryWrapper<FeTenderRegistrationPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeTenderRegistrationPO::getDelFlag, NOT_DELETED).eq(FeTenderRegistrationPO::getSupplierId, supplierId)
                .orderByAsc(FeTenderRegistrationPO::getId);
        return mapper.selectList(wrapper).stream().map(FeTenderRegistrationConverter::toDomain).toList();
    }

    @Override
    public List<FeTenderRegistration> selectByLotIdAndSupplierId(Long lotId, Long supplierId) {
        if (lotId == null || supplierId == null) {
            return List.of();
        }
        LambdaQueryWrapper<FeTenderRegistrationPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeTenderRegistrationPO::getDelFlag, NOT_DELETED)
                .eq(FeTenderRegistrationPO::getLotId, lotId)
                .eq(FeTenderRegistrationPO::getSupplierId, supplierId)
                .orderByAsc(FeTenderRegistrationPO::getId);
        return mapper.selectList(wrapper).stream().map(FeTenderRegistrationConverter::toDomain).toList();
    }

    @Override
    public int insert(FeTenderRegistration entity) {
        FeTenderRegistrationPO po = FeTenderRegistrationConverter.toPO(entity);
        int rows = mapper.insert(po);
        entity.setId(po.getId());
        return rows;
    }

    @Override
    public int update(FeTenderRegistration entity) {
        return mapper.updateById(FeTenderRegistrationConverter.toPO(entity));
    }

    @Override
    public int deleteByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<FeTenderRegistrationPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(FeTenderRegistrationPO::getId, ids).eq(FeTenderRegistrationPO::getDelFlag, NOT_DELETED)
                .set(FeTenderRegistrationPO::getDelFlag, DELETED)
                .set(FeTenderRegistrationPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    private LambdaQueryWrapper<FeTenderRegistrationPO> buildWrapper(FeTenderRegistrationQuery query) {
        LambdaQueryWrapper<FeTenderRegistrationPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeTenderRegistrationPO::getDelFlag, NOT_DELETED);
        if (query == null) {
            return wrapper;
        }
        wrapper.eq(query.getProjectId() != null, FeTenderRegistrationPO::getProjectId, query.getProjectId())
                .eq(query.getLotId() != null, FeTenderRegistrationPO::getLotId, query.getLotId())
                .eq(query.getSupplierId() != null, FeTenderRegistrationPO::getSupplierId, query.getSupplierId())
                .eq(StringUtils.isNotBlank(query.getStatus()), FeTenderRegistrationPO::getStatus, query.getStatus())
                .eq(StringUtils.isNotBlank(query.getChannel()), FeTenderRegistrationPO::getChannel, query.getChannel());
        return wrapper;
    }
}