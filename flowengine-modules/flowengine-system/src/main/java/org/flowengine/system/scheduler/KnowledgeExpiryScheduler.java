package org.flowengine.system.scheduler;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.system.domain.SysEventOutbox;
import org.flowengine.system.domain.SysKnowledgeDoc;
import org.flowengine.system.mapper.SysEventOutboxMapper;
import org.flowengine.system.mapper.SysKnowledgeDocMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/**
 * 知识过期提醒调度：扫描 {@code sys_knowledge_doc.expires_at}，对已到期（EXPIRED）与
 * 临期（EXPIRING_SOON，默认 7 天内）文档写结构化审计日志，并写入事件骨架 Outbox
 * （事件类型 {@value #EVENT_TYPE}），供后续运营提醒消费。
 *
 * <p>幂等性：同一进程内按 {@code docId|expiresAt|state} 去重，同一到期状态只写一次事件；
 * 进程重启后会重新提醒一次（当前无持久化提醒标记表，未新增迁移）。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class KnowledgeExpiryScheduler {
    public static final String EVENT_TYPE = "knowledge.doc.expiry.reminder";
    public static final String AUDIT_LOGGER_NAME = "KNOWLEDGE_EXPIRY_AUDIT";
    public static final String STATE_EXPIRED = "EXPIRED";
    public static final String STATE_EXPIRING_SOON = "EXPIRING_SOON";
    public static final int DEFAULT_REMINDER_WINDOW_DAYS = 7;

    private static final Logger AUDIT = LoggerFactory.getLogger(AUDIT_LOGGER_NAME);
    private static final ObjectMapper JSON = new ObjectMapper();

    private final SysKnowledgeDocMapper docMapper;
    private final SysEventOutboxMapper outboxMapper;

    @Value("${flowengine.knowledge.expiry-reminder-days:" + DEFAULT_REMINDER_WINDOW_DAYS + "}")
    private long reminderWindowDays = DEFAULT_REMINDER_WINDOW_DAYS;

    private final Set<String> notified = ConcurrentHashMap.newKeySet();
    private volatile List<Map<String, Object>> lastReminders = List.of();

    @Scheduled(fixedDelayString = "${flowengine.knowledge.expiry-sweep-ms:600000}")
    public void sweepExpiredKnowledge() {
        try {
            int written = TenantHelper.ignore((Supplier<Integer>) this::sweepKnowledgeReminders);
            if (written > 0) log.info("[知识过期调度] 本轮写入 {} 条到期/临期提醒事件", written);
        } catch (Exception e) {
            log.error("[知识过期调度] 扫描知识过期失败", e);
        }
    }

    /** 供单测直调：扫描临期/已到期文档，返回本轮新写入的提醒事件数。 */
    public int sweepKnowledgeReminders() {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime windowEnd = now.plusDays(reminderWindowDays);
        List<SysKnowledgeDoc> due = docMapper.selectList(new LambdaQueryWrapper<SysKnowledgeDoc>()
            .isNotNull(SysKnowledgeDoc::getExpiresAt)
            .le(SysKnowledgeDoc::getExpiresAt, windowEnd));
        if (due == null || due.isEmpty()) {
            lastReminders = List.of();
            return 0;
        }
        List<Map<String, Object>> round = new ArrayList<>();
        int written = 0;
        for (SysKnowledgeDoc d : due) {
            if (d == null || d.getExpiresAt() == null || d.getExpiresAt().isAfter(windowEnd)) continue;
            String state = d.getExpiresAt().isAfter(now) ? STATE_EXPIRING_SOON : STATE_EXPIRED;
            String dedupeKey = d.getDocId() + "|" + d.getExpiresAt() + "|" + state;
            Map<String, Object> reminder = new LinkedHashMap<>();
            reminder.put("docId", d.getDocId());
            reminder.put("tenantId", d.getTenantId());
            reminder.put("title", d.getTitle());
            reminder.put("version", d.getVersion());
            reminder.put("status", d.getStatus());
            reminder.put("expiresAt", String.valueOf(d.getExpiresAt()));
            reminder.put("state", state);
            reminder.put("hoursLeft", ChronoUnit.HOURS.between(now, d.getExpiresAt()));
            reminder.put("reminderAt", String.valueOf(now));
            round.add(reminder);
            if (!notified.add(dedupeKey)) continue;
            try {
                SysEventOutbox box = new SysEventOutbox();
                box.setTenantId(d.getTenantId());
                box.setEventId(UUID.randomUUID().toString());
                box.setEventType(EVENT_TYPE);
                box.setEventVersion("1.0.0");
                box.setAggregateType("knowledge_doc");
                box.setAggregateId(String.valueOf(d.getDocId()));
                box.setPayload(JSON.writeValueAsString(reminder));
                box.setCorrelationId("knowledge-expiry-" + d.getDocId() + "-" + state + "-" + d.getExpiresAt());
                box.setStatus("NEW");
                box.setRetryCount(0);
                box.setCreatedAt(now);
                outboxMapper.insert(box);
                written++;
                AUDIT.warn("[知识过期提醒] state={} tenantId={} docId={} status={} expiresAt={} hoursLeft={} title={}",
                    state, d.getTenantId(), d.getDocId(), d.getStatus(), d.getExpiresAt(), reminder.get("hoursLeft"), d.getTitle());
            } catch (Exception e) {
                notified.remove(dedupeKey);
                log.error("[知识过期调度] 写入提醒事件失败 docId={}", d.getDocId(), e);
            }
        }
        lastReminders = List.copyOf(round);
        return written;
    }

    /** 最近一轮扫描出的到期/临期提醒视图（不含去重语义，供观测/单测断言）。 */
    public List<Map<String, Object>> lastReminders() {
        return lastReminders;
    }
}
