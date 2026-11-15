package org.flowengine.indicator.domain.repository;

import org.flowengine.indicator.domain.model.IndAlertInhibition;
import org.flowengine.indicator.domain.model.IndAlertResult;
import org.flowengine.indicator.domain.model.IndAlertRoute;
import org.flowengine.indicator.domain.model.IndAlertRule;
import org.flowengine.indicator.domain.model.IndAlertSilence;
import org.flowengine.indicator.domain.model.IndPage;
import org.flowengine.indicator.domain.model.IndQuery;
import org.flowengine.indicator.domain.model.IndRuleTemplate;

import java.util.List;

/**
 * 20261115-chenweihua
 * 告警治理仓储端口（规则/模板/结果/静默/抑制/路由）。
 */
public interface IndAlertRepository {

    /** 预警规则：按 indicatorId 过滤 + 分页；无 sort 时 DB 分页，有 sort 时应用层内存排序 */
    IndPage<IndAlertRule> findRules(IndQuery query);

    /** 规则模板全量（按 id 升序，契约 id 是数字） */
    List<IndRuleTemplate> findRuleTemplates();

    /** 告警结果：按 level/unitId/indicatorId 过滤 + 分页 */
    IndPage<IndAlertResult> findResults(IndQuery query);

    /** 静默窗口全量 */
    List<IndAlertSilence> findSilences();

    /** 抑制配置全量 */
    List<IndAlertInhibition> findInhibitions();

    /** 通知路由全量 */
    List<IndAlertRoute> findRoutes();

    /** 全部告警结果（供元监控口径统计，不分页） */
    List<IndAlertResult> findAllResults();

    /** 按 id 查规则；不存在返回 null */
    IndAlertRule findRuleById(String id);

    /** 六元组重复校验（排除自身 id）：返回重复规则 id，无重复返回 null */
    String findDuplicateRuleId(IndAlertRule rule);

    /** 保存规则（id 存在则更新，否则插入） */
    void saveRule(IndAlertRule rule);

    /** 规则启停 */
    void updateRuleEnabled(String id, boolean enabled);

    /** 保存静默窗口（id 存在则更新，否则插入） */
    void saveSilence(IndAlertSilence silence);

    /** 保存抑制配置（id 存在则更新，否则插入） */
    void saveInhibition(IndAlertInhibition inhibition);

    /** 保存通知路由（id 存在则更新，否则插入） */
    void saveRoute(IndAlertRoute route);
}
