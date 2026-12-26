package org.flowengine.audit.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.audit.domain.model.entity.StdHandbookItem;
import org.flowengine.audit.domain.model.entity.StdHandbookItemRel;
import org.flowengine.audit.domain.model.query.PageData;
import org.flowengine.audit.domain.model.query.StdHandbookItemQuery;
import org.flowengine.audit.domain.repository.StdHandbookItemRepository;
import org.flowengine.audit.infrastructure.dataobject.AuditStdHandbookItemDO;
import org.flowengine.audit.infrastructure.dataobject.AuditStdHandbookItemRelDO;
import org.flowengine.audit.infrastructure.mapper.AuditStdHandbookItemMapper;
import org.flowengine.audit.infrastructure.mapper.AuditStdHandbookItemRelMapper;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/** 手册条目 + 外部关联仓储实现。 */
@Repository("stdHandbookItemRepositoryImpl")
@RequiredArgsConstructor
public class StdHandbookItemRepositoryImpl implements StdHandbookItemRepository {

    private static final int MAX_PAGE_SIZE = 500;

    private final AuditStdHandbookItemMapper mapper;

    private final AuditStdHandbookItemRelMapper relMapper;

    @Override
    public PageData<StdHandbookItem> page(StdHandbookItemQuery query, List<String> bizNodeIds) {
        LambdaQueryWrapper<AuditStdHandbookItemDO> qw = Wrappers.lambdaQuery();
        qw.eq(AuditStdHandbookItemDO::getIsDeleted, 0);
        if (hasText(query.getHandbookId())) {
            qw.eq(AuditStdHandbookItemDO::getHandbookId, query.getHandbookId());
        }
        if (bizNodeIds != null && !bizNodeIds.isEmpty()) {
            qw.in(AuditStdHandbookItemDO::getBizNodeId, bizNodeIds);
        }
        if (hasText(query.getStatus())) {
            qw.eq(AuditStdHandbookItemDO::getStatus, query.getStatus());
        }
        if (hasText(query.getKeyword())) {
            String kw = query.getKeyword().trim();
            qw.and(w -> w.like(AuditStdHandbookItemDO::getBizItemName, kw)
                    .or().like(AuditStdHandbookItemDO::getPolicyRuleText, kw)
                    .or().like(AuditStdHandbookItemDO::getRequirementText, kw)
                    .or().like(AuditStdHandbookItemDO::getRiskCategoryText, kw));
        }
        qw.orderByAsc(AuditStdHandbookItemDO::getSort).orderByAsc(AuditStdHandbookItemDO::getSerialNo);
        Page<AuditStdHandbookItemDO> page = mapper.selectPage(
                new Page<>(pageNum(query), pageSize(query)), qw);
        List<StdHandbookItem> rows = page.getRecords().stream().map(StdHandbookItemRepositoryImpl::toEntity).toList();
        return new PageData<>(rows, page.getTotal(), (int) page.getCurrent(), (int) page.getSize());
    }

    @Override
    public StdHandbookItem findById(String id) {
        AuditStdHandbookItemDO row = mapper.selectOne(Wrappers.<AuditStdHandbookItemDO>lambdaQuery()
                .eq(AuditStdHandbookItemDO::getId, id)
                .eq(AuditStdHandbookItemDO::getIsDeleted, 0));
        return row == null ? null : toEntity(row);
    }

    @Override
    public void insert(StdHandbookItem item) {
        AuditStdHandbookItemDO row = toDO(item);
        row.setIsDeleted(0);
        mapper.insert(row);
    }

    @Override
    public void update(StdHandbookItem item) {
        AuditStdHandbookItemDO row = toDO(item);
        row.setUpdatedAt(LocalDateTime.now());
        row.setVersion(nextVersion(item.getVersion()));
        mapper.updateById(row);
    }

    @Override
    public void softDelete(String id) {
        mapper.update(null, Wrappers.<AuditStdHandbookItemDO>lambdaUpdate()
                .set(AuditStdHandbookItemDO::getIsDeleted, 1)
                .set(AuditStdHandbookItemDO::getUpdatedAt, LocalDateTime.now())
                .eq(AuditStdHandbookItemDO::getId, id)
                .eq(AuditStdHandbookItemDO::getIsDeleted, 0));
    }

    @Override
    public long countByBizNode(String nodeId) {
        Long cnt = mapper.selectCount(Wrappers.<AuditStdHandbookItemDO>lambdaQuery()
                .eq(AuditStdHandbookItemDO::getIsDeleted, 0)
                .eq(AuditStdHandbookItemDO::getBizNodeId, nodeId));
        return cnt == null ? 0L : cnt;
    }

    @Override
    public List<StdHandbookItem> listByHandbook(String handbookId) {
        return mapper.selectList(Wrappers.<AuditStdHandbookItemDO>lambdaQuery()
                        .eq(AuditStdHandbookItemDO::getIsDeleted, 0)
                        .eq(AuditStdHandbookItemDO::getHandbookId, handbookId)
                        .orderByAsc(AuditStdHandbookItemDO::getSort))
                .stream().map(StdHandbookItemRepositoryImpl::toEntity).toList();
    }

    @Override
    public long countByHandbook(String handbookId) {
        Long cnt = mapper.selectCount(Wrappers.<AuditStdHandbookItemDO>lambdaQuery()
                .eq(AuditStdHandbookItemDO::getIsDeleted, 0)
                .eq(AuditStdHandbookItemDO::getHandbookId, handbookId));
        return cnt == null ? 0L : cnt;
    }

    @Override
    public List<StdHandbookItemRel> listRels(String itemId) {
        return relMapper.selectList(Wrappers.<AuditStdHandbookItemRelDO>lambdaQuery()
                        .eq(AuditStdHandbookItemRelDO::getIsDeleted, 0)
                        .eq(AuditStdHandbookItemRelDO::getItemId, itemId)
                        .orderByAsc(AuditStdHandbookItemRelDO::getRelType))
                .stream().map(StdHandbookItemRepositoryImpl::toRelEntity).toList();
    }

    @Override
    public void replaceRels(String itemId, List<StdHandbookItemRel> rels) {
        relMapper.update(null, Wrappers.<AuditStdHandbookItemRelDO>lambdaUpdate()
                .set(AuditStdHandbookItemRelDO::getIsDeleted, 1)
                .set(AuditStdHandbookItemRelDO::getUpdatedAt, LocalDateTime.now())
                .eq(AuditStdHandbookItemRelDO::getItemId, itemId)
                .eq(AuditStdHandbookItemRelDO::getIsDeleted, 0));
        if (rels == null) {
            return;
        }
        for (StdHandbookItemRel rel : rels) {
            AuditStdHandbookItemRelDO row = new AuditStdHandbookItemRelDO();
            BeanUtils.copyProperties(rel, row);
            row.setId(UUID.randomUUID().toString().replace("-", ""));
            row.setIsDeleted(0);
            row.setCreatedAt(LocalDateTime.now());
            row.setUpdatedAt(LocalDateTime.now());
            row.setVersion(1);
            relMapper.insert(row);
        }
    }

    @Override
    public boolean hasRel(String itemId) {
        Long cnt = relMapper.selectCount(Wrappers.<AuditStdHandbookItemRelDO>lambdaQuery()
                .eq(AuditStdHandbookItemRelDO::getIsDeleted, 0)
                .eq(AuditStdHandbookItemRelDO::getItemId, itemId));
        return cnt != null && cnt > 0;
    }

    private static int pageNum(StdHandbookItemQuery q) {
        return q.getPageNum() < 1 ? 1 : q.getPageNum();
    }

    private static int pageSize(StdHandbookItemQuery q) {
        return q.getPageSize() < 1 ? 20 : Math.min(q.getPageSize(), MAX_PAGE_SIZE);
    }

    private static int nextVersion(Integer current) {
        return (current == null ? 1 : current) + 1;
    }

    private static boolean hasText(String value) {
        return value != null && !value.trim().isEmpty();
    }

    private static StdHandbookItem toEntity(AuditStdHandbookItemDO row) {
        StdHandbookItem entity = new StdHandbookItem();
        BeanUtils.copyProperties(row, entity);
        return entity;
    }

    private static AuditStdHandbookItemDO toDO(StdHandbookItem entity) {
        AuditStdHandbookItemDO row = new AuditStdHandbookItemDO();
        BeanUtils.copyProperties(entity, row);
        return row;
    }

    private static StdHandbookItemRel toRelEntity(AuditStdHandbookItemRelDO row) {
        StdHandbookItemRel entity = new StdHandbookItemRel();
        BeanUtils.copyProperties(row, entity);
        return entity;
    }
}
