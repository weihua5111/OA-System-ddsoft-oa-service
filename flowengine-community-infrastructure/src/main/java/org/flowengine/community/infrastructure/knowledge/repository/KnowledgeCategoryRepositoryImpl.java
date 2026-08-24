package org.flowengine.community.infrastructure.knowledge.repository;

import lombok.RequiredArgsConstructor;
import org.flowengine.community.domain.repository.knowledge.KnowledgeCategoryRepository;
import org.flowengine.community.domain.model.knowledge.aggregate.KnowledgeCategory;
import org.flowengine.community.infrastructure.community.persistence.KnowledgeClassPO;
import org.flowengine.community.infrastructure.community.persistence.KnowledgeClassUserPO;
import org.flowengine.community.infrastructure.knowledge.mapper.KnowledgeClassMapper;
import org.flowengine.community.infrastructure.knowledge.mapper.KnowledgeClassUserMapper;
import org.springframework.stereotype.Repository;

import java.util.*;
import java.util.stream.Collectors;

/**
 * 知识分类仓储实现
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Repository
@RequiredArgsConstructor
public class KnowledgeCategoryRepositoryImpl implements KnowledgeCategoryRepository {

    private final KnowledgeClassMapper classMapper;
    private final KnowledgeClassUserMapper classUserMapper;

    @Override
    public Optional<KnowledgeCategory> findById(String id) {
        KnowledgeClassPO po = classMapper.selectById(Long.valueOf(id));
        return Optional.ofNullable(po).map(this::toDomain);
    }

    @Override
    public List<KnowledgeCategory> findByColumnId(String columnId) {
        List<Map<String, Object>> maps = classMapper.selectClassesByColumnId(columnId);
        return maps.stream().map(this::mapToDomain).collect(Collectors.toList());
    }

    @Override
    public List<KnowledgeCategory> findByModuleId(String moduleId) {
        List<Map<String, Object>> maps = classMapper.selectClassList(null, null, moduleId, 0, Integer.MAX_VALUE);
        return maps.stream()
            .filter(m -> moduleId != null && moduleId.equals(String.valueOf(m.get("moduleId"))))
            .map(this::mapToDomain)
            .collect(Collectors.toList());
    }

    @Override
    public List<KnowledgeCategory> findList(String keyword, String columnId, String moduleId, int pageNo, int pageSize) {
        int offset = (pageNo - 1) * pageSize;
        List<Map<String, Object>> maps = classMapper.selectClassList(keyword,
            columnId,
            moduleId,
            offset, pageSize);
        return maps.stream().map(this::mapToDomain).collect(Collectors.toList());
    }

    @Override
    public int count(String keyword, String columnId, String moduleId) {
        return classMapper.selectClassCount(keyword, columnId, moduleId);
    }

    @Override
    public KnowledgeCategory save(KnowledgeCategory category) {
        KnowledgeClassPO po = toPO(category);
        if (category.getId() == null) {
            classMapper.insert(po);
            category.setId(po.getId());
        } else {
            classMapper.updateById(po);
        }
        return category;
    }

    @Override
    public KnowledgeCategory update(KnowledgeCategory category) {
        KnowledgeClassPO po = toPO(category);
        classMapper.updateById(po);
        return category;
    }

    @Override
    public void deleteById(String id, String updateBy) {
        classMapper.deleteClass(id, updateBy);
    }

    @Override
    public int batchDelete(List<String> ids, String updateBy) {
        return classMapper.deleteClasses(ids, updateBy);
    }

    @Override
    public Object findDetailWithUsers(String id) {
        return classMapper.selectClassDetailWithUsers(id);
    }

    @Override
    public List<String> findClassIdsByUserId(String userId) {
        return classUserMapper.selectClassIdsByUserId(userId);
    }

    @Override
    public boolean hasPermission(String classId, String userId, int type) {
        return classUserMapper.checkUserPermission(classId, userId, type) > 0;
    }

    @Override
    public List<Object> findUsersByClassId(String classId) {
        return new ArrayList<>(classUserMapper.selectUsersByClassId(classId));
    }

    @Override
    public int batchSaveUserPermissions(String classId, List<Object> userPermissions) {
        if (userPermissions == null || userPermissions.isEmpty()) {
            return 0;
        }
        List<KnowledgeClassUserPO> pos = new ArrayList<>();
        for (Object obj : userPermissions) {
            if (obj instanceof Map) {
                @SuppressWarnings("unchecked")
                Map<String, Object> perm = (Map<String, Object>) obj;
                KnowledgeClassUserPO po = new KnowledgeClassUserPO();
                po.setClassId(classId);
                po.setUserId(String.valueOf(perm.get("userId")));
                po.setUserName(String.valueOf(perm.getOrDefault("userName", "")));
                Object type = perm.get("type");
                if (type != null) {
                    po.setType(Integer.valueOf(String.valueOf(type)));
                }
                po.setRemark(String.valueOf(perm.getOrDefault("remark", "")));
                pos.add(po);
            }
        }
        if (pos.isEmpty()) {
            return 0;
        }
        return classUserMapper.batchInsert(pos);
    }

    @Override
    public int deleteUserPermissions(String classId) {
        return classUserMapper.deleteByClassId(classId);
    }

    private KnowledgeCategory toDomain(KnowledgeClassPO po) {
        KnowledgeCategory category = new KnowledgeCategory();
        category.setId(po.getId());
        category.setColumnId(po.getColumnId());
        category.setModuleId(po.getModuleId());
        category.setName(po.getName());
        category.setDescription(po.getDescription());
        category.setSort(po.getSort());
        category.setCreateBy(po.getCreateBy());
        category.setCreateTime(po.getCreateTime());
        category.setUpdateBy(po.getUpdateBy());
        category.setUpdateTime(po.getUpdateTime());
        category.setDelFlag(po.getDelFlag());
        return category;
    }

    private KnowledgeCategory mapToDomain(Map<String, Object> map) {
        KnowledgeCategory category = new KnowledgeCategory();
        category.setId(Long.valueOf(String.valueOf(map.get("id"))));
        Object columnId = map.get("columnId");
        if (columnId != null && !"null".equals(String.valueOf(columnId))) {
            category.setColumnId(String.valueOf(columnId));
        }
        category.setModuleId(String.valueOf(map.get("moduleId")));
        category.setName(String.valueOf(map.get("name")));
        Object desc = map.get("description");
        if (desc != null) {
            category.setDescription(String.valueOf(desc));
        }
        Object sort = map.get("sort");
        if (sort != null) {
            category.setSort(Integer.valueOf(String.valueOf(sort)));
        }
        return category;
    }

    private KnowledgeClassPO toPO(KnowledgeCategory category) {
        KnowledgeClassPO po = new KnowledgeClassPO();
        if (category.getId() != null) {
            po.setId(category.getId());
        }
        po.setColumnId(category.getColumnId());
        po.setModuleId(category.getModuleId());
        po.setName(category.getName());
        po.setDescription(category.getDescription());
        po.setSort(category.getSort());
        po.setCreateBy(category.getCreateBy());
        po.setCreateTime(category.getCreateTime());
        po.setUpdateBy(category.getUpdateBy());
        po.setUpdateTime(category.getUpdateTime());
        po.setDelFlag(category.getDelFlag());
        return po;
    }
}
