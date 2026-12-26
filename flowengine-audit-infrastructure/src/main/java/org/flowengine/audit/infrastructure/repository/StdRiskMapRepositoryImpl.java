package org.flowengine.audit.infrastructure.repository;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import lombok.RequiredArgsConstructor;
import org.flowengine.audit.domain.model.entity.StdRiskMap;
import org.flowengine.audit.domain.repository.StdRiskMapRepository;
import org.flowengine.audit.infrastructure.dataobject.AuditStdRiskMapDO;
import org.flowengine.audit.infrastructure.mapper.AuditStdRiskMapMapper;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/** 四级风险地图仓储实现：逻辑删除统一走 is_deleted=1，不做物理删除。 */
@Repository("stdRiskMapRepositoryImpl")
@RequiredArgsConstructor
public class StdRiskMapRepositoryImpl implements StdRiskMapRepository {

    private final AuditStdRiskMapMapper mapper;

    @Override
    public List<StdRiskMap> listAll() {
        return mapper.selectList(Wrappers.<AuditStdRiskMapDO>lambdaQuery()
                        .eq(AuditStdRiskMapDO::getIsDeleted, 0)
                        .orderByAsc(AuditStdRiskMapDO::getLevel)
                        .orderByAsc(AuditStdRiskMapDO::getSort)
                        .orderByAsc(AuditStdRiskMapDO::getCode))
                .stream().map(StdRiskMapRepositoryImpl::toEntity).toList();
    }

    @Override
    public StdRiskMap findById(String id) {
        AuditStdRiskMapDO row = mapper.selectOne(Wrappers.<AuditStdRiskMapDO>lambdaQuery()
                .eq(AuditStdRiskMapDO::getId, id)
                .eq(AuditStdRiskMapDO::getIsDeleted, 0));
        return row == null ? null : toEntity(row);
    }

    @Override
    public StdRiskMap findByCode(String code) {
        AuditStdRiskMapDO row = mapper.selectOne(Wrappers.<AuditStdRiskMapDO>lambdaQuery()
                .eq(AuditStdRiskMapDO::getCode, code)
                .eq(AuditStdRiskMapDO::getIsDeleted, 0));
        return row == null ? null : toEntity(row);
    }

    @Override
    public boolean existsName(String parentId, String name, String excludeId) {
        Long cnt = mapper.selectCount(Wrappers.<AuditStdRiskMapDO>lambdaQuery()
                .eq(AuditStdRiskMapDO::getIsDeleted, 0)
                .eq(AuditStdRiskMapDO::getParentId, parentId)
                .eq(AuditStdRiskMapDO::getName, name)
                .ne(excludeId != null && !excludeId.isEmpty(), AuditStdRiskMapDO::getId, excludeId));
        return cnt != null && cnt > 0;
    }

    @Override
    public List<StdRiskMap> listDescendants(String pathPrefix) {
        return mapper.selectList(Wrappers.<AuditStdRiskMapDO>lambdaQuery()
                        .eq(AuditStdRiskMapDO::getIsDeleted, 0)
                        .likeRight(AuditStdRiskMapDO::getPath, pathPrefix)
                        .orderByAsc(AuditStdRiskMapDO::getLevel)
                        .orderByAsc(AuditStdRiskMapDO::getSort))
                .stream().map(StdRiskMapRepositoryImpl::toEntity).toList();
    }

    @Override
    public void insert(StdRiskMap node) {
        AuditStdRiskMapDO row = toDO(node);
        row.setIsDeleted(0);
        mapper.insert(row);
    }

    @Override
    public void update(StdRiskMap node) {
        AuditStdRiskMapDO row = toDO(node);
        row.setUpdatedAt(LocalDateTime.now());
        row.setVersion(nextVersion(node.getVersion()));
        mapper.updateById(row);
    }

    @Override
    public void softDelete(String id) {
        mapper.update(null, Wrappers.<AuditStdRiskMapDO>lambdaUpdate()
                .set(AuditStdRiskMapDO::getIsDeleted, 1)
                .set(AuditStdRiskMapDO::getUpdatedAt, LocalDateTime.now())
                .eq(AuditStdRiskMapDO::getId, id)
                .eq(AuditStdRiskMapDO::getIsDeleted, 0));
    }

    @Override
    public void shiftSubtree(String oldPathPrefix, String newPathPrefix, int levelDelta) {
        List<AuditStdRiskMapDO> rows = mapper.selectList(Wrappers.<AuditStdRiskMapDO>lambdaQuery()
                .eq(AuditStdRiskMapDO::getIsDeleted, 0)
                .likeRight(AuditStdRiskMapDO::getPath, oldPathPrefix));
        LocalDateTime now = LocalDateTime.now();
        for (AuditStdRiskMapDO row : rows) {
            row.setPath(newPathPrefix + row.getPath().substring(oldPathPrefix.length()));
            row.setLevel(row.getLevel() + levelDelta);
            row.setUpdatedAt(now);
            row.setVersion(nextVersion(row.getVersion()));
            mapper.updateById(row);
        }
    }

    @Override
    public List<StdRiskMap> listUnsynced() {
        return mapper.selectList(Wrappers.<AuditStdRiskMapDO>lambdaQuery()
                        .eq(AuditStdRiskMapDO::getIsDeleted, 0)
                        .isNull(AuditStdRiskMapDO::getRiskId)
                        .orderByAsc(AuditStdRiskMapDO::getCode))
                .stream().map(StdRiskMapRepositoryImpl::toEntity).toList();
    }

    private static int nextVersion(Integer current) {
        return (current == null ? 1 : current) + 1;
    }

    private static StdRiskMap toEntity(AuditStdRiskMapDO row) {
        StdRiskMap entity = new StdRiskMap();
        BeanUtils.copyProperties(row, entity);
        return entity;
    }

    private static AuditStdRiskMapDO toDO(StdRiskMap entity) {
        AuditStdRiskMapDO row = new AuditStdRiskMapDO();
        BeanUtils.copyProperties(entity, row);
        return row;
    }
}
