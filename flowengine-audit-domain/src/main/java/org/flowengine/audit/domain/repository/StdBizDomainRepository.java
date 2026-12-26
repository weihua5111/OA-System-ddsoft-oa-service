package org.flowengine.audit.domain.repository;

import org.flowengine.audit.domain.model.entity.StdBizDomain;

import java.util.List;
import java.util.Map;

/**
 * 业务领域树仓储端口。
 */
public interface StdBizDomainRepository {

    List<StdBizDomain> listAll();

    StdBizDomain findById(String id);

    StdBizDomain findByCode(String code);

    boolean existsName(String parentId, String name, String excludeId);

    List<StdBizDomain> listDescendants(String pathPrefix);

    void insert(StdBizDomain domain);

    void update(StdBizDomain domain);

    void softDelete(String id);

    /** 子树整体改路径（移动节点用），level 同时整体平移 */
    void shiftSubtree(String oldPathPrefix, String newPathPrefix, int levelDelta);

    /** 挂在该领域节点下的手册条目数 */
    long countItemsByNode(String nodeId);

    /** 全部领域节点的直挂手册条目数（一次分组聚合，nodeId -> 条目数），供树统计避免逐节点查库 */
    Map<String, Long> countItemsGroupByNode();
}
