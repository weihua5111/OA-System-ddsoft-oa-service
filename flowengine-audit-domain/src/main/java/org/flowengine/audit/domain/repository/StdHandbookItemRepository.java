package org.flowengine.audit.domain.repository;

import org.flowengine.audit.domain.model.entity.StdHandbookItem;
import org.flowengine.audit.domain.model.entity.StdHandbookItemRel;
import org.flowengine.audit.domain.model.query.PageData;
import org.flowengine.audit.domain.model.query.StdHandbookItemQuery;

import java.util.List;

/**
 * 手册条目 + 外部关联仓储端口。
 */
public interface StdHandbookItemRepository {

    PageData<StdHandbookItem> page(StdHandbookItemQuery query, List<String> bizNodeIds);

    StdHandbookItem findById(String id);

    void insert(StdHandbookItem item);

    void update(StdHandbookItem item);

    void softDelete(String id);

    long countByBizNode(String nodeId);

    List<StdHandbookItem> listByHandbook(String handbookId);

    long countByHandbook(String handbookId);

    List<StdHandbookItemRel> listRels(String itemId);

    /** 全量替换条目外部关联（先清后插，事务内调用） */
    void replaceRels(String itemId, List<StdHandbookItemRel> rels);

    /** 条目是否已被外部关联引用（R-HB-003 引用保护） */
    boolean hasRel(String itemId);
}
