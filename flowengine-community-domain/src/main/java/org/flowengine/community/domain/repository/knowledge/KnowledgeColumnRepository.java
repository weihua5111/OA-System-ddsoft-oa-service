package org.flowengine.community.domain.repository.knowledge;

import org.flowengine.community.domain.model.knowledge.aggregate.KnowledgeColumn;

import java.util.List;
import java.util.Optional;

/**
 * 知识栏目仓储接口
 */
public interface KnowledgeColumnRepository {

    Optional<KnowledgeColumn> findById(String id);

    List<KnowledgeColumn> findList(String keyword, String moduleId, int pageNo, int pageSize);

    int count(String keyword, String moduleId);

    KnowledgeColumn save(KnowledgeColumn column);

    void deleteById(String id);

    List<KnowledgeColumn> findByModuleId(String moduleId);
}
