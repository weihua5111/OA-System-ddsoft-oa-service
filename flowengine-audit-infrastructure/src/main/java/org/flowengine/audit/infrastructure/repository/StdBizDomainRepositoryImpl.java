package org.flowengine.audit.infrastructure.repository;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import lombok.RequiredArgsConstructor;
import org.flowengine.audit.domain.model.entity.StdBizDomain;
import org.flowengine.audit.domain.repository.StdBizDomainRepository;
import org.flowengine.audit.infrastructure.dataobject.AuditStdBizDomainDO;
import org.flowengine.audit.infrastructure.dataobject.AuditStdHandbookItemDO;
import org.flowengine.audit.infrastructure.mapper.AuditStdBizDomainMapper;
import org.flowengine.audit.infrastructure.mapper.AuditStdHandbookItemMapper;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** 业务领域树仓储实现：逻辑删除统一走 is_deleted=1，不做物理删除。 */
@Repository("stdBizDomainRepositoryImpl")
@RequiredArgsConstructor
public class StdBizDomainRepositoryImpl implements StdBizDomainRepository {

    private final AuditStdBizDomainMapper mapper;

    private final AuditStdHandbookItemMapper itemMapper;

    @Override
    public List<StdBizDomain> listAll() {
        return mapper.selectList(Wrappers.<AuditStdBizDomainDO>lambdaQuery()
                        .eq(AuditStdBizDomainDO::getIsDeleted, 0)
                        .orderByAsc(AuditStdBizDomainDO::getLevel)
                        .orderByAsc(AuditStdBizDomainDO::getSort)
                        .orderByAsc(AuditStdBizDomainDO::getCode))
                .stream().map(StdBizDomainRepositoryImpl::toEntity).toList();
    }

    @Override
    public StdBizDomain findById(String id) {
        AuditStdBizDomainDO row = mapper.selectOne(Wrappers.<AuditStdBizDomainDO>lambdaQuery()
                .eq(AuditStdBizDomainDO::getId, id)
                .eq(AuditStdBizDomainDO::getIsDeleted, 0));
        return row == null ? null : toEntity(row);
    }

    @Override
    public StdBizDomain findByCode(String code) {
        AuditStdBizDomainDO row = mapper.selectOne(Wrappers.<AuditStdBizDomainDO>lambdaQuery()
                .eq(AuditStdBizDomainDO::getCode, code)
                .eq(AuditStdBizDomainDO::getIsDeleted, 0));
        return row == null ? null : toEntity(row);
    }

    @Override
    public boolean existsName(String parentId, String name, String excludeId) {
        Long cnt = mapper.selectCount(Wrappers.<AuditStdBizDomainDO>lambdaQuery()
                .eq(AuditStdBizDomainDO::getIsDeleted, 0)
                .eq(AuditStdBizDomainDO::getParentId, parentId)
                .eq(AuditStdBizDomainDO::getName, name)
                .ne(excludeId != null && !excludeId.isEmpty(), AuditStdBizDomainDO::getId, excludeId));
        return cnt != null && cnt > 0;
    }

    @Override
    public List<StdBizDomain> listDescendants(String pathPrefix) {
        return mapper.selectList(Wrappers.<AuditStdBizDomainDO>lambdaQuery()
                        .eq(AuditStdBizDomainDO::getIsDeleted, 0)
                        .likeRight(AuditStdBizDomainDO::getPath, pathPrefix)
                        .orderByAsc(AuditStdBizDomainDO::getLevel)
                        .orderByAsc(AuditStdBizDomainDO::getSort))
                .stream().map(StdBizDomainRepositoryImpl::toEntity).toList();
    }

    @Override
    public void insert(StdBizDomain domain) {
        AuditStdBizDomainDO row = toDO(domain);
        row.setIsDeleted(0);
        mapper.insert(row);
    }

    @Override
    public void update(StdBizDomain domain) {
        AuditStdBizDomainDO row = toDO(domain);
        row.setUpdatedAt(LocalDateTime.now());
        row.setVersion(nextVersion(domain.getVersion()));
        mapper.updateById(row);
    }

    @Override
    public void softDelete(String id) {
        mapper.update(null, Wrappers.<AuditStdBizDomainDO>lambdaUpdate()
                .set(AuditStdBizDomainDO::getIsDeleted, 1)
                .set(AuditStdBizDomainDO::getUpdatedAt, LocalDateTime.now())
                .eq(AuditStdBizDomainDO::getId, id)
                .eq(AuditStdBizDomainDO::getIsDeleted, 0));
    }

    @Override
    public void shiftSubtree(String oldPathPrefix, String newPathPrefix, int levelDelta) {
        List<AuditStdBizDomainDO> rows = mapper.selectList(Wrappers.<AuditStdBizDomainDO>lambdaQuery()
                .eq(AuditStdBizDomainDO::getIsDeleted, 0)
                .likeRight(AuditStdBizDomainDO::getPath, oldPathPrefix));
        LocalDateTime now = LocalDateTime.now();
        for (AuditStdBizDomainDO row : rows) {
            row.setPath(newPathPrefix + row.getPath().substring(oldPathPrefix.length()));
            row.setLevel(row.getLevel() + levelDelta);
            row.setUpdatedAt(now);
            row.setVersion(nextVersion(row.getVersion()));
            mapper.updateById(row);
        }
    }

    @Override
    public long countItemsByNode(String nodeId) {
        Long cnt = itemMapper.selectCount(Wrappers.<AuditStdHandbookItemDO>lambdaQuery()
                .eq(AuditStdHandbookItemDO::getIsDeleted, 0)
                .eq(AuditStdHandbookItemDO::getBizNodeId, nodeId));
        return cnt == null ? 0L : cnt;
    }

    @Override
    public Map<String, Long> countItemsGroupByNode() {
        List<Map<String, Object>> rows = itemMapper.selectMaps(Wrappers.<AuditStdHandbookItemDO>query()
                .select("biz_node_id", "COUNT(*) AS cnt")
                .eq("is_deleted", 0)
                .groupBy("biz_node_id"));
        Map<String, Long> counts = new HashMap<>();
        for (Map<String, Object> row : rows) {
            String nodeId = null;
            Long cnt = null;
            for (Map.Entry<String, Object> entry : row.entrySet()) {
                if (entry.getKey() == null || entry.getValue() == null) {
                    continue;
                }
                String key = entry.getKey().toLowerCase();
                if ("biz_node_id".equals(key)) {
                    nodeId = entry.getValue().toString();
                } else if ("cnt".equals(key)) {
                    cnt = entry.getValue() instanceof Number n ? n.longValue() : Long.parseLong(entry.getValue().toString());
                }
            }
            if (nodeId != null && cnt != null) {
                counts.put(nodeId, cnt);
            }
        }
        return counts;
    }

    private static int nextVersion(Integer current) {
        return (current == null ? 1 : current) + 1;
    }

    private static StdBizDomain toEntity(AuditStdBizDomainDO row) {
        StdBizDomain entity = new StdBizDomain();
        BeanUtils.copyProperties(row, entity);
        return entity;
    }

    private static AuditStdBizDomainDO toDO(StdBizDomain entity) {
        AuditStdBizDomainDO row = new AuditStdBizDomainDO();
        BeanUtils.copyProperties(entity, row);
        return row;
    }
}
