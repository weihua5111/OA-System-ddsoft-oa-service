package org.flowengine.audit.domain.repository;

import org.flowengine.audit.domain.model.entity.OrgProcess;
import org.flowengine.audit.domain.model.entity.PolicyProcess;
import org.flowengine.audit.domain.model.entity.ProcessNarrative;
import org.flowengine.audit.domain.model.query.PageData;
import org.flowengine.audit.domain.model.query.ProcessQuery;

import java.util.List;

/**
 * 流程库（主档 + 叙述 + 制度关联）仓储端口。
 */
public interface ProcessRepository {

    PageData<OrgProcess> page(ProcessQuery query);

    OrgProcess findById(String id);

    OrgProcess findByCode(String code);

    void insert(OrgProcess process);

    void update(OrgProcess process);

    void softDelete(String id);

    /** 下拉选项：有效流程的简要清单。 */
    List<OrgProcess> listOptions();

    List<ProcessNarrative> listNarratives(String processId);

    /** 全量替换某流程下的叙述（先逻辑删除旧行，再写入新行）。 */
    void replaceNarratives(String processId, List<ProcessNarrative> narratives);

    /** 流程关联的制度清单。 */
    List<PolicyProcess> listPolicyLinks(String processId);

    /** 制度关联的流程清单（供制度详情/链路视图使用）。 */
    List<PolicyProcess> listProcessLinksByPolicy(String policyId);
}
