package org.flowengine.audit.infrastructure.repository;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import lombok.RequiredArgsConstructor;
import org.flowengine.audit.domain.model.entity.RiskCategory;
import org.flowengine.audit.domain.repository.RiskCategoryRepository;
import org.flowengine.audit.infrastructure.dataobject.AuditRiskCategoryDO;
import org.flowengine.audit.infrastructure.mapper.AuditRiskCategoryMapper;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/** 风险分类框架仓储实现：逻辑删除统一走 is_deleted=1，不做物理删除。 */
@Repository("auditriskCategoryRepositoryImpl")
@RequiredArgsConstructor
public class RiskCategoryRepositoryImpl implements RiskCategoryRepository {

    private final AuditRiskCategoryMapper mapper;

    @Override
    public List<RiskCategory> listAll() {
        return mapper.selectList(Wrappers.<AuditRiskCategoryDO>lambdaQuery()
                        .eq(AuditRiskCategoryDO::getIsDeleted, 0)
                        .orderByAsc(AuditRiskCategoryDO::getLevel)
                        .orderByAsc(AuditRiskCategoryDO::getSort)
                        .orderByAsc(AuditRiskCategoryDO::getCode))
                .stream().map(RiskCategoryRepositoryImpl::toEntity).toList();
    }

    @Override
    public RiskCategory findById(String id) {
        AuditRiskCategoryDO row = mapper.selectOne(Wrappers.<AuditRiskCategoryDO>lambdaQuery()
                .eq(AuditRiskCategoryDO::getId, id)
                .eq(AuditRiskCategoryDO::getIsDeleted, 0));
        return row == null ? null : toEntity(row);
    }

    @Override
    public RiskCategory findByCode(String code) {
        AuditRiskCategoryDO row = mapper.selectOne(Wrappers.<AuditRiskCategoryDO>lambdaQuery()
                .eq(AuditRiskCategoryDO::getCode, code)
                .eq(AuditRiskCategoryDO::getIsDeleted, 0));
        return row == null ? null : toEntity(row);
    }

    @Override
    public boolean existsName(String parentId, String name, String excludeId) {
        Long cnt = mapper.selectCount(Wrappers.<AuditRiskCategoryDO>lambdaQuery()
                .eq(AuditRiskCategoryDO::getIsDeleted, 0)
                .eq(AuditRiskCategoryDO::getParentId, parentId)
                .eq(AuditRiskCategoryDO::getName, name)
                .ne(excludeId != null && !excludeId.isEmpty(), AuditRiskCategoryDO::getId, excludeId));
        return cnt != null && cnt > 0;
    }

    @Override
    public List<RiskCategory> listDescendants(String pathPrefix) {
        return mapper.selectList(Wrappers.<AuditRiskCategoryDO>lambdaQuery()
                        .eq(AuditRiskCategoryDO::getIsDeleted, 0)
                        .likeRight(AuditRiskCategoryDO::getPath, pathPrefix)
                        .orderByAsc(AuditRiskCategoryDO::getLevel)
                        .orderByAsc(AuditRiskCategoryDO::getSort))
                .stream().map(RiskCategoryRepositoryImpl::toEntity).toList();
    }

    @Override
    public void insert(RiskCategory category) {
        AuditRiskCategoryDO row = toDO(category);
        row.setIsDeleted(0);
        mapper.insert(row);
    }

    @Override
    public void update(RiskCategory category) {
        AuditRiskCategoryDO row = toDO(category);
        row.setUpdatedAt(LocalDateTime.now());
        row.setVersion(nextVersion(category.getVersion()));
        mapper.updateById(row);
    }

    @Override
    public void softDelete(String id) {
        mapper.update(null, Wrappers.<AuditRiskCategoryDO>lambdaUpdate()
                .set(AuditRiskCategoryDO::getIsDeleted, 1)
                .set(AuditRiskCategoryDO::getUpdatedAt, LocalDateTime.now())
                .eq(AuditRiskCategoryDO::getId, id)
                .eq(AuditRiskCategoryDO::getIsDeleted, 0));
    }

    @Override
    public void shiftSubtree(String oldPathPrefix, String newPathPrefix, int levelDelta) {
        List<AuditRiskCategoryDO> rows = mapper.selectList(Wrappers.<AuditRiskCategoryDO>lambdaQuery()
                .eq(AuditRiskCategoryDO::getIsDeleted, 0)
                .likeRight(AuditRiskCategoryDO::getPath, oldPathPrefix));
        LocalDateTime now = LocalDateTime.now();
        for (AuditRiskCategoryDO row : rows) {
            row.setPath(newPathPrefix + row.getPath().substring(oldPathPrefix.length()));
            row.setLevel(row.getLevel() + levelDelta);
            row.setUpdatedAt(now);
            row.setVersion(nextVersion(row.getVersion()));
            mapper.updateById(row);
        }
    }

    private static int nextVersion(Integer current) {
        return (current == null ? 1 : current) + 1;
    }

    private static RiskCategory toEntity(AuditRiskCategoryDO row) {
        RiskCategory entity = new RiskCategory();
        BeanUtils.copyProperties(row, entity);
        return entity;
    }

    private static AuditRiskCategoryDO toDO(RiskCategory entity) {
        AuditRiskCategoryDO row = new AuditRiskCategoryDO();
        BeanUtils.copyProperties(entity, row);
        return row;
    }
}