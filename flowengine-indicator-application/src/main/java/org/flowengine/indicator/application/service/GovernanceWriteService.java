package org.flowengine.indicator.application.service;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.indicator.application.support.IndAuditWriter;
import org.flowengine.indicator.application.support.IndCacheSupport;
import org.flowengine.indicator.domain.model.IndAlertInhibition;
import org.flowengine.indicator.domain.model.IndAlertRoute;
import org.flowengine.indicator.domain.model.IndAlertRule;
import org.flowengine.indicator.domain.model.IndAlertSilence;
import org.flowengine.indicator.domain.model.IndIndicator;
import org.flowengine.indicator.domain.repository.IndAlertRepository;
import org.flowengine.indicator.domain.repository.IndIndicatorRepository;
import org.flowengine.indicator.domain.support.IndNotifyChannels;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Map;

/**
 * 20261115-chenweihua
 * 治理域写应用服务（B4：规则保存/启停、静默、抑制、路由，5 端点）。
 * 只注入 Repository 端口；校验手写 if＋ServiceException；事务内审计＋写后缓存失效。
 *
 * <p>校验口径：规则六元组唯一（409）＋等级数 2~4（400，任务书比演示层严）；
 * 静默窗口时间格式/先后/重叠（400/409）；抑制范围非空（400）；路由渠道必须 available（400）。
 * 渠道可用性事实源是 IndNotifyChannels（与读端点 notifyChannels 同一份目录）。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class GovernanceWriteService {

    private final IndAlertRepository alertRepository;
    private final IndIndicatorRepository indicatorRepository;
    private final IndCacheSupport cacheSupport;
    private final IndAuditWriter auditWriter;

    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    /** 6. 保存预警规则（契约 alertRuleSave → {id}） */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> saveRule(IndAlertRule rule) {
        if (rule == null) {
            throw new ServiceException("规则内容不能为空", 400);
        }
        if (StringUtils.isBlank(rule.getIndicatorId())) {
            throw new ServiceException("预警规则必须关联指标", 400);
        }
        if (rule.getLevels() == null || rule.getLevels() < 2 || rule.getLevels() > 4) {
            throw new ServiceException("预警等级须为 2~4 个", 400);
        }
        String dup = alertRepository.findDuplicateRuleId(rule);
        if (dup != null) {
            throw new ServiceException("违反规则唯一性：指标＋口径＋适用场景＋监测层级＋生效时间＋监测周期 已存在规则 " + dup, 409);
        }
        boolean isNew = StringUtils.isBlank(rule.getId());
        String before = isNew ? null : auditWriter.snapshot(alertRepository.findRuleById(rule.getId()));
        if (isNew) {
            rule.setId(IdWorker.getIdStr());
            IndIndicator ind = indicatorRepository.findById(rule.getIndicatorId());
            rule.setIndicatorName(ind != null ? ind.getName() : rule.getIndicatorId());
            if (rule.getEnabled() == null) {
                rule.setEnabled(true);
            }
        }
        alertRepository.saveRule(rule);
        auditWriter.write("保存预警规则", "alertRule", rule.getId(), before, auditWriter.snapshot(rule));
        cacheSupport.evictGovernanceCaches();
        return Map.of("id", rule.getId());
    }

    /** 7. 规则启停（契约 alertRuleToggle → {id}） */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> toggleRule(String id) {
        IndAlertRule rule = alertRepository.findRuleById(id);
        if (rule == null) {
            throw new ServiceException("预警规则不存在：" + (id != null ? id : ""), 404);
        }
        String before = auditWriter.snapshot(rule);
        boolean enabled = !Boolean.TRUE.equals(rule.getEnabled());
        alertRepository.updateRuleEnabled(id, enabled);
        rule.setEnabled(enabled);
        auditWriter.write("启停预警规则", "alertRule", id, before, auditWriter.snapshot(rule));
        cacheSupport.evictGovernanceCaches();
        return Map.of("id", id);
    }

    /** 17. 保存静默窗口（契约 silenceSave → {id}）：不得与既有启用中的静默重叠 */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> saveSilence(IndAlertSilence silence) {
        if (silence == null) {
            throw new ServiceException("静默配置不能为空", 400);
        }
        if (StringUtils.isBlank(silence.getFrom()) || StringUtils.isBlank(silence.getTo())) {
            throw new ServiceException("静默窗口起止时间不能为空", 400);
        }
        LocalDateTime from = parseTime(silence.getFrom());
        LocalDateTime to = parseTime(silence.getTo());
        if (!from.isBefore(to)) {
            throw new ServiceException("静默窗口开始时间必须早于结束时间", 400);
        }
        for (IndAlertSilence existing : alertRepository.findSilences()) {
            if (existing.getId() != null && existing.getId().equals(silence.getId())) {
                continue;
            }
            if (!Boolean.TRUE.equals(existing.getEnabled())) {
                continue;
            }
            LocalDateTime existFrom = tryParseTime(existing.getFrom());
            LocalDateTime existTo = tryParseTime(existing.getTo());
            if (existFrom == null || existTo == null) {
                continue;
            }
            // 区间重叠判定：fromA < toB && fromB < toA
            if (from.isBefore(existTo) && existFrom.isBefore(to)) {
                throw new ServiceException("静默窗口与既有静默「" + existing.getName() + "」时间重叠", 409);
            }
        }
        boolean isNew = StringUtils.isBlank(silence.getId());
        String before = null;
        if (!isNew) {
            before = auditWriter.snapshot(alertRepository.findSilences().stream()
                .filter(s -> silence.getId().equals(s.getId())).findFirst().orElse(null));
        } else {
            silence.setId(IdWorker.getIdStr());
        }
        alertRepository.saveSilence(silence);
        auditWriter.write("保存静默窗口", "alertSilence", silence.getId(), before, auditWriter.snapshot(silence));
        cacheSupport.evictGovernanceCaches();
        return Map.of("id", silence.getId());
    }

    /** 18. 保存抑制配置（契约 inhibitionSave → {id}）：抑制范围不得为空 */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> saveInhibition(IndAlertInhibition inhibition) {
        if (inhibition == null) {
            throw new ServiceException("抑制配置不能为空", 400);
        }
        if (StringUtils.isBlank(inhibition.getScope())) {
            throw new ServiceException("抑制范围不得为空", 400);
        }
        boolean isNew = StringUtils.isBlank(inhibition.getId());
        String before = null;
        if (!isNew) {
            before = auditWriter.snapshot(alertRepository.findInhibitions().stream()
                .filter(i -> inhibition.getId().equals(i.getId())).findFirst().orElse(null));
        } else {
            inhibition.setId(IdWorker.getIdStr());
        }
        alertRepository.saveInhibition(inhibition);
        auditWriter.write("保存抑制配置", "alertInhibition", inhibition.getId(), before, auditWriter.snapshot(inhibition));
        cacheSupport.evictGovernanceCaches();
        return Map.of("id", inhibition.getId());
    }

    /** 19. 保存通知路由（契约 routeSave → {id}）：渠道必须 available=true */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> saveRoute(IndAlertRoute route) {
        if (route == null) {
            throw new ServiceException("通知路由不能为空", 400);
        }
        if (StringUtils.isBlank(route.getChannel())) {
            throw new ServiceException("通知渠道不能为空", 400);
        }
        if (!IndNotifyChannels.available(route.getChannel())) {
            throw new ServiceException("通知渠道不可用：" + route.getChannel(), 400);
        }
        boolean isNew = StringUtils.isBlank(route.getId());
        String before = null;
        if (!isNew) {
            before = auditWriter.snapshot(alertRepository.findRoutes().stream()
                .filter(r -> route.getId().equals(r.getId())).findFirst().orElse(null));
        } else {
            route.setId(IdWorker.getIdStr());
        }
        alertRepository.saveRoute(route);
        auditWriter.write("保存通知路由", "alertRoute", route.getId(), before, auditWriter.snapshot(route));
        cacheSupport.evictGovernanceCaches();
        return Map.of("id", route.getId());
    }

    /* ==================== 内部工具 ==================== */

    private LocalDateTime parseTime(String text) {
        LocalDateTime time = tryParseTime(text);
        if (time == null) {
            throw new ServiceException("静默窗口时间格式须为 yyyy-MM-dd HH:mm", 400);
        }
        return time;
    }

    private LocalDateTime tryParseTime(String text) {
        if (StringUtils.isBlank(text)) {
            return null;
        }
        try {
            return LocalDateTime.parse(text, TIME_FORMAT);
        } catch (Exception e) {
            return null;
        }
    }
}