package org.flowengine.audit.domain.repository;

import org.flowengine.audit.domain.model.entity.PolicyDoc;
import org.flowengine.audit.domain.model.entity.PolicyProcess;
import org.flowengine.audit.domain.model.query.PageData;
import org.flowengine.audit.domain.model.query.PolicyQuery;

import java.util.List;

/**
 * 制度库（主档 + 制度-流程关联）仓储端口。
 */
public interface PolicyRepository {

    PageData<PolicyDoc> page(PolicyQuery query);

    PolicyDoc findById(String id);

    PolicyDoc findByCode(String code);

    void insert(PolicyDoc policy);

    void update(PolicyDoc policy);

    void softDelete(String id);

    /** 即将到期（含已过期）的现行制度清单，days 为提醒窗口天数。 */
    List<PolicyDoc> listExpiring(int days);

    List<PolicyProcess> listLinks(String policyId);

    /** 全量替换某制度下的流程关联。 */
    void replaceLinks(String policyId, List<PolicyProcess> links);
}
