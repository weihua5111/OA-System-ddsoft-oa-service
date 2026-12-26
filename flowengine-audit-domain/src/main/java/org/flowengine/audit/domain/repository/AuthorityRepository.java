package org.flowengine.audit.domain.repository;

import org.flowengine.audit.domain.model.entity.AuthorityItem;
import org.flowengine.audit.domain.model.entity.AuthorityMatrix;
import org.flowengine.audit.domain.model.query.AuthorityQuery;
import org.flowengine.audit.domain.model.query.PageData;

import java.util.List;

/**
 * 授权矩阵（主档 + 事项明细）仓储端口。
 */
public interface AuthorityRepository {

    PageData<AuthorityMatrix> page(AuthorityQuery query);

    AuthorityMatrix findMatrixById(String id);

    AuthorityMatrix findMatrixByCode(String code);

    void insertMatrix(AuthorityMatrix matrix);

    void updateMatrix(AuthorityMatrix matrix);

    void softDeleteMatrix(String id);

    List<AuthorityItem> listItems(String matrixId);

    AuthorityItem findItemById(String itemId);

    void saveItem(AuthorityItem item);

    void softDeleteItem(String itemId);

    long countItems(String matrixId);
}
