package org.flowengine.audit.domain.repository;

import org.flowengine.audit.domain.model.entity.RiskCategory;

import java.util.List;

/**
 * 风险分类框架仓储端口。
 */
public interface RiskCategoryRepository {

    List<RiskCategory> listAll();

    RiskCategory findById(String id);

    RiskCategory findByCode(String code);

    boolean existsName(String parentId, String name, String excludeId);

    List<RiskCategory> listDescendants(String pathPrefix);

    void insert(RiskCategory category);

    void update(RiskCategory category);

    void softDelete(String id);

    /** 子树整体改路径（移动节点用），level 同时整体平移 */
    void shiftSubtree(String oldPathPrefix, String newPathPrefix, int levelDelta);
}