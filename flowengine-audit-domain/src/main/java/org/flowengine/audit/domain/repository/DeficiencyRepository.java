package org.flowengine.audit.domain.repository;

import org.flowengine.audit.domain.model.entity.Deficiency;
import org.flowengine.audit.domain.model.entity.DeficiencyAction;
import org.flowengine.audit.domain.model.query.DeficiencyQuery;
import org.flowengine.audit.domain.model.query.PageData;
import org.flowengine.audit.domain.model.stat.DeficiencyCandidate;

import java.util.List;

/**
 * 缺陷主档 + 整改措施仓储端口；候选聚合跨模块只读 audit_control_test / audit_csa_item。
 */
public interface DeficiencyRepository {

    PageData<Deficiency> page(DeficiencyQuery query);

    Deficiency findById(String id);

    Deficiency findByCode(String code);

    void insert(Deficiency deficiency);

    void update(Deficiency deficiency);

    void softDelete(String id);

    List<DeficiencyAction> listActions(String deficiencyId);

    DeficiencyAction findActionById(String actionId);

    void insertAction(DeficiencyAction action);

    void updateAction(DeficiencyAction action);

    void softDeleteAction(String actionId);

    /** 报告汇总用：全部有效缺陷（不含已删除） */
    List<Deficiency> listAllActive();

    long countByLevel(String level);

    /** 控制测试候选（BE-B 表，容错空态） */
    List<DeficiencyCandidate> listTestCandidates();

    /** CSA 候选（BE-B 表，容错空态） */
    List<DeficiencyCandidate> listCsaCandidates();

    /** 控制测试转化回写（BE-B 表，容错跳过） */
    void markTestConverted(String testId, String deficiencyId);

    /** CSA 转化回写（BE-B 表，容错跳过） */
    void markCsaConverted(String csaItemId, String deficiencyId);

    /** 控制测试总数（BE-B 表，容错 0） */
    long countTestAll();

    /** CSA 明细总数（BE-B 表，容错 0） */
    long countCsaAll();
}
