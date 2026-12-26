package org.flowengine.audit.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.audit.domain.model.entity.AuthorityItem;
import org.flowengine.audit.domain.model.entity.AuthorityMatrix;
import org.flowengine.audit.domain.model.query.AuthorityQuery;
import org.flowengine.audit.domain.model.query.PageData;
import org.flowengine.audit.domain.repository.AuthorityRepository;
import org.flowengine.audit.infrastructure.dataobject.AuditAuthorityItemDO;
import org.flowengine.audit.infrastructure.dataobject.AuditAuthorityMatrixDO;
import org.flowengine.audit.infrastructure.mapper.AuditAuthorityItemMapper;
import org.flowengine.audit.infrastructure.mapper.AuditAuthorityMatrixMapper;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/** 授权矩阵仓储实现（主档 + 事项明细）。 */
@Repository("auditAuthorityRepositoryImpl")
@RequiredArgsConstructor
public class AuthorityRepositoryImpl implements AuthorityRepository {

    private static final int MAX_PAGE_SIZE = 200;

    private final AuditAuthorityMatrixMapper matrixMapper;

    private final AuditAuthorityItemMapper itemMapper;

    @Override
    public PageData<AuthorityMatrix> page(AuthorityQuery query) {
        LambdaQueryWrapper<AuditAuthorityMatrixDO> qw = Wrappers.lambdaQuery();
        qw.eq(AuditAuthorityMatrixDO::getIsDeleted, 0);
        if (hasText(query.getStatus())) {
            qw.eq(AuditAuthorityMatrixDO::getStatus, query.getStatus().trim());
        }
        if (hasText(query.getKeyword())) {
            String kw = query.getKeyword().trim();
            qw.and(w -> w.like(AuditAuthorityMatrixDO::getCode, kw).or().like(AuditAuthorityMatrixDO::getName, kw));
        }
        qw.orderByDesc(AuditAuthorityMatrixDO::getEffectiveDate).orderByAsc(AuditAuthorityMatrixDO::getCode);
        Page<AuditAuthorityMatrixDO> page = matrixMapper.selectPage(
                new Page<>(pageNum(query.getPageNum()), pageSize(query.getPageSize())), qw);
        List<AuthorityMatrix> rows = page.getRecords().stream().map(AuthorityRepositoryImpl::toMatrix).toList();
        return new PageData<>(rows, page.getTotal(), (int) page.getCurrent(), (int) page.getSize());
    }

    @Override
    public AuthorityMatrix findMatrixById(String id) {
        AuditAuthorityMatrixDO row = matrixMapper.selectOne(Wrappers.<AuditAuthorityMatrixDO>lambdaQuery()
                .eq(AuditAuthorityMatrixDO::getId, id).eq(AuditAuthorityMatrixDO::getIsDeleted, 0));
        return row == null ? null : toMatrix(row);
    }

    @Override
    public AuthorityMatrix findMatrixByCode(String code) {
        AuditAuthorityMatrixDO row = matrixMapper.selectOne(Wrappers.<AuditAuthorityMatrixDO>lambdaQuery()
                .eq(AuditAuthorityMatrixDO::getCode, code).eq(AuditAuthorityMatrixDO::getIsDeleted, 0));
        return row == null ? null : toMatrix(row);
    }

    @Override
    public void insertMatrix(AuthorityMatrix matrix) {
        AuditAuthorityMatrixDO row = toMatrixDO(matrix);
        row.setIsDeleted(0);
        matrixMapper.insert(row);
    }

    @Override
    public void updateMatrix(AuthorityMatrix matrix) {
        AuditAuthorityMatrixDO row = toMatrixDO(matrix);
        row.setUpdatedAt(LocalDateTime.now());
        row.setVersion((matrix.getVersion() == null ? 1 : matrix.getVersion()) + 1);
        matrixMapper.updateById(row);
    }

    @Override
    public void softDeleteMatrix(String id) {
        matrixMapper.update(null, Wrappers.<AuditAuthorityMatrixDO>lambdaUpdate()
                .set(AuditAuthorityMatrixDO::getIsDeleted, 1)
                .set(AuditAuthorityMatrixDO::getUpdatedAt, LocalDateTime.now())
                .eq(AuditAuthorityMatrixDO::getId, id).eq(AuditAuthorityMatrixDO::getIsDeleted, 0));
    }

    @Override
    public List<AuthorityItem> listItems(String matrixId) {
        List<AuditAuthorityItemDO> rows = itemMapper.selectList(
                Wrappers.<AuditAuthorityItemDO>lambdaQuery()
                        .eq(AuditAuthorityItemDO::getIsDeleted, 0)
                        .eq(AuditAuthorityItemDO::getMatrixId, matrixId)
                        .orderByAsc(AuditAuthorityItemDO::getSort));
        return rows.stream().map(AuthorityRepositoryImpl::toItem).toList();
    }

    @Override
    public AuthorityItem findItemById(String itemId) {
        AuditAuthorityItemDO row = itemMapper.selectOne(Wrappers.<AuditAuthorityItemDO>lambdaQuery()
                .eq(AuditAuthorityItemDO::getId, itemId).eq(AuditAuthorityItemDO::getIsDeleted, 0));
        return row == null ? null : toItem(row);
    }

    @Override
    public void saveItem(AuthorityItem item) {
        AuditAuthorityItemDO row = new AuditAuthorityItemDO();
        BeanUtils.copyProperties(item, row);
        row.setIsDeleted(0);
        if (item.getId() == null || item.getId().isBlank()) {
            row.setId(java.util.UUID.randomUUID().toString().replace("-", ""));
            row.setVersion(1);
            row.setCreatedAt(LocalDateTime.now());
            itemMapper.insert(row);
        } else {
            row.setUpdatedAt(LocalDateTime.now());
            row.setVersion((item.getVersion() == null ? 1 : item.getVersion()) + 1);
            itemMapper.updateById(row);
        }
    }

    @Override
    public void softDeleteItem(String itemId) {
        itemMapper.update(null, Wrappers.<AuditAuthorityItemDO>lambdaUpdate()
                .set(AuditAuthorityItemDO::getIsDeleted, 1)
                .set(AuditAuthorityItemDO::getUpdatedAt, LocalDateTime.now())
                .eq(AuditAuthorityItemDO::getId, itemId).eq(AuditAuthorityItemDO::getIsDeleted, 0));
    }

    @Override
    public long countItems(String matrixId) {
        Long cnt = itemMapper.selectCount(Wrappers.<AuditAuthorityItemDO>lambdaQuery()
                .eq(AuditAuthorityItemDO::getIsDeleted, 0).eq(AuditAuthorityItemDO::getMatrixId, matrixId));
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

    private static AuthorityMatrix toMatrix(AuditAuthorityMatrixDO row) {
        AuthorityMatrix entity = new AuthorityMatrix();
        BeanUtils.copyProperties(row, entity);
        return entity;
    }

    private static AuditAuthorityMatrixDO toMatrixDO(AuthorityMatrix entity) {
        AuditAuthorityMatrixDO row = new AuditAuthorityMatrixDO();
        BeanUtils.copyProperties(entity, row);
        return row;
    }

    private static AuthorityItem toItem(AuditAuthorityItemDO row) {
        AuthorityItem entity = new AuthorityItem();
        BeanUtils.copyProperties(row, entity);
        return entity;
    }
}
