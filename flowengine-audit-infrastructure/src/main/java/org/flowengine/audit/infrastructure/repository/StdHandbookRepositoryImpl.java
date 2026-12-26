package org.flowengine.audit.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.audit.domain.model.entity.StdHandbook;
import org.flowengine.audit.domain.model.query.PageData;
import org.flowengine.audit.domain.model.query.StdHandbookQuery;
import org.flowengine.audit.domain.repository.StdHandbookRepository;
import org.flowengine.audit.infrastructure.dataobject.AuditStdHandbookDO;
import org.flowengine.audit.infrastructure.dataobject.AuditStdHandbookItemDO;
import org.flowengine.audit.infrastructure.mapper.AuditStdHandbookItemMapper;
import org.flowengine.audit.infrastructure.mapper.AuditStdHandbookMapper;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/** 内控手册版本仓储实现。 */
@Repository("stdHandbookRepositoryImpl")
@RequiredArgsConstructor
public class StdHandbookRepositoryImpl implements StdHandbookRepository {

    private static final int MAX_PAGE_SIZE = 200;

    private final AuditStdHandbookMapper mapper;

    private final AuditStdHandbookItemMapper itemMapper;

    @Override
    public PageData<StdHandbook> page(StdHandbookQuery query) {
        LambdaQueryWrapper<AuditStdHandbookDO> qw = Wrappers.lambdaQuery();
        qw.eq(AuditStdHandbookDO::getIsDeleted, 0);
        if (query.getYear() != null) {
            qw.eq(AuditStdHandbookDO::getYear, query.getYear());
        }
        if (query.getVersionNo() != null) {
            qw.eq(AuditStdHandbookDO::getVersionNo, query.getVersionNo());
        }
        if (hasText(query.getStatus())) {
            qw.eq(AuditStdHandbookDO::getStatus, query.getStatus());
        }
        qw.orderByDesc(AuditStdHandbookDO::getYear).orderByDesc(AuditStdHandbookDO::getVersionNo);
        Page<AuditStdHandbookDO> page = mapper.selectPage(new Page<>(pageNum(query), pageSize(query)), qw);
        List<StdHandbook> rows = page.getRecords().stream().map(StdHandbookRepositoryImpl::toEntity).toList();
        return new PageData<>(rows, page.getTotal(), (int) page.getCurrent(), (int) page.getSize());
    }

    @Override
    public StdHandbook findById(String id) {
        AuditStdHandbookDO row = mapper.selectOne(Wrappers.<AuditStdHandbookDO>lambdaQuery()
                .eq(AuditStdHandbookDO::getId, id)
                .eq(AuditStdHandbookDO::getIsDeleted, 0));
        return row == null ? null : toEntity(row);
    }

    @Override
    public StdHandbook findByYearVersion(Integer year, Integer versionNo) {
        AuditStdHandbookDO row = mapper.selectOne(Wrappers.<AuditStdHandbookDO>lambdaQuery()
                .eq(AuditStdHandbookDO::getYear, year)
                .eq(AuditStdHandbookDO::getVersionNo, versionNo)
                .eq(AuditStdHandbookDO::getIsDeleted, 0));
        return row == null ? null : toEntity(row);
    }

    @Override
    public void insert(StdHandbook handbook) {
        AuditStdHandbookDO row = toDO(handbook);
        row.setIsDeleted(0);
        mapper.insert(row);
    }

    @Override
    public void update(StdHandbook handbook) {
        AuditStdHandbookDO row = toDO(handbook);
        row.setUpdatedAt(LocalDateTime.now());
        row.setVersion(nextVersion(handbook.getVersion()));
        mapper.updateById(row);
    }

    @Override
    public List<StdHandbook> listVersions() {
        return mapper.selectList(Wrappers.<AuditStdHandbookDO>lambdaQuery()
                        .eq(AuditStdHandbookDO::getIsDeleted, 0)
                        .orderByDesc(AuditStdHandbookDO::getYear)
                        .orderByDesc(AuditStdHandbookDO::getVersionNo))
                .stream().map(StdHandbookRepositoryImpl::toEntity).toList();
    }

    @Override
    public long countItems(String handbookId) {
        Long cnt = itemMapper.selectCount(Wrappers.<AuditStdHandbookItemDO>lambdaQuery()
                .eq(AuditStdHandbookItemDO::getIsDeleted, 0)
                .eq(AuditStdHandbookItemDO::getHandbookId, handbookId));
        return cnt == null ? 0L : cnt;
    }

    private static int pageNum(StdHandbookQuery q) {
        return q.getPageNum() < 1 ? 1 : q.getPageNum();
    }

    private static int pageSize(StdHandbookQuery q) {
        return q.getPageSize() < 1 ? 20 : Math.min(q.getPageSize(), MAX_PAGE_SIZE);
    }

    private static int nextVersion(Integer current) {
        return (current == null ? 1 : current) + 1;
    }

    private static boolean hasText(String value) {
        return value != null && !value.trim().isEmpty();
    }

    private static StdHandbook toEntity(AuditStdHandbookDO row) {
        StdHandbook entity = new StdHandbook();
        BeanUtils.copyProperties(row, entity);
        return entity;
    }

    private static AuditStdHandbookDO toDO(StdHandbook entity) {
        AuditStdHandbookDO row = new AuditStdHandbookDO();
        BeanUtils.copyProperties(entity, row);
        return row;
    }
}
