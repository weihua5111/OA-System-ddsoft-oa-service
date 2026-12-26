package org.flowengine.audit.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.audit.domain.model.entity.Rcm;
import org.flowengine.audit.domain.model.entity.RcmItem;
import org.flowengine.audit.domain.model.entity.RcmVersion;
import org.flowengine.audit.domain.model.query.PageData;
import org.flowengine.audit.domain.model.query.RcmQuery;
import org.flowengine.audit.domain.repository.RcmRepository;
import org.flowengine.audit.infrastructure.dataobject.AuditRcmDO;
import org.flowengine.audit.infrastructure.dataobject.AuditRcmItemDO;
import org.flowengine.audit.infrastructure.dataobject.AuditRcmVersionDO;
import org.flowengine.audit.infrastructure.mapper.AuditRcmItemMapper;
import org.flowengine.audit.infrastructure.mapper.AuditRcmMapper;
import org.flowengine.audit.infrastructure.mapper.AuditRcmVersionMapper;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** RCM 矩阵（主表 + 明细 + 发布版本）仓储实现。 */
@Repository("auditrcmRepositoryImpl")
@RequiredArgsConstructor
public class RcmRepositoryImpl implements RcmRepository {

    private static final int MAX_PAGE_SIZE = 200;

    private final AuditRcmMapper rcmMapper;

    private final AuditRcmItemMapper itemMapper;

    private final AuditRcmVersionMapper versionMapper;

    @Override
    public PageData<Rcm> page(RcmQuery query) {
        LambdaQueryWrapper<AuditRcmDO> qw = Wrappers.lambdaQuery();
        qw.eq(AuditRcmDO::getIsDeleted, 0);
        if (query.getRcmYear() != null) {
            qw.eq(AuditRcmDO::getRcmYear, query.getRcmYear());
        }
        if (hasText(query.getStatus())) {
            qw.eq(AuditRcmDO::getStatus, query.getStatus());
        }
        if (hasText(query.getKeyword())) {
            String kw = query.getKeyword().trim();
            qw.and(w -> w.like(AuditRcmDO::getName, kw).or().like(AuditRcmDO::getOrgName, kw));
        }
        qw.orderByDesc(AuditRcmDO::getRcmYear).orderByDesc(AuditRcmDO::getUpdatedAt);
        Page<AuditRcmDO> page = rcmMapper.selectPage(new Page<>(pageNum(query.getPageNum()), pageSize(query.getPageSize())), qw);
        List<Rcm> rows = page.getRecords().stream().map(RcmRepositoryImpl::toEntity).toList();
        return new PageData<>(rows, page.getTotal(), (int) page.getCurrent(), (int) page.getSize());
    }

    @Override
    public Rcm findById(String id) {
        AuditRcmDO row = rcmMapper.selectOne(Wrappers.<AuditRcmDO>lambdaQuery()
                .eq(AuditRcmDO::getId, id)
                .eq(AuditRcmDO::getIsDeleted, 0));
        return row == null ? null : toEntity(row);
    }

    @Override
    public Rcm findDuplicate(Integer rcmYear, String orgId, String name, String excludeId) {
        AuditRcmDO row = rcmMapper.selectOne(Wrappers.<AuditRcmDO>lambdaQuery()
                .eq(AuditRcmDO::getIsDeleted, 0)
                .eq(AuditRcmDO::getRcmYear, rcmYear)
                .eq(AuditRcmDO::getOrgId, orgId == null ? "0" : orgId)
                .eq(AuditRcmDO::getName, name)
                .ne(excludeId != null && !excludeId.isEmpty(), AuditRcmDO::getId, excludeId)
                .last("LIMIT 1"));
        return row == null ? null : toEntity(row);
    }

    @Override
    public void insert(Rcm rcm) {
        AuditRcmDO row = toDO(rcm);
        row.setIsDeleted(0);
        rcmMapper.insert(row);
    }

    @Override
    public void update(Rcm rcm) {
        AuditRcmDO row = toDO(rcm);
        row.setUpdatedAt(LocalDateTime.now());
        row.setVersion((rcm.getVersion() == null ? 1 : rcm.getVersion()) + 1);
        rcmMapper.updateById(row);
    }

    @Override
    public void softDelete(String id) {
        rcmMapper.update(null, Wrappers.<AuditRcmDO>lambdaUpdate()
                .set(AuditRcmDO::getIsDeleted, 1)
                .set(AuditRcmDO::getUpdatedAt, LocalDateTime.now())
                .eq(AuditRcmDO::getId, id)
                .eq(AuditRcmDO::getIsDeleted, 0));
    }

    @Override
    public List<RcmItem> listItems(String rcmId) {
        return itemMapper.selectList(Wrappers.<AuditRcmItemDO>lambdaQuery()
                        .eq(AuditRcmItemDO::getIsDeleted, 0)
                        .eq(AuditRcmItemDO::getRcmId, rcmId)
                        .orderByAsc(AuditRcmItemDO::getSort)
                        .orderByAsc(AuditRcmItemDO::getCreatedAt))
                .stream().map(RcmRepositoryImpl::toItemEntity).toList();
    }

    @Override
    public RcmItem findItemById(String itemId) {
        AuditRcmItemDO row = itemMapper.selectOne(Wrappers.<AuditRcmItemDO>lambdaQuery()
                .eq(AuditRcmItemDO::getId, itemId)
                .eq(AuditRcmItemDO::getIsDeleted, 0));
        return row == null ? null : toItemEntity(row);
    }

    @Override
    public RcmItem findDuplicateItem(String rcmId, String riskId, String controlId, String excludeId) {
        AuditRcmItemDO row = itemMapper.selectOne(Wrappers.<AuditRcmItemDO>lambdaQuery()
                .eq(AuditRcmItemDO::getIsDeleted, 0)
                .eq(AuditRcmItemDO::getRcmId, rcmId)
                .eq(AuditRcmItemDO::getRiskId, riskId)
                .eq(AuditRcmItemDO::getControlId, controlId)
                .ne(excludeId != null && !excludeId.isEmpty(), AuditRcmItemDO::getId, excludeId)
                .last("LIMIT 1"));
        return row == null ? null : toItemEntity(row);
    }

    @Override
    public void insertItem(RcmItem item) {
        AuditRcmItemDO row = toItemDO(item);
        row.setIsDeleted(0);
        itemMapper.insert(row);
    }

    @Override
    public void updateItem(RcmItem item) {
        AuditRcmItemDO row = toItemDO(item);
        row.setUpdatedAt(LocalDateTime.now());
        row.setVersion((item.getVersion() == null ? 1 : item.getVersion()) + 1);
        itemMapper.updateById(row);
    }

    @Override
    public void softDeleteItem(String itemId) {
        itemMapper.update(null, Wrappers.<AuditRcmItemDO>lambdaUpdate()
                .set(AuditRcmItemDO::getIsDeleted, 1)
                .set(AuditRcmItemDO::getUpdatedAt, LocalDateTime.now())
                .eq(AuditRcmItemDO::getId, itemId)
                .eq(AuditRcmItemDO::getIsDeleted, 0));
    }

    @Override
    public void deleteItemsByRcm(String rcmId) {
        itemMapper.update(null, Wrappers.<AuditRcmItemDO>lambdaUpdate()
                .set(AuditRcmItemDO::getIsDeleted, 1)
                .set(AuditRcmItemDO::getUpdatedAt, LocalDateTime.now())
                .eq(AuditRcmItemDO::getRcmId, rcmId)
                .eq(AuditRcmItemDO::getIsDeleted, 0));
    }

    @Override
    public long countItems(String rcmId) {
        Long cnt = itemMapper.selectCount(Wrappers.<AuditRcmItemDO>lambdaQuery()
                .eq(AuditRcmItemDO::getIsDeleted, 0)
                .eq(AuditRcmItemDO::getRcmId, rcmId));
        return cnt == null ? 0L : cnt;
    }

    @Override
    public long countDistinctRisks(String rcmId) {
        List<AuditRcmItemDO> items = itemMapper.selectList(Wrappers.<AuditRcmItemDO>lambdaQuery()
                .select(AuditRcmItemDO::getRiskId)
                .eq(AuditRcmItemDO::getIsDeleted, 0)
                .eq(AuditRcmItemDO::getRcmId, rcmId));
        Set<String> risks = new HashSet<>();
        for (AuditRcmItemDO item : items) {
            if (item.getRiskId() != null) {
                risks.add(item.getRiskId());
            }
        }
        return risks.size();
    }

    @Override
    public long countItemsByRisk(String riskId) {
        Long cnt = itemMapper.selectCount(Wrappers.<AuditRcmItemDO>lambdaQuery()
                .eq(AuditRcmItemDO::getIsDeleted, 0)
                .eq(AuditRcmItemDO::getRiskId, riskId));
        return cnt == null ? 0L : cnt;
    }

    @Override
    public long countItemsByControl(String controlId) {
        Long cnt = itemMapper.selectCount(Wrappers.<AuditRcmItemDO>lambdaQuery()
                .eq(AuditRcmItemDO::getIsDeleted, 0)
                .eq(AuditRcmItemDO::getControlId, controlId));
        return cnt == null ? 0L : cnt;
    }

    @Override
    public void insertVersion(RcmVersion version) {
        AuditRcmVersionDO row = new AuditRcmVersionDO();
        BeanUtils.copyProperties(version, row);
        row.setIsDeleted(0);
        versionMapper.insert(row);
    }

    @Override
    public List<RcmVersion> listVersions(String rcmId) {
        return versionMapper.selectList(Wrappers.<AuditRcmVersionDO>lambdaQuery()
                        .eq(AuditRcmVersionDO::getIsDeleted, 0)
                        .eq(AuditRcmVersionDO::getRcmId, rcmId)
                        .orderByDesc(AuditRcmVersionDO::getVersionNo))
                .stream().map(RcmRepositoryImpl::toVersionEntity).toList();
    }

    @Override
    public long countByStatus(String status) {
        Long cnt = rcmMapper.selectCount(Wrappers.<AuditRcmDO>lambdaQuery()
                .eq(AuditRcmDO::getIsDeleted, 0)
                .eq(AuditRcmDO::getStatus, status));
        return cnt == null ? 0L : cnt;
    }

    private static int pageNum(Integer value) {
        return value == null || value < 1 ? 1 : value;
    }

    private static int pageSize(Integer value) {
        if (value == null || value < 1) {
            return 20;
        }
        return Math.min(value, MAX_PAGE_SIZE);
    }

    private static boolean hasText(String value) {
        return value != null && !value.trim().isEmpty();
    }

    private static Rcm toEntity(AuditRcmDO row) {
        Rcm entity = new Rcm();
        BeanUtils.copyProperties(row, entity);
        return entity;
    }

    private static AuditRcmDO toDO(Rcm entity) {
        AuditRcmDO row = new AuditRcmDO();
        BeanUtils.copyProperties(entity, row);
        return row;
    }

    private static RcmItem toItemEntity(AuditRcmItemDO row) {
        RcmItem entity = new RcmItem();
        BeanUtils.copyProperties(row, entity);
        return entity;
    }

    private static AuditRcmItemDO toItemDO(RcmItem entity) {
        AuditRcmItemDO row = new AuditRcmItemDO();
        BeanUtils.copyProperties(entity, row);
        return row;
    }

    private static RcmVersion toVersionEntity(AuditRcmVersionDO row) {
        RcmVersion entity = new RcmVersion();
        BeanUtils.copyProperties(row, entity);
        return entity;
    }
}