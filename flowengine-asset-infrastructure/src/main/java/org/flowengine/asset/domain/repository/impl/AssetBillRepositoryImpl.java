package org.flowengine.asset.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.asset.domain.model.entity.*;
import org.flowengine.asset.domain.model.query.*;
import org.flowengine.asset.domain.model.repository.*;

import org.flowengine.domain.model.common.PageResult;
import org.flowengine.infrastructure.asset.mapper.AssetBillMapper;
import org.flowengine.infrastructure.asset.persistence.AssetBillPO;
import org.flowengine.infrastructure.asset.persistence.PoBridge;
import org.flowengine.infrastructure.asset.persistence.RevisionWriter;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class AssetBillRepositoryImpl implements AssetBillRepository {

    private final AssetBillMapper mapper;
    private final AssetBillItemRepository itemRepository;

    @Override
    public AssetBill save(AssetBill entity) {
        AssetBillPO po = PoBridge.toPo(entity, AssetBillPO.class);
        if (po.getId() == null) {
            mapper.insert(po);
        } else {
            // 显式乐观锁：revision 写在 WHERE 中，返回 0 说明被他人改过，不能静默覆盖
            int expected = entity.getRevision() == null ? 0 : entity.getRevision();
            if (RevisionWriter.update(mapper, po, expected) == 0) {
                throw new ServiceException("[ASSET_005] 单据已被他人修改，请刷新后重试");
            }
            entity.setRevision(expected + 1);
        }
        entity.setId(po.getId());
        return entity;
    }

    @Override
    public Optional<AssetBill> findById(String tenantId, Long id) {
        return Optional.ofNullable(mapper.selectOne(new LambdaQueryWrapper<AssetBillPO>()
                .eq(AssetBillPO::getTenantId, tenantId)
                .eq(AssetBillPO::getDelFlag, "0")
                .eq(AssetBillPO::getId, id)))
                .map(po -> PoBridge.toDomain(po, AssetBill.class));
    }
    @Override
    public Optional<AssetBill> findByBillNo(String tenantId, String billNo) {
        return Optional.ofNullable(mapper.selectOne(new LambdaQueryWrapper<AssetBillPO>()
                .eq(AssetBillPO::getTenantId, tenantId)
                .eq(AssetBillPO::getDelFlag, "0")
                .eq(AssetBillPO::getBillNo, billNo)))
                .map(po -> PoBridge.toDomain(po, AssetBill.class));
    }

    @Override
    public PageResult<AssetBill> selectPage(String tenantId, int pageNum, int pageSize, BillQuery query) {
        LambdaQueryWrapper<AssetBillPO> w = new LambdaQueryWrapper<AssetBillPO>()
                .eq(AssetBillPO::getTenantId, tenantId)
                .eq(AssetBillPO::getDelFlag, "0");
        if (query.billType() != null && !query.billType().isBlank()) {
            w.eq(AssetBillPO::getBillType, query.billType());
        }
        if (query.approveStatus() != null && !query.approveStatus().isBlank()) {
            w.eq(AssetBillPO::getApproveStatus, query.approveStatus());
        }
        if (query.keyword() != null && !query.keyword().isBlank()) {
            w.and(inner -> inner.like(AssetBillPO::getBillNo, query.keyword())
                    .or().like(AssetBillPO::getTitle, query.keyword()));
        }
        w.orderByDesc(AssetBillPO::getApplyTime);
        IPage<AssetBillPO> page = mapper.selectPage(new Page<>(pageNum, pageSize), w);
        return PageResult.of(PoBridge.toDomains(page.getRecords(), AssetBill.class),
                page.getTotal(), pageNum, pageSize);
    }

    @Override
    public List<AssetBill> findByIds(String tenantId, List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        return PoBridge.toDomains(mapper.selectList(new LambdaQueryWrapper<AssetBillPO>()
                .eq(AssetBillPO::getTenantId, tenantId)
                .eq(AssetBillPO::getDelFlag, "0")
                .in(AssetBillPO::getId, ids)), AssetBill.class);
    }

    @Override
    public List<AssetBillItem> findItems(String tenantId, Long billId) {
        return itemRepository.findByBillId(tenantId, billId);
    }

    @Override
    public AssetBillItem saveItem(AssetBillItem item) {
        return itemRepository.save(item);
    }
}
