package org.flowengine.asset.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.asset.domain.model.entity.DcimVisitorBooking;
import org.flowengine.asset.domain.model.query.DcimQuery;
import org.flowengine.asset.domain.model.repository.DcimVisitorBookingRepository;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.SnowflakeIdUtils;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.infrastructure.asset.mapper.DcimVisitorBookingMapper;
import org.flowengine.infrastructure.asset.persistence.DcimVisitorBookingPO;
import org.flowengine.infrastructure.asset.persistence.PoBridge;
import org.flowengine.infrastructure.asset.persistence.RevisionWriter;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class DcimVisitorBookingRepositoryImpl implements DcimVisitorBookingRepository {

    private final DcimVisitorBookingMapper mapper;

    @Override
    public DcimVisitorBooking save(DcimVisitorBooking entity) {
        DcimVisitorBookingPO po = PoBridge.toPo(entity, DcimVisitorBookingPO.class);
        if (po.getId() == null) {
            po.setId(SnowflakeIdUtils.nextId());
            po.setDelFlag("0");
            if (po.getRevision() == null) po.setRevision(0);
            mapper.insert(po);
        } else {
            int expected = entity.getRevision() == null ? 0 : entity.getRevision();
            if (RevisionWriter.update(mapper, po, expected) == 0) {
                throw new ServiceException("[ASSET_005] 记录已被他人修改，请刷新后重试");
            }
            entity.setRevision(expected + 1);
        }
        entity.setId(po.getId());
        return entity;
    }

    @Override
    public java.util.Optional<DcimVisitorBooking> findById(String tenantId, Long id) {
        return java.util.Optional.ofNullable(mapper.selectOne(new LambdaQueryWrapper<DcimVisitorBookingPO>()
                .eq(DcimVisitorBookingPO::getTenantId, tenantId)
                .eq(DcimVisitorBookingPO::getDelFlag, "0")
                .eq(DcimVisitorBookingPO::getId, id)))
                .map(po -> PoBridge.toDomain(po, DcimVisitorBooking.class));
    }

    @Override
    public java.util.List<DcimVisitorBooking> findAll(String tenantId) {
        return PoBridge.toDomains(mapper.selectList(new LambdaQueryWrapper<DcimVisitorBookingPO>()
                .eq(DcimVisitorBookingPO::getTenantId, tenantId)
                .eq(DcimVisitorBookingPO::getDelFlag, "0")
                .orderByDesc(DcimVisitorBookingPO::getCreateTime)), DcimVisitorBooking.class);
    }

    @Override
    public PageResult<DcimVisitorBooking> selectPage(String tenantId, int pageNum, int pageSize, DcimQuery query) {
        LambdaQueryWrapper<DcimVisitorBookingPO> w = new LambdaQueryWrapper<DcimVisitorBookingPO>()
                .eq(DcimVisitorBookingPO::getTenantId, tenantId)
                .eq(DcimVisitorBookingPO::getDelFlag, "0");
        if (query.keyword() != null && !query.keyword().isBlank()) w.like(DcimVisitorBookingPO::getVisitorNo, query.keyword());
        if (query.status() != null && !query.status().isBlank()) w.eq(DcimVisitorBookingPO::getApprovalStatus, query.status());
        w.orderByDesc(DcimVisitorBookingPO::getCreateTime);
        IPage<DcimVisitorBookingPO> page = mapper.selectPage(new Page<>(pageNum, pageSize), w);
        return PageResult.of(PoBridge.toDomains(page.getRecords(), DcimVisitorBooking.class),
                page.getTotal(), pageNum, pageSize);
    }
}
