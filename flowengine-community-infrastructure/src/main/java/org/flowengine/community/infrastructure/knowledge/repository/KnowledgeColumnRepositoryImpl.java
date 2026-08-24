package org.flowengine.community.infrastructure.knowledge.repository;

import lombok.RequiredArgsConstructor;
import org.flowengine.community.domain.repository.knowledge.KnowledgeColumnRepository;
import org.flowengine.community.domain.model.knowledge.aggregate.KnowledgeColumn;
import org.flowengine.community.infrastructure.knowledge.mapper.KnowledgeColumnMapper;
import org.flowengine.community.infrastructure.community.persistence.KnowledgeColumnPO;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * 知识栏目仓储实现
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Repository
@RequiredArgsConstructor
public class KnowledgeColumnRepositoryImpl implements KnowledgeColumnRepository {

    private final KnowledgeColumnMapper knowledgeColumnMapper;

    @Override
    public Optional<KnowledgeColumn> findById(String id) {
        KnowledgeColumnPO po = knowledgeColumnMapper.selectById(id);
        return Optional.ofNullable(po).map(this::toDomain);
    }

    @Override
    public List<KnowledgeColumn> findList(String keyword, String moduleId, int pageNo, int pageSize) {
        int offset = (pageNo - 1) * pageSize;
        return knowledgeColumnMapper.selectColumnList(keyword, moduleId, offset, pageSize)
            .stream().map(this::mapToDomain)
            .collect(Collectors.toList());
    }

    @Override
    public int count(String keyword, String moduleId) {
        return knowledgeColumnMapper.selectColumnCount(keyword, moduleId);
    }

    @Override
    public KnowledgeColumn save(KnowledgeColumn column) {
        KnowledgeColumnPO po = toPO(column);
        if (column.getId() == null) {
            knowledgeColumnMapper.insert(po);
        } else {
            knowledgeColumnMapper.updateById(po);
        }
        return toDomain(po);
    }

    @Override
    public void deleteById(String id) {
        knowledgeColumnMapper.deleteColumn(id, null);
    }

    @Override
    public List<KnowledgeColumn> findByModuleId(String moduleId) {
        return knowledgeColumnMapper.selectColumnsByModuleId(moduleId)
            .stream().map(this::mapToDomain)
            .collect(Collectors.toList());
    }

    private KnowledgeColumn toDomain(KnowledgeColumnPO po) {
        KnowledgeColumn column = new KnowledgeColumn();
        column.setId(po.getId());
        column.setParentId(po.getParentId());
        column.setModuleId(po.getModuleId());
        column.setName(po.getName());
        column.setSort(po.getSort());
        column.setManagerAuth(po.getManagerAuth());
        column.setBackgroundType(po.getBackgroundType());
        column.setBackgroundColor(po.getBackgroundColor());
        column.setBackgroundImage(po.getBackgroundImage());
        column.setDescription(po.getDescription());
        column.setLogo(po.getLogo());
        column.setApplication(po.getApplication());
        column.setApplicationName(po.getApplicationName());
        column.setTitle(po.getTitle());
        column.setFontSize(po.getFontSize());
        column.setFontColor(po.getFontColor());
        column.setVisibility(po.getVisibility());
        column.setCreateBy(po.getCreateBy());
        column.setCreateTime(po.getCreateTime());
        column.setUpdateBy(po.getUpdateBy());
        column.setUpdateTime(po.getUpdateTime());
        column.setDelFlag(po.getDelFlag());
        return column;
    }

    private KnowledgeColumnPO toPO(KnowledgeColumn column) {
        KnowledgeColumnPO po = new KnowledgeColumnPO();
        po.setId(column.getId());
        po.setParentId(column.getParentId());
        po.setModuleId(column.getModuleId());
        po.setName(column.getName());
        po.setSort(column.getSort());
        po.setManagerAuth(column.getManagerAuth());
        po.setBackgroundType(column.getBackgroundType());
        po.setBackgroundColor(column.getBackgroundColor());
        po.setBackgroundImage(column.getBackgroundImage());
        po.setDescription(column.getDescription());
        po.setLogo(column.getLogo());
        po.setApplication(column.getApplication());
        po.setApplicationName(column.getApplicationName());
        po.setTitle(column.getTitle());
        po.setFontSize(column.getFontSize());
        po.setFontColor(column.getFontColor());
        po.setVisibility(column.getVisibility());
        po.setCreateBy(column.getCreateBy());
        po.setCreateTime(column.getCreateTime());
        po.setUpdateBy(column.getUpdateBy());
        po.setUpdateTime(column.getUpdateTime());
        po.setDelFlag(column.getDelFlag());
        return po;
    }

    private KnowledgeColumn mapToDomain(java.util.Map<String, Object> map) {
        KnowledgeColumn column = new KnowledgeColumn();
        column.setId(Long.valueOf(String.valueOf(map.get("id"))));
        column.setName(String.valueOf(map.get("name")));
        column.setModuleId(String.valueOf(map.get("moduleId")));
        column.setDescription(String.valueOf(map.get("description")));
        return column;
    }
}
