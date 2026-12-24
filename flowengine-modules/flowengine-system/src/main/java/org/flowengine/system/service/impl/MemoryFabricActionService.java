package org.flowengine.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantIsolationGuard;
import org.flowengine.system.domain.SysMemoryAudit;
import org.flowengine.system.domain.SysMemoryEntry;
import org.flowengine.system.mapper.SysMemoryAuditMapper;
import org.flowengine.system.mapper.SysMemoryEntryMapper;
import org.flowengine.system.service.MemoryFabricActionPort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Memory Fabric：五类记忆、TTL、冲突覆盖、清除审计与 Context Graph 组装。 */
@Service
@Transactional(rollbackFor = Exception.class)
@RequiredArgsConstructor
public class MemoryFabricActionService implements MemoryFabricActionPort {
    private static final Set<String> TYPES = Set.of("WORK", "EPISODIC", "SEMANTIC", "PROCEDURAL", "ORG");
    private final SysMemoryEntryMapper entryMapper;
    private final SysMemoryAuditMapper auditMapper;

    @Override
    public Map<String, Object> write(Map<String, Object> body) {
        LoginUser u = requireWrite();
        String tenantId = TenantIsolationGuard.requireTenantId();
        String type = str(body.get("memoryType"));
        if (type == null || !TYPES.contains(type)) throw new ServiceException("[MEMORY_TYPE_INVALID] 支持 " + TYPES);
        String content = str(body.get("content"));
        if (content == null || content.isBlank()) throw new ServiceException("[MEMORY_CONTENT_REQUIRED]");
        String subject = str(body.get("subjectId"));
        String key = str(body.get("memoryKey"));
        String conflict = null;
        SysMemoryEntry prev = null;
        if (key != null && !key.isBlank()) {
            List<SysMemoryEntry> same = entryMapper.selectList(new LambdaQueryWrapper<SysMemoryEntry>()
                .eq(SysMemoryEntry::getTenantId, tenantId).eq(SysMemoryEntry::getMemoryType, type)
                .eq(SysMemoryEntry::getSubjectId, subject).eq(SysMemoryEntry::getMemoryKey, key)
                .eq(SysMemoryEntry::getStatus, "ACTIVE"));
            for (SysMemoryEntry p : same) {
                if (!content.equals(p.getContent())) { prev = p; conflict = "CONFLICT_SUPERSEDED"; }
            }
        }
        SysMemoryEntry m = new SysMemoryEntry();
        m.setTenantId(tenantId); m.setMemoryType(type); m.setSubjectId(subject); m.setMemoryKey(key);
        m.setContent(content);
        String sum = str(body.get("summary"));
        m.setSummary(sum == null ? (content.length() > 120 ? content.substring(0, 120) : content) : sum);
        m.setConfidence(body.get("confidence") == null ? new BigDecimal("0.8") : new BigDecimal(String.valueOf(body.get("confidence"))));
        m.setSource(str(body.get("source")) == null ? "manual" : str(body.get("source")));
        m.setVersion(prev == null ? 1 : prev.getVersion() + 1);
        m.setStatus("ACTIVE");
        if (body.get("ttlSeconds") != null) {
            m.setExpiresAt(LocalDateTime.now().plusSeconds(Long.parseLong(String.valueOf(body.get("ttlSeconds")))));
        }
        LocalDateTime now = LocalDateTime.now();
        m.setCreatedAt(now); m.setUpdatedAt(now);
        entryMapper.insert(m);
        if (prev != null) {
            prev.setStatus("SUPERSEDED"); prev.setUpdatedAt(now); entryMapper.updateById(prev);
            audit(tenantId, prev.getMemoryId(), "CONFLICT_SUPERSEDED", u.getUserId(), "by memory " + m.getMemoryId());
        }
        audit(tenantId, m.getMemoryId(), "WRITE", u.getUserId(), type);
        Map<String, Object> out = view(m);
        out.put("conflict", conflict);
        return out;
    }

    @Override
    public List<Map<String, Object>> search(String memoryType, String subjectId, String query, Integer limit) {
        requireRead();
        List<Map<String, Object>> out = new ArrayList<>();
        for (SysMemoryEntry m : queryEntries(memoryType, subjectId, query, limit)) out.add(view(m));
        return out;
    }

    @Override
    public Map<String, Object> delete(Long memoryId) {
        LoginUser u = requireWrite();
        String tenantId = TenantIsolationGuard.requireTenantId();
        SysMemoryEntry m = entryMapper.selectOne(new LambdaQueryWrapper<SysMemoryEntry>()
            .eq(SysMemoryEntry::getMemoryId, memoryId).eq(SysMemoryEntry::getTenantId, tenantId));
        if (m == null) throw new ServiceException("[MEMORY_NOT_FOUND]");
        m.setStatus("DELETED"); m.setUpdatedAt(LocalDateTime.now());
        entryMapper.updateById(m);
        audit(tenantId, memoryId, "DELETE", u.getUserId(), "soft delete + audit");
        return Map.of("memoryId", memoryId, "status", "DELETED", "auditable", true);
    }

    @Override
    public List<Map<String, Object>> audit(Long memoryId) {
        requireRead();
        List<Map<String, Object>> out = new ArrayList<>();
        for (SysMemoryAudit a : auditMapper.selectList(new LambdaQueryWrapper<SysMemoryAudit>()
            .eq(SysMemoryAudit::getTenantId, TenantIsolationGuard.requireTenantId())
            .eq(SysMemoryAudit::getMemoryId, memoryId).orderByAsc(SysMemoryAudit::getAuditId))) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("action", a.getAction()); m.put("actor", a.getActor()); m.put("detail", a.getDetail()); m.put("createdAt", a.getCreatedAt());
            out.add(m);
        }
        return out;
    }

    @Override
    public Map<String, Object> contextGraph(String subjectId, String query, Integer budgetTokens) {
        requireRead();
        int budget = budgetTokens == null ? 2000 : Math.max(200, Math.min(8000, budgetTokens));
        List<SysMemoryEntry> rows = queryEntries(null, subjectId, query, 50);
        List<Map<String, Object>> memories = new ArrayList<>();
        int used = 0;
        for (SysMemoryEntry m : rows) {
            int tokens = Math.max(20, m.getContent().length() / 2);
            if (used + tokens > budget) break;
            used += tokens;
            Map<String, Object> x = view(m); x.put("tokens", tokens); memories.add(x);
        }
        Map<String, Object> graph = new LinkedHashMap<>();
        graph.put("subjectId", subjectId);
        graph.put("nodes", Map.of(
            "objects", List.of("OaTask", "FormDesign", "OaNotice"),
            "events", List.of("NoticePublished", "FormDesignPublished", "TaskCreated"),
            "memories", memories.stream().map(x -> x.get("memoryId")).toList(),
            "knowledge", List.of()));
        graph.put("memories", memories);
        graph.put("tokenBudget", budget);
        graph.put("tokensUsed", used);
        graph.put("truncated", memories.size() < rows.size());
        graph.put("relevance", memories.isEmpty() ? 0.0 : Math.min(1.0, (double) memories.size() / Math.max(1, Math.min(rows.size(), 5))));
        graph.put("baselineTokens", Math.min(4 * budget, rows.stream().mapToInt(x -> Math.max(20, x.getContent().length() / 2)).sum()));
        return graph;
    }

    private List<SysMemoryEntry> queryEntries(String type, String subject, String query, Integer limit) {
        LambdaQueryWrapper<SysMemoryEntry> q = new LambdaQueryWrapper<SysMemoryEntry>()
            .eq(SysMemoryEntry::getTenantId, TenantIsolationGuard.requireTenantId())
            .eq(SysMemoryEntry::getStatus, "ACTIVE")
            .and(w -> w.isNull(SysMemoryEntry::getExpiresAt).or().gt(SysMemoryEntry::getExpiresAt, LocalDateTime.now()))
            .orderByDesc(SysMemoryEntry::getUpdatedAt).last("limit " + Math.max(1, Math.min(limit == null ? 20 : limit, 100)));
        if (type != null && !type.isBlank()) q.eq(SysMemoryEntry::getMemoryType, type);
        if (subject != null && !subject.isBlank()) q.eq(SysMemoryEntry::getSubjectId, subject);
        if (query != null && !query.isBlank()) q.like(SysMemoryEntry::getContent, query);
        return entryMapper.selectList(q);
    }

    private void audit(String tenantId, Long memoryId, String action, Long actor, String detail) {
        SysMemoryAudit a = new SysMemoryAudit();
        a.setTenantId(tenantId); a.setMemoryId(memoryId); a.setAction(action); a.setActor(actor); a.setDetail(detail); a.setCreatedAt(LocalDateTime.now());
        auditMapper.insert(a);
    }

    private Map<String, Object> view(SysMemoryEntry m) {
        Map<String, Object> x = new LinkedHashMap<>();
        x.put("memoryId", m.getMemoryId()); x.put("memoryType", m.getMemoryType()); x.put("subjectId", m.getSubjectId());
        x.put("memoryKey", m.getMemoryKey()); x.put("content", m.getContent()); x.put("summary", m.getSummary());
        x.put("confidence", m.getConfidence()); x.put("source", m.getSource()); x.put("version", m.getVersion());
        x.put("status", m.getStatus()); x.put("expiresAt", m.getExpiresAt()); x.put("updatedAt", m.getUpdatedAt());
        return x;
    }
    private String str(Object o) { return o == null ? null : String.valueOf(o); }
    private LoginUser requireRead() { return require("system:config:list"); }
    private LoginUser requireWrite() { return require("system:config:edit"); }
    private LoginUser require(String p) {
        LoginUser u = LoginHelper.getLoginUser();
        if (u == null || u.getUserId() == null) throw new ServiceException("[MEMORY_FORBIDDEN] 未登录");
        if (!LoginHelper.isSuperAdmin(u.getUserId()) && (u.getMenuPermission() == null || !u.getMenuPermission().contains(p))) {
            throw new ServiceException("[MEMORY_FORBIDDEN] 缺少权限: " + p);
        }
        TenantIsolationGuard.requireTenantId();
        return u;
    }
}