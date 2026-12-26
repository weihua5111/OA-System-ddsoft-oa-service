package org.flowengine.audit.domain.repository;

import org.flowengine.audit.domain.model.entity.ExternalAccess;
import org.flowengine.audit.domain.model.entity.ExternalFinding;
import org.flowengine.audit.domain.model.entity.ExternalRequest;
import org.flowengine.audit.domain.model.query.ExternalAccessQuery;
import org.flowengine.audit.domain.model.query.ExternalFindingQuery;
import org.flowengine.audit.domain.model.query.ExternalRequestQuery;
import org.flowengine.audit.domain.model.query.PageData;

import java.util.List;

/**
 * 外部审计协同仓储端口：授权 / PBC 需求 / 外审发现。
 */
public interface ExternalRepository {

    PageData<ExternalAccess> accessPage(ExternalAccessQuery query);

    ExternalAccess findAccessById(String id);

    void insertAccess(ExternalAccess access);

    void updateAccess(ExternalAccess access);

    void softDeleteAccess(String id);

    /** 到期扫描用：全部有效未回收授权 */
    List<ExternalAccess> listActiveAccess();

    PageData<ExternalRequest> requestPage(ExternalRequestQuery query);

    ExternalRequest findRequestById(String id);

    void insertRequest(ExternalRequest request);

    void updateRequest(ExternalRequest request);

    PageData<ExternalFinding> findingPage(ExternalFindingQuery query);

    ExternalFinding findFindingById(String id);

    void insertFinding(ExternalFinding finding);

    void updateFinding(ExternalFinding finding);
}
