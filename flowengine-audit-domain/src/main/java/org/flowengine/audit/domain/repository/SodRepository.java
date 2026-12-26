package org.flowengine.audit.domain.repository;

import org.flowengine.audit.domain.model.entity.SodConflict;
import org.flowengine.audit.domain.model.entity.SodDemoGrant;
import org.flowengine.audit.domain.model.entity.SodRolePair;
import org.flowengine.audit.domain.model.entity.SodRule;
import org.flowengine.audit.domain.model.entity.SodScanLog;
import org.flowengine.audit.domain.model.query.PageData;
import org.flowengine.audit.domain.model.query.SodConflictQuery;
import org.flowengine.audit.domain.model.query.SodRuleQuery;
import org.flowengine.audit.domain.model.query.SodScanLogQuery;

import java.util.List;

/**
 * 职责分离（SoD）仓储端口：规则、互斥对、冲突记录、扫描日志、演示授权名册。
 */
public interface SodRepository {

    PageData<SodRule> rulePage(SodRuleQuery query);

    SodRule findRuleById(String id);

    SodRule findRuleByCode(String code);

    void insertRule(SodRule rule);

    void updateRule(SodRule rule);

    void softDeleteRule(String id);

    List<SodRolePair> listPairs(String ruleId);

    List<SodRolePair> listAllPairs();

    void replacePairs(String ruleId, List<SodRolePair> pairs);

    PageData<SodConflict> conflictPage(SodConflictQuery query);

    SodConflict findConflictById(String id);

    void insertConflict(SodConflict conflict);

    void updateConflict(SodConflict conflict);

    List<SodConflict> listConflictsByRule(String ruleId);

    PageData<SodScanLog> scanLogPage(SodScanLogQuery query);

    void insertScanLog(SodScanLog log);

    /** 演示授权名册（扫描复现冲突用）。 */
    List<SodDemoGrant> listDemoGrants();
}
