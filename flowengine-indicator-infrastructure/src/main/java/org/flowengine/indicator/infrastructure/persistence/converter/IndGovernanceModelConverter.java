package org.flowengine.indicator.infrastructure.persistence.converter;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.indicator.domain.model.IndAlertInhibition;
import org.flowengine.indicator.domain.model.IndAlertResult;
import org.flowengine.indicator.domain.model.IndAlertRoute;
import org.flowengine.indicator.domain.model.IndAlertRule;
import org.flowengine.indicator.domain.model.IndAlertSilence;
import org.flowengine.indicator.domain.model.IndAssessRow;
import org.flowengine.indicator.domain.model.IndDeptStat;
import org.flowengine.indicator.domain.model.IndHomeSummary;
import org.flowengine.indicator.domain.model.IndMetaLog;
import org.flowengine.indicator.domain.model.IndMetaUser;
import org.flowengine.indicator.domain.model.IndNoticeItem;
import org.flowengine.indicator.domain.model.IndOpsIngestRow;
import org.flowengine.indicator.domain.model.IndOpsTraceRow;
import org.flowengine.indicator.domain.model.IndQualityIssue;
import org.flowengine.indicator.domain.model.IndQualityRow;
import org.flowengine.indicator.domain.model.IndQualityRule;
import org.flowengine.indicator.domain.model.IndRealtimeItem;
import org.flowengine.indicator.domain.model.IndRuleTemplate;
import org.flowengine.indicator.domain.model.IndScene;
import org.flowengine.indicator.domain.model.IndSubscription;
import org.flowengine.indicator.domain.model.IndSupervision;
import org.flowengine.indicator.domain.model.IndTicket;
import org.flowengine.indicator.domain.model.IndTicketFlow;
import org.flowengine.indicator.domain.model.IndTodoConfig;
import org.flowengine.indicator.domain.model.IndTraceChain;
import org.flowengine.indicator.domain.model.IndUnitIngest;
import org.flowengine.indicator.infrastructure.persistence.IndAlertInhibitionPO;
import org.flowengine.indicator.infrastructure.persistence.IndAlertResultPO;
import org.flowengine.indicator.infrastructure.persistence.IndAlertRoutePO;
import org.flowengine.indicator.infrastructure.persistence.IndAlertRulePO;
import org.flowengine.indicator.infrastructure.persistence.IndAlertSilencePO;
import org.flowengine.indicator.infrastructure.persistence.IndAssessScorePO;
import org.flowengine.indicator.infrastructure.persistence.IndHomeStatPO;
import org.flowengine.indicator.infrastructure.persistence.IndMetaUserPO;
import org.flowengine.indicator.infrastructure.persistence.IndNoticePO;
import org.flowengine.indicator.infrastructure.persistence.IndOpsIngestPO;
import org.flowengine.indicator.infrastructure.persistence.IndOpsLogPO;
import org.flowengine.indicator.infrastructure.persistence.IndOpsTracePO;
import org.flowengine.indicator.infrastructure.persistence.IndQualityIssuePO;
import org.flowengine.indicator.infrastructure.persistence.IndQualityMatrixPO;
import org.flowengine.indicator.infrastructure.persistence.IndQualityRulePO;
import org.flowengine.indicator.infrastructure.persistence.IndRealtimePO;
import org.flowengine.indicator.infrastructure.persistence.IndRuleTemplatePO;
import org.flowengine.indicator.infrastructure.persistence.IndScenePO;
import org.flowengine.indicator.infrastructure.persistence.IndSubscriptionPO;
import org.flowengine.indicator.infrastructure.persistence.IndSupervisionPO;
import org.flowengine.indicator.infrastructure.persistence.IndTicketFlowPO;
import org.flowengine.indicator.infrastructure.persistence.IndTicketPO;
import org.flowengine.indicator.infrastructure.persistence.IndTodoConfigPO;

import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

/**
 * 20261115-chenweihua
 * 治理类 PO ↔ 领域模型。SQL 敏感词换名列在此映射回契约字段：
 * fromTime/toTime→from/to、description→desc、tableName/fieldName→table/field。
 * JSON 文本列用共享 ObjectMapper 解析（线程安全）；解析失败显性抛错，不静默吞掉。
 */
public final class IndGovernanceModelConverter {

    private static final ObjectMapper JSON = new ObjectMapper()
        .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false)
        .setSerializationInclusion(JsonInclude.Include.NON_NULL);

    private static final DateTimeFormatter DATETIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final DateTimeFormatter DATETIME_MIN = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private static final TypeReference<List<String>> STRING_LIST = new TypeReference<List<String>>() {
    };
    private static final TypeReference<Map<String, Double>> NUMBER_MAP = new TypeReference<Map<String, Double>>() {
    };
    private static final TypeReference<Map<String, String>> STRING_MAP = new TypeReference<Map<String, String>>() {
    };
    private static final TypeReference<List<Double>> DOUBLE_LIST = new TypeReference<List<Double>>() {
    };
    private static final TypeReference<List<IndDeptStat>> DEPT_STAT_LIST =
            new TypeReference<List<IndDeptStat>>() {
            };
    private static final TypeReference<List<IndUnitIngest>> UNIT_INGEST_LIST =
            new TypeReference<List<IndUnitIngest>>() {
            };

    private IndGovernanceModelConverter() {
    }

    public static IndRuleTemplate toRuleTemplate(IndRuleTemplatePO po) {
        if (po == null) {
            return null;
        }
        IndRuleTemplate t = new IndRuleTemplate();
        t.setId(po.getId());
        t.setType(po.getType());
        t.setName(po.getName());
        return t;
    }

    public static IndAlertRule toRule(IndAlertRulePO po) {
        if (po == null) {
            return null;
        }
        IndAlertRule r = new IndAlertRule();
        r.setId(po.getId());
        r.setIndicatorId(po.getIndicatorId());
        r.setIndicatorName(po.getIndicatorName());
        r.setCaliber(po.getCaliber());
        r.setScene(po.getScene());
        r.setLevel(po.getLevel());
        r.setCycle(po.getCycle());
        r.setEffective(po.getEffective());
        r.setValid(po.getValid());
        r.setTemplateId(po.getTemplateId());
        r.setTemplateName(po.getTemplateName());
        r.setEnabled("1".equals(po.getEnabled()));
        r.setMonitorItem(po.getMonitorItem());
        r.setThresholds(readJson(po.getThresholdsJson(), NUMBER_MAP));
        r.setLevels(po.getLevels());
        r.setGrouping(po.getGrouping() == null ? null : "1".equals(po.getGrouping()));
        r.setSilence(po.getSilence());
        r.setInhibit(po.getInhibit());
        r.setPending(po.getPending());
        r.setEscalation(po.getEscalation());
        return r;
    }

    public static IndAlertResult toResult(IndAlertResultPO po) {
        if (po == null) {
            return null;
        }
        IndAlertResult r = new IndAlertResult();
        r.setId(po.getId());
        r.setIndicatorId(po.getIndicatorId());
        r.setIndicatorName(po.getIndicatorName());
        r.setUnitId(po.getUnitId());
        r.setUnitName(po.getUnitName());
        r.setCycle(po.getCycle());
        r.setValue(toDouble(po.getValue()));
        r.setTarget(toDouble(po.getTarget()));
        r.setDev(toDouble(po.getDev()));
        r.setLevel(po.getLevel());
        r.setStreak(po.getStreak());
        r.setRuleId(po.getRuleId());
        r.setPrecision(toDouble(po.getPrecisionVal()) == null ? null : toDouble(po.getPrecisionVal()).intValue());
        r.setDir(po.getDir());
        r.setGroupId(po.getGroupId());
        r.setSilenced(po.getSilenced() == null ? null : "1".equals(po.getSilenced()));
        r.setInhibited(po.getInhibited() == null ? null : "1".equals(po.getInhibited()));
        r.setFirstSeen(po.getFirstSeen());
        r.setRunbook(po.getRunbook());
        return r;
    }

    public static IndAlertSilence toSilence(IndAlertSilencePO po) {
        if (po == null) {
            return null;
        }
        IndAlertSilence s = new IndAlertSilence();
        s.setId(po.getId());
        s.setName(po.getName());
        s.setScope(po.getScope());
        s.setReason(po.getReason());
        s.setFrom(po.getFromTime());
        s.setTo(po.getToTime());
        s.setEnabled("1".equals(po.getEnabled()));
        return s;
    }

    public static IndAlertInhibition toInhibition(IndAlertInhibitionPO po) {
        if (po == null) {
            return null;
        }
        IndAlertInhibition i = new IndAlertInhibition();
        i.setId(po.getId());
        i.setName(po.getName());
        i.setSource(po.getSource());
        i.setTarget(po.getTarget());
        i.setScope(po.getScope());
        i.setReason(po.getReason());
        i.setEnabled("1".equals(po.getEnabled()));
        return i;
    }

    public static IndAlertRoute toRoute(IndAlertRoutePO po) {
        if (po == null) {
            return null;
        }
        IndAlertRoute r = new IndAlertRoute();
        r.setId(po.getId());
        r.setLevel(po.getLevel());
        r.setScope(po.getScope());
        r.setReceivers(readJson(po.getReceiversJson(), STRING_LIST));
        r.setChannel(po.getChannel());
        r.setEscalateAfter(po.getEscalateAfter());
        r.setEscalation(po.getEscalation());
        r.setEnabled("1".equals(po.getEnabled()));
        return r;
    }

    public static IndQualityRow toQualityRow(IndQualityMatrixPO po) {
        if (po == null) {
            return null;
        }
        IndQualityRow row = new IndQualityRow();
        row.setIndicatorId(po.getIndicatorId());
        row.setIndicatorName(po.getIndicatorName());
        row.setUnitId(po.getUnitId());
        row.setUnitName(po.getUnitName());
        row.setCells(readJson(po.getCellsJson(), STRING_MAP));
        return row;
    }

    public static IndQualityIssue toQualityIssue(IndQualityIssuePO po) {
        if (po == null) {
            return null;
        }
        IndQualityIssue i = new IndQualityIssue();
        i.setId(po.getId());
        i.setIndicatorId(po.getIndicatorId());
        i.setIndicatorName(po.getIndicatorName());
        i.setUnitId(po.getUnitId());
        i.setUnitName(po.getUnitName());
        i.setNature(po.getNature());
        i.setLevel(po.getLevel());
        i.setDesc(po.getDescription());
        i.setFoundAt(po.getFoundAt());
        i.setDays(po.getDays());
        i.setStatus(po.getStatus());
        return i;
    }

    public static IndQualityRule toQualityRule(IndQualityRulePO po) {
        if (po == null) {
            return null;
        }
        IndQualityRule r = new IndQualityRule();
        r.setNature(po.getNature());
        r.setRule(po.getRule());
        r.setItem(po.getItem());
        return r;
    }

    public static IndSupervision toSupervision(IndSupervisionPO po) {
        if (po == null) {
            return null;
        }
        IndSupervision s = new IndSupervision();
        s.setId(po.getId());
        s.setContent(po.getContent());
        s.setDept(po.getDept());
        s.setUnitId(po.getUnitId());
        s.setPlanDate(po.getPlanDate());
        s.setStatus(po.getStatus());
        s.setProgress(po.getProgress());
        s.setType(po.getType());
        s.setUrged(po.getUrged());
        return s;
    }

    public static IndAssessRow toAssessRow(IndAssessScorePO po) {
        if (po == null) {
            return null;
        }
        IndAssessRow a = new IndAssessRow();
        a.setUnitId(po.getUnitId());
        a.setUnitName(po.getUnitName());
        a.setEff(toDouble(po.getEff()));
        a.setQual(toDouble(po.getQual()));
        a.setCoef(toDouble(po.getCoef()));
        a.setLeaderScore(toDouble(po.getLeaderScore()));
        a.setLeaderRemark(po.getLeaderRemark());
        return a;
    }

    public static IndScene toScene(IndScenePO po) {
        if (po == null) {
            return null;
        }
        IndScene s = new IndScene();
        s.setId(po.getId());
        s.setName(po.getName());
        s.setDomain(po.getDomain());
        s.setCat(po.getCat());
        s.setLevel(po.getLevel());
        s.setVisits(po.getVisits());
        s.setApplies(po.getApplies());
        s.setFavorites(po.getFavorites());
        s.setPerm("1".equals(po.getPerm()));
        s.setIndicators(readJson(po.getIndicatorsJson(), STRING_LIST));
        return s;
    }

    public static IndSubscription toSubscription(IndSubscriptionPO po) {
        if (po == null) {
            return null;
        }
        IndSubscription s = new IndSubscription();
        s.setId(po.getId());
        s.setName(po.getName());
        s.setTargetType(po.getTargetType());
        s.setTargetId(po.getTargetId());
        s.setTargetName(po.getTargetName());
        s.setCondition(po.getCondition());
        s.setFrequency(po.getFrequency());
        s.setChannels(readJson(po.getChannelsJson(), STRING_LIST));
        s.setReceivers(readJson(po.getReceiversJson(), STRING_LIST));
        s.setEnabled("1".equals(po.getEnabled()));
        s.setLastSentAt(po.getLastSentAt());
        s.setNextAt(po.getNextAt());
        return s;
    }

    public static IndRealtimeItem toRealtimeItem(IndRealtimePO po) {
        if (po == null) {
            return null;
        }
        IndRealtimeItem i = new IndRealtimeItem();
        i.setId(po.getId());
        i.setName(po.getName());
        i.setUnit(po.getUnit());
        i.setValue(toDouble(po.getValue()));
        i.setYoy(toDouble(po.getYoy()));
        i.setCurve(readJson(po.getCurveJson(), DOUBLE_LIST));
        return i;
    }

    public static IndOpsIngestRow toOpsIngest(IndOpsIngestPO po) {
        if (po == null) {
            return null;
        }
        IndOpsIngestRow r = new IndOpsIngestRow();
        r.setSystem(po.getSystem());
        r.setIndicators(po.getIndicators());
        r.setDirect(po.getDirect());
        r.setRate(toDouble(po.getRate()));
        r.setFreq(po.getFreq());
        r.setStatus(po.getStatus());
        return r;
    }

    public static IndOpsTraceRow toOpsTrace(IndOpsTracePO po) {
        if (po == null) {
            return null;
        }
        IndOpsTraceRow r = new IndOpsTraceRow();
        r.setIndicatorId(po.getIndicatorId());
        r.setIndicatorName(po.getIndicatorName());
        r.setSrcSystem(po.getSrcSystem());
        r.setRealSrc(po.getRealSrc());
        r.setTable(po.getTableName());
        r.setField(po.getFieldName());
        r.setWay(po.getWay());
        r.setFreq(po.getFreq());
        r.setStatus(po.getStatus());
        r.setChain(readJson(po.getChainJson(), IndTraceChain.class));
        return r;
    }

    public static IndMetaUser toMetaUser(IndMetaUserPO po) {
        if (po == null) {
            return null;
        }
        IndMetaUser u = new IndMetaUser();
        u.setName(po.getName());
        u.setRole(po.getRole());
        u.setUnit(po.getUnit());
        u.setLastLogin(po.getLastLogin());
        return u;
    }

    public static IndMetaLog toMetaLog(IndOpsLogPO po) {
        if (po == null) {
            return null;
        }
        IndMetaLog l = new IndMetaLog();
        l.setTime(po.getCreatedAt() == null ? null : po.getCreatedAt().format(DATETIME_MIN));
        l.setUser(po.getUserName());
        l.setAction(po.getAction());
        l.setIp(po.getIp());
        return l;
    }

    public static IndNoticeItem toNotice(IndNoticePO po) {
        if (po == null) {
            return null;
        }
        IndNoticeItem n = new IndNoticeItem();
        n.setId(String.valueOf(po.getId()));
        n.setType(po.getType());
        n.setText(po.getText());
        n.setDate(po.getNoticeDate());
        return n;
    }

    public static IndHomeSummary toHomeSummary(IndHomeStatPO po) {
        if (po == null) {
            return null;
        }
        IndHomeSummary s = new IndHomeSummary();
        s.setTotal(po.getTotal());
        s.setIngested(po.getIngested());
        s.setDirect(po.getDirect());
        s.setManual(po.getManual());
        s.setMonitored(po.getMonitored());
        s.setDeptStats(readJson(po.getDeptStatsJson(), DEPT_STAT_LIST));
        s.setUnitIngest(readJson(po.getUnitIngestJson(), UNIT_INGEST_LIST));
        return s;
    }

    public static IndTodoConfig toTodoConfig(IndTodoConfigPO po) {
        if (po == null) {
            return null;
        }
        IndTodoConfig c = new IndTodoConfig();
        c.setType(po.getType());
        c.setBaseCount(po.getBaseCount());
        c.setRoute(po.getRoute());
        c.setTicketType(po.getTicketType());
        return c;
    }

    /** numeric → double：只在 DB 边界转换，算法层全程 double */
    private static Double toDouble(java.math.BigDecimal value) {
        return value == null ? null : value.doubleValue();
    }

    private static <T> T readJson(String json, TypeReference<T> type) {
        if (json == null || json.isBlank()) {
            return null;
        }
        try {
            return JSON.readValue(json, type);
        } catch (Exception e) {
            throw new IllegalStateException("指标治理 JSON 字段解析失败：" + type.getType(), e);
        }
    }

    private static <T> T readJson(String json, Class<T> type) {
        if (json == null || json.isBlank()) {
            return null;
        }
        try {
            return JSON.readValue(json, type);
        } catch (Exception e) {
            throw new IllegalStateException("指标治理 JSON 字段解析失败：" + type.getSimpleName(), e);
        }
    }

    /** 时间戳格式化（写侧审计留痕用） */
    public static String format(java.time.LocalDateTime time) {
        return time == null ? null : time.format(DATETIME);
    }

    /* ==================== 写方向（B4） ==================== */

    public static IndAlertRulePO toRulePO(IndAlertRule r) {
        if (r == null) {
            return null;
        }
        IndAlertRulePO po = new IndAlertRulePO();
        po.setId(r.getId());
        po.setIndicatorId(r.getIndicatorId());
        po.setIndicatorName(r.getIndicatorName());
        po.setCaliber(r.getCaliber());
        po.setScene(r.getScene());
        po.setLevel(r.getLevel());
        po.setCycle(r.getCycle());
        po.setEffective(r.getEffective());
        po.setValid(r.getValid());
        po.setTemplateId(r.getTemplateId());
        po.setTemplateName(r.getTemplateName());
        po.setEnabled(Boolean.TRUE.equals(r.getEnabled()) ? "1" : "0");
        po.setMonitorItem(r.getMonitorItem());
        po.setThresholdsJson(writeJson(r.getThresholds()));
        po.setLevels(r.getLevels());
        po.setGrouping(r.getGrouping() == null ? null : (r.getGrouping() ? "1" : "0"));
        po.setSilence(r.getSilence());
        po.setInhibit(r.getInhibit());
        po.setPending(r.getPending());
        po.setEscalation(r.getEscalation());
        return po;
    }

    public static IndAlertSilencePO toSilencePO(IndAlertSilence s) {
        if (s == null) {
            return null;
        }
        IndAlertSilencePO po = new IndAlertSilencePO();
        po.setId(s.getId());
        po.setName(s.getName());
        po.setScope(s.getScope());
        po.setReason(s.getReason());
        po.setFromTime(s.getFrom());
        po.setToTime(s.getTo());
        po.setEnabled(Boolean.TRUE.equals(s.getEnabled()) ? "1" : "0");
        return po;
    }

    public static IndAlertInhibitionPO toInhibitionPO(IndAlertInhibition i) {
        if (i == null) {
            return null;
        }
        IndAlertInhibitionPO po = new IndAlertInhibitionPO();
        po.setId(i.getId());
        po.setName(i.getName());
        po.setSource(i.getSource());
        po.setTarget(i.getTarget());
        po.setScope(i.getScope());
        po.setReason(i.getReason());
        po.setEnabled(Boolean.TRUE.equals(i.getEnabled()) ? "1" : "0");
        return po;
    }

    public static IndAlertRoutePO toRoutePO(IndAlertRoute r) {
        if (r == null) {
            return null;
        }
        IndAlertRoutePO po = new IndAlertRoutePO();
        po.setId(r.getId());
        po.setLevel(r.getLevel());
        po.setScope(r.getScope());
        po.setReceiversJson(writeJson(r.getReceivers()));
        po.setChannel(r.getChannel());
        po.setEscalateAfter(r.getEscalateAfter());
        po.setEscalation(r.getEscalation());
        po.setEnabled(Boolean.TRUE.equals(r.getEnabled()) ? "1" : "0");
        return po;
    }

    public static IndSubscriptionPO toSubscriptionPO(IndSubscription s) {
        if (s == null) {
            return null;
        }
        IndSubscriptionPO po = new IndSubscriptionPO();
        po.setId(s.getId());
        po.setName(s.getName());
        po.setTargetType(s.getTargetType());
        po.setTargetId(s.getTargetId());
        po.setTargetName(s.getTargetName());
        po.setCondition(s.getCondition());
        po.setFrequency(s.getFrequency());
        po.setChannelsJson(writeJson(s.getChannels()));
        po.setReceiversJson(writeJson(s.getReceivers()));
        po.setEnabled(Boolean.TRUE.equals(s.getEnabled()) ? "1" : "0");
        po.setLastSentAt(s.getLastSentAt());
        po.setNextAt(s.getNextAt());
        return po;
    }

    public static IndTicketPO toTicketPO(IndTicket t) {
        if (t == null) {
            return null;
        }
        IndTicketPO po = new IndTicketPO();
        po.setId(t.getId());
        po.setType(t.getType());
        po.setIndicatorId(t.getIndicatorId());
        po.setIndicatorName(t.getIndicatorName());
        po.setUnitId(t.getUnitId());
        po.setUnitName(t.getUnitName());
        po.setTitle(t.getTitle());
        po.setInitiator(t.getInitiator());
        po.setCreatedAt(t.getCreatedAt());
        po.setStatus(t.getStatus());
        po.setLevel(t.getLevel());
        po.setFeedback(t.getFeedback());
        po.setAwaitConfirm(Boolean.TRUE.equals(t.getAwaitConfirm()) ? "1" : "0");
        return po;
    }

    public static IndTicketFlowPO toTicketFlowPO(String ticketId, IndTicketFlow f, int sortNo) {
        if (f == null) {
            return null;
        }
        IndTicketFlowPO po = new IndTicketFlowPO();
        po.setTicketId(ticketId);
        po.setStep(f.getStep());
        po.setActor(f.getActor());
        po.setFlowTime(f.getTime());
        po.setDone(Boolean.TRUE.equals(f.getDone()) ? "1" : "0");
        po.setSortNo(sortNo);
        return po;
    }

    public static IndSupervisionPO toSupervisionPO(IndSupervision s) {
        if (s == null) {
            return null;
        }
        IndSupervisionPO po = new IndSupervisionPO();
        po.setId(s.getId());
        po.setContent(s.getContent());
        po.setDept(s.getDept());
        po.setUnitId(s.getUnitId());
        po.setPlanDate(s.getPlanDate());
        po.setStatus(s.getStatus());
        po.setProgress(s.getProgress());
        po.setType(s.getType());
        po.setUrged(s.getUrged());
        return po;
    }

    /** 实时值写方向（采集链路）：value/yoy double→BigDecimal 只在 DB 边界转换；curve 序列化为 JSON 文本 */
    public static IndRealtimePO toRealtimePO(IndRealtimeItem i) {
        if (i == null) {
            return null;
        }
        IndRealtimePO po = new IndRealtimePO();
        po.setId(i.getId());
        po.setName(i.getName());
        po.setUnit(i.getUnit());
        po.setValue(i.getValue() == null ? null : java.math.BigDecimal.valueOf(i.getValue()));
        po.setYoy(i.getYoy() == null ? null : java.math.BigDecimal.valueOf(i.getYoy()));
        po.setCurveJson(writeJson(i.getCurve()));
        return po;
    }

    /** 首页统计写方向（企业级快照）：rate/demoCount 是读侧现算量，不落表；deptStats/unitIngest 序列化 JSON */
    public static IndHomeStatPO toHomeStatPO(IndHomeSummary s) {
        if (s == null) {
            return null;
        }
        IndHomeStatPO po = new IndHomeStatPO();
        po.setTotal(s.getTotal());
        po.setIngested(s.getIngested());
        po.setDirect(s.getDirect());
        po.setManual(s.getManual());
        po.setMonitored(s.getMonitored());
        po.setDeptStatsJson(writeJson(s.getDeptStats()));
        po.setUnitIngestJson(writeJson(s.getUnitIngest()));
        return po;
    }

    private static String writeJson(Object value) {
        if (value == null) {
            return null;
        }
        try {
            return JSON.writeValueAsString(value);
        } catch (Exception e) {
            throw new IllegalStateException("指标治理 JSON 字段序列化失败", e);
        }
    }
}
