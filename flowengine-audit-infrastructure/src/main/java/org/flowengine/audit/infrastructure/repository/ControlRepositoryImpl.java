package org.flowengine.audit.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.audit.domain.model.entity.Control;
import org.flowengine.audit.domain.model.query.ControlQuery;
import org.flowengine.audit.domain.model.query.PageData;
import org.flowengine.audit.domain.model.stat.CountGroup;
import org.flowengine.audit.domain.repository.ControlRepository;
import org.flowengine.audit.infrastructure.dataobject.AuditControlDO;
import org.flowengine.audit.infrastructure.mapper.AuditControlMapper;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/** 控制库仓储实现。 */
@Repository("auditcontrolRepositoryImpl")
@RequiredArgsConstructor
public class ControlRepositoryImpl implements ControlRepository {

    private static final int MAX_PAGE_SIZE = 200;

    private static final String INVALID = "INVALID";

    private final AuditControlMapper mapper;

    @Override
    public PageData<Control> page(ControlQuery query) {
        LambdaQueryWrapper<AuditControlDO> qw = Wrappers.lambdaQuery();
        qw.eq(AuditControlDO::getIsDeleted, 0);
        if (hasText(query.getControlType())) {
            qw.eq(AuditControlDO::getControlType, query.getControlType());
        }
        if (hasText(query.getControlMode())) {
            qw.eq(AuditControlDO::getControlMode, query.getControlMode());
        }
        if (hasText(query.getFrequency())) {
            qw.eq(AuditControlDO::getFrequency, query.getFrequency());
        }
        if (hasText(query.getStatus())) {
            qw.eq(AuditControlDO::getStatus, query.getStatus());
        }
        if (query.getIsKey() != null) {
            qw.eq(AuditControlDO::getIsKey, query.getIsKey());
        }
        if (hasText(query.getOwnerName())) {
            qw.like(AuditControlDO::getOwnerName, query.getOwnerName().trim());
        }
        if (hasText(query.getKeyword())) {
            String kw = query.getKeyword().trim();
            qw.and(w -> w.like(AuditControlDO::getCode, kw).or()
                    .like(AuditControlDO::getName, kw).or()
                    .like(AuditControlDO::getObjective, kw).or()
                    .like(AuditControlDO::getOwnerName, kw).or()
                    .like(AuditControlDO::getSystemName, kw));
        }
        qw.orderByDesc(AuditControlDO::getIsKey).orderByAsc(AuditControlDO::getCode);
        Page<AuditControlDO> page = mapper.selectPage(new Page<>(pageNum(query.getPageNum()), pageSize(query.getPageSize())), qw);
        List<Control> rows = page.getRecords().stream().map(ControlRepositoryImpl::toEntity).toList();
        return new PageData<>(rows, page.getTotal(), (int) page.getCurrent(), (int) page.getSize());
    }

    @Override
    public Control findById(String id) {
        return toEntityOrNull(mapper.selectOne(Wrappers.<AuditControlDO>lambdaQuery()
                .eq(AuditControlDO::getId, id)
                .eq(AuditControlDO::getIsDeleted, 0)));
    }

    @Override
    public Control findByCode(String code) {
        return toEntityOrNull(mapper.selectOne(Wrappers.<AuditControlDO>lambdaQuery()
                .eq(AuditControlDO::getCode, code)
                .eq(AuditControlDO::getIsDeleted, 0)));
    }

    @Override
    public void insert(Control control) {
        AuditControlDO row = toDO(control);
        row.setIsDeleted(0);
        mapper.insert(row);
    }

    @Override
    public void update(Control control) {
        AuditControlDO row = toDO(control);
        row.setUpdatedAt(LocalDateTime.now());
        row.setVersion((control.getVersion() == null ? 1 : control.getVersion()) + 1);
        mapper.updateById(row);
    }

    @Override
    public void softDelete(String id) {
        mapper.update(null, Wrappers.<AuditControlDO>lambdaUpdate()
                .set(AuditControlDO::getIsDeleted, 1)
                .set(AuditControlDO::getUpdatedAt, LocalDateTime.now())
                .eq(AuditControlDO::getId, id)
                .eq(AuditControlDO::getIsDeleted, 0));
    }

    @Override
    public long countAll() {
        Long cnt = mapper.selectCount(Wrappers.<AuditControlDO>lambdaQuery()
                .eq(AuditControlDO::getIsDeleted, 0)
                .ne(AuditControlDO::getStatus, INVALID));
        return cnt == null ? 0L : cnt;
    }

    @Override
    public long countKey() {
        Long cnt = mapper.selectCount(Wrappers.<AuditControlDO>lambdaQuery()
                .eq(AuditControlDO::getIsDeleted, 0)
                .ne(AuditControlDO::getStatus, INVALID)
                .eq(AuditControlDO::getIsKey, 1));
        return cnt == null ? 0L : cnt;
    }

    @Override
    public long countTested() {
        Long cnt = mapper.selectCount(Wrappers.<AuditControlDO>lambdaQuery()
                .eq(AuditControlDO::getIsDeleted, 0)
                .ne(AuditControlDO::getStatus, INVALID)
                .ne(AuditControlDO::getOperatingEffectiveness, "NONE"));
        return cnt == null ? 0L : cnt;
    }

    @Override
    public long countEffective() {
        Long cnt = mapper.selectCount(Wrappers.<AuditControlDO>lambdaQuery()
                .eq(AuditControlDO::getIsDeleted, 0)
                .ne(AuditControlDO::getStatus, INVALID)
                .eq(AuditControlDO::getOperatingEffectiveness, "EFFECTIVE"));
        return cnt == null ? 0L : cnt;
    }

    @Override
    public List<CountGroup> countByMode() {
        return mapper.countByMode();
    }

    @Override
    public List<CountGroup> countByEffectiveness() {
        return mapper.countByEffectiveness();
    }

    @Override
    public List<Control> listOptions() {
        return mapper.selectList(Wrappers.<AuditControlDO>lambdaQuery()
                        .eq(AuditControlDO::getIsDeleted, 0)
                        .ne(AuditControlDO::getStatus, INVALID)
                        .orderByAsc(AuditControlDO::getCode))
                .stream().map(ControlRepositoryImpl::toEntity).toList();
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

    private static Control toEntityOrNull(AuditControlDO row) {
        return row == null ? null : toEntity(row);
    }

    private static Control toEntity(AuditControlDO row) {
        Control entity = new Control();
        BeanUtils.copyProperties(row, entity);
        return entity;
    }

    private static AuditControlDO toDO(Control entity) {
        AuditControlDO row = new AuditControlDO();
        BeanUtils.copyProperties(entity, row);
        return row;
    }
}