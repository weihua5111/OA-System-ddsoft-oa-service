package org.flowengine.audit.domain.repository;

import org.flowengine.audit.domain.model.entity.StdRiskMap;

import java.util.List;

/**
 * 四级风险地图仓储端口。
 */
public interface StdRiskMapRepository {

    List<StdRiskMap> listAll();

    StdRiskMap findById(String id);

    StdRiskMap findByCode(String code);

    boolean existsName(String parentId, String name, String excludeId);

    List<StdRiskMap> listDescendants(String pathPrefix);

    void insert(StdRiskMap node);

    void update(StdRiskMap node);

    void softDelete(String id);

    void shiftSubtree(String oldPathPrefix, String newPathPrefix, int levelDelta);

    /** 尚未纳入统一风险库的节点（risk_id 为空） */
    List<StdRiskMap> listUnsynced();
}
