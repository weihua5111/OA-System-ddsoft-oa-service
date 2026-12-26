package org.flowengine.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantIsolationGuard;
import org.flowengine.system.domain.SysEvalRun;
import org.flowengine.system.domain.SysOpsActionEvent;
import org.flowengine.system.domain.SysPromptSkill;
import org.flowengine.system.mapper.SysOpsActionEventMapper;
import org.flowengine.system.mapper.SysPromptSkillMapper;
import org.flowengine.system.service.PromptSkillActionPort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.*;

/** Prompt/Skill 注册、评测门禁、灰度、5 分钟回滚与运行时解析。 */
@Service
@Transactional(rollbackFor = Exception.class)
@RequiredArgsConstructor
public class PromptSkillActionService implements PromptSkillActionPort {
    private final SysPromptSkillMapper mapper;
    private final EvalOpsActionService evalOps;
    /** 解析追踪落库（sys_ops_action_event）：记录解析到的版本与校验和，使 resolve 的 traceable=true 成立。 */
    private final SysOpsActionEventMapper traceMapper;

    @Override
    public Map<String, Object> register(Map<String, Object> body) {
        LoginUser u = requireWrite();
        String tenantId = TenantIsolationGuard.requireTenantId();
        String code = str(body.get("code")), version = str(body.get("version")), kind = str(body.get("kind"));
        String content = str(body.get("content")), suite = str(body.get("evalSuite"));
        if (code == null || version == null || content == null || suite == null || kind == null) throw new ServiceException("[PS_FIELDS_REQUIRED]");
        if (!List.of("PROMPT", "SKILL").contains(kind)) throw new ServiceException("[PS_KIND_INVALID]");
        if (!version.matches("^\\d+\\.\\d+\\.\\d+$")) throw new ServiceException("[PS_VERSION_SEMVER]");
        if (find(tenantId, code, version) != null) throw new ServiceException("[PS_VERSION_EXISTS]");
        SysPromptSkill p = new SysPromptSkill();
        p.setTenantId(tenantId); p.setCode(code); p.setName(str(body.get("name")) == null ? code : str(body.get("name")));
        p.setKind(kind); p.setVersion(version); p.setContent(content); p.setEvalSuite(suite);
        p.setEvalStatus("PENDING"); p.setEvalScore(BigDecimal.ZERO); p.setTrafficPercent(0); p.setStatus("DRAFT");
        p.setChecksum(sha256(content)); p.setCreatedBy(u.getUserId());
        LocalDateTime now = LocalDateTime.now(); p.setCreatedAt(now); p.setUpdatedAt(now);
        mapper.insert(p);
        return view(p);
    }

    /** 旧入口：不再接受调用方传入分数，防止调用方自报高分自证通过。 */
    @Override
    public Map<String, Object> submitEval(String code, String version, Double score) {
        throw new ServiceException("[PS_EVAL_REQUIRED] 不再接受调用方传入评测分数，必须提交真实评测运行 evalRunId");
    }

    /**
     * 只接收真实评测运行 ID：分数与通过状态回填自 EvalOpsActionService 落库的 sys_eval_run 结果；
     * 查不到 run、run 不属于该评测集/版本或 run 未通过时均不得置 PASSED。
     */
    public Map<String, Object> submitEval(String code, String version, Long evalRunId) {
        requireWrite();
        SysPromptSkill p = require(code, version);
        if (!List.of("DRAFT", "REVIEWED").contains(p.getStatus())) throw new ServiceException("[PS_EVAL_STATE_INVALID]");
        if (evalRunId == null) throw new ServiceException("[PS_EVAL_REQUIRED] 必须提供真实评测运行 evalRunId");
        SysEvalRun run = evalOps.findRunForGate(evalRunId);
        if (run == null) throw new ServiceException("[PS_EVAL_RUN_NOT_FOUND] 评测运行不存在: " + evalRunId);
        if (!Objects.equals(run.getSuiteCode(), p.getEvalSuite()))
            throw new ServiceException("[PS_EVAL_RUN_MISMATCH] 评测运行不属于评测集: " + p.getEvalSuite());
        if (run.getTargetType() != null && !run.getTargetType().equalsIgnoreCase(p.getKind()))
            throw new ServiceException("[PS_EVAL_RUN_MISMATCH] 评测目标类型不匹配: " + run.getTargetType());
        if (run.getTargetVersion() != null && !run.getTargetVersion().equals(p.getVersion()))
            throw new ServiceException("[PS_EVAL_RUN_MISMATCH] 评测目标版本不匹配: " + run.getTargetVersion());
        boolean passed = Boolean.TRUE.equals(run.getGatePassed()) && "PASSED".equals(run.getStatus());
        BigDecimal s = (run.getScore() == null ? BigDecimal.ZERO : run.getScore()).setScale(4, RoundingMode.HALF_UP);
        p.setEvalScore(s); p.setEvalStatus(passed ? "PASSED" : "FAILED");
        p.setStatus("REVIEWED"); p.setUpdatedAt(LocalDateTime.now()); mapper.updateById(p);
        Map<String, Object> out = view(p);
        out.put("evalRunId", evalRunId); out.put("runStatus", run.getStatus()); out.put("passed", passed);
        return out;
    }

    @Override
    public Map<String, Object> approve(String code, String version) {
        LoginUser u = requireWrite();
        SysPromptSkill p = require(code, version);
        if (!"PASSED".equals(p.getEvalStatus())) throw new ServiceException("[PS_EVAL_NOT_PASSED] 未评测通过不得上线");
        Map<String, Object> gate = evalOps.ciGate(p.getKind(), p.getVersion(), p.getEvalSuite());
        if (!Boolean.TRUE.equals(gate.get("allowed")))
            throw new ServiceException("[PS_EVAL_GATE_FAILED] 评测门禁未通过，不得上线: " + gate.get("reason"));
        p.setApprovedBy(u.getUserId()); p.setStatus("GRAY"); p.setTrafficPercent(10);
        p.setUpdatedAt(LocalDateTime.now()); mapper.updateById(p);
        return view(p);
    }

    @Override
    public Map<String, Object> gray(String code, String version, Integer percent) {
        requireWrite();
        SysPromptSkill p = require(code, version);
        if (!"PASSED".equals(p.getEvalStatus())) throw new ServiceException("[PS_EVAL_NOT_PASSED]");
        if (!List.of("GRAY", "REVIEWED", "ACTIVE").contains(p.getStatus())) throw new ServiceException("[PS_GRAY_STATE_INVALID]");
        int pct = Math.max(0, Math.min(100, percent == null ? 10 : percent));
        if (pct == 100) {
            for (SysPromptSkill old : mapper.selectList(new LambdaQueryWrapper<SysPromptSkill>()
                .eq(SysPromptSkill::getTenantId, p.getTenantId()).eq(SysPromptSkill::getCode, code).eq(SysPromptSkill::getStatus, "ACTIVE"))) {
                if (!Objects.equals(old.getPsId(), p.getPsId())) { old.setStatus("DEPRECATED"); old.setTrafficPercent(0); mapper.updateById(old); }
            }
            p.setStatus("ACTIVE");
        } else if (pct > 0) {
            p.setStatus("GRAY");
        }
        p.setTrafficPercent(pct); p.setUpdatedAt(LocalDateTime.now()); mapper.updateById(p);
        return view(p);
    }

    @Override
    public Map<String, Object> rollback(String code, String toVersion) {
        requireWrite();
        String tenantId = TenantIsolationGuard.requireTenantId();
        SysPromptSkill target = require(code, toVersion);
        if (!"PASSED".equals(target.getEvalStatus())) throw new ServiceException("[PS_ROLLBACK_TARGET_NOT_EVALUATED]");
        String currentVersion = null;
        for (SysPromptSkill p : mapper.selectList(new LambdaQueryWrapper<SysPromptSkill>()
            .eq(SysPromptSkill::getTenantId, tenantId).eq(SysPromptSkill::getCode, code)
            .in(SysPromptSkill::getStatus, List.of("ACTIVE", "GRAY")))) {
            if (!Objects.equals(p.getPsId(), target.getPsId())) {
                currentVersion = p.getVersion();
                p.setStatus("ROLLED_BACK"); p.setTrafficPercent(0); p.setUpdatedAt(LocalDateTime.now()); mapper.updateById(p);
            }
        }
        target.setStatus("ACTIVE"); target.setTrafficPercent(100); target.setRolledBackFrom(currentVersion);
        target.setUpdatedAt(LocalDateTime.now()); mapper.updateById(target);
        Map<String, Object> out = view(target); out.put("rollbackTimeBudgetSeconds", 300); return out;
    }

    @Override
    public Map<String, Object> resolve(String code, String bucketKey) {
        LoginUser u = requireRead();
        String tenantId = TenantIsolationGuard.requireTenantId();
        Map<String, Object> out = resolveInternal(tenantId, code, bucketKey, u.getUserId());
        if (out == null) throw new ServiceException("[PS_NOT_FOUND]");
        return out;
    }

    /**
     * 运行时解析入口：不要求调用者具备配置管理权限（AI 对话普通员工也需可用），
     * 但必须显式限定租户；无已发布版本时落一条 FALLBACK 追踪并返回 null，
     * 由调用方回落到原有默认提示词。
     */
    @Override
    public Map<String, Object> resolveForRuntime(String tenantId, String code, String bucketKey) {
        if (tenantId == null || tenantId.isBlank() || code == null || code.isBlank()) {
            recordTrace(tenantId == null || tenantId.isBlank() ? "000000" : tenantId.trim(), null, code,
                "FALLBACK", traceDetail(code, null, null, "missing_tenant_or_code"));
            return null;
        }
        try {
            return resolveInternal(tenantId.trim(), code.trim(), bucketKey, safeUserId());
        } catch (RuntimeException ex) {
            recordTrace(tenantId.trim(), safeUserId(), code, "FALLBACK",
                traceDetail(code, null, null, "resolve_error:" + errorCodeOf(ex)));
            return null;
        }
    }

    private Map<String, Object> resolveInternal(String tenantId, String code, String bucketKey, Long actorId) {
        if (code == null || code.isBlank()) {
            recordTrace(tenantId, actorId, code, "FALLBACK", traceDetail(code, null, null, "code_missing"));
            return null;
        }
        List<SysPromptSkill> rows = mapper.selectList(new LambdaQueryWrapper<SysPromptSkill>()
            .eq(SysPromptSkill::getTenantId, tenantId).eq(SysPromptSkill::getCode, code)
            .in(SysPromptSkill::getStatus, List.of("ACTIVE", "GRAY")).orderByDesc(SysPromptSkill::getUpdatedAt));
        if (rows.isEmpty()) {
            recordTrace(tenantId, actorId, code, "FALLBACK", traceDetail(code, null, null, "no_published_prompt"));
            return null;
        }
        int bucket = Math.floorMod((bucketKey == null ? code : bucketKey).hashCode(), 100);
        SysPromptSkill gray = rows.stream().filter(r -> "GRAY".equals(r.getStatus()) && r.getTrafficPercent() != null && r.getTrafficPercent() > 0).findFirst().orElse(null);
        SysPromptSkill active = rows.stream().filter(r -> "ACTIVE".equals(r.getStatus())).findFirst().orElse(null);
        SysPromptSkill pick = gray != null && bucket < gray.getTrafficPercent() ? gray : (active != null ? active : gray);
        if (pick == null) {
            recordTrace(tenantId, actorId, code, "FALLBACK", traceDetail(code, null, null, "no_selectable_version"));
            return null;
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("code", pick.getCode()); out.put("kind", pick.getKind()); out.put("version", pick.getVersion());
        out.put("content", pick.getContent()); out.put("checksum", pick.getChecksum());
        out.put("trafficPercent", pick.getTrafficPercent()); out.put("bucket", bucket); out.put("evalStatus", pick.getEvalStatus());
        out.put("source", pick.getStatus());
        Map<String, Object> detail = traceDetail(pick.getCode(), pick, bucketKey, null);
        detail.put("kind", pick.getKind());
        detail.put("version", pick.getVersion());
        detail.put("checksum", pick.getChecksum());
        detail.put("source", pick.getStatus());
        detail.put("trafficPercent", pick.getTrafficPercent());
        detail.put("bucket", bucket);
        boolean traced = recordTrace(tenantId, actorId, pick.getCode(), "SUCCESS", detail);
        out.put("traceable", traced);
        if (traced) {
            out.put("traceTable", "sys_ops_action_event");
        } else {
            out.put("traceReason", "trace_persist_failed_or_mapper_unavailable");
        }
        return out;
    }

    private Map<String, Object> traceDetail(String code, SysPromptSkill pick, String bucketKey, String fallbackReason) {
        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("code", code);
        if (fallbackReason != null) {
            detail.put("fallback", true);
            detail.put("fallbackReason", fallbackReason);
        } else {
            detail.put("fallback", false);
        }
        if (bucketKey != null) detail.put("bucketKeyHash", sha256(bucketKey).substring(0, 16));
        return detail;
    }

    private boolean recordTrace(String tenantId, Long actorId, String code, String result, Map<String, Object> detail) {
        if (traceMapper == null) return false;
        try {
            SysOpsActionEvent ev = new SysOpsActionEvent();
            ev.setTenantId(tenantId == null || tenantId.isBlank() ? "000000" : tenantId);
            ev.setAction("prompt.resolve");
            ev.setTarget(code == null ? "unspecified" : code);
            ev.setActorId(actorId);
            ev.setResult(result);
            ev.setDetail(new com.fasterxml.jackson.databind.ObjectMapper().writeValueAsString(detail));
            ev.setOccurredAt(LocalDateTime.now());
            traceMapper.insert(ev);
            return true;
        } catch (Exception ex) {
            // 追踪写入失败不阻断主流程，但返回 traceable=false + traceReason，不伪造成功。
            return false;
        }
    }

    private Long safeUserId() {
        try {
            LoginUser u = LoginHelper.getLoginUser();
            return u == null ? null : u.getUserId();
        } catch (Exception ex) {
            return null;
        }
    }

    private String errorCodeOf(RuntimeException ex) {
        String msg = ex.getMessage();
        if (msg != null && msg.startsWith("[")) {
            int end = msg.indexOf(']');
            if (end > 1) return msg.substring(1, end);
        }
        return ex.getClass().getSimpleName();
    }

    @Override
    public List<Map<String, Object>> versions(String code) {
        requireRead();
        LambdaQueryWrapper<SysPromptSkill> q = new LambdaQueryWrapper<SysPromptSkill>()
            .eq(SysPromptSkill::getTenantId, TenantIsolationGuard.requireTenantId()).orderByDesc(SysPromptSkill::getPsId);
        if (code != null && !code.isBlank()) q.eq(SysPromptSkill::getCode, code);
        List<Map<String, Object>> out = new ArrayList<>();
        for (SysPromptSkill p : mapper.selectList(q)) out.add(view(p));
        return out;
    }

    private SysPromptSkill find(String tenantId, String code, String version) {
        return mapper.selectOne(new LambdaQueryWrapper<SysPromptSkill>().eq(SysPromptSkill::getTenantId, tenantId)
            .eq(SysPromptSkill::getCode, code).eq(SysPromptSkill::getVersion, version).last("limit 1"));
    }
    private SysPromptSkill require(String code, String version) {
        SysPromptSkill p = find(TenantIsolationGuard.requireTenantId(), code, version);
        if (p == null) throw new ServiceException("[PS_NOT_FOUND]");
        return p;
    }
    private Map<String, Object> view(SysPromptSkill p) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("code", p.getCode()); m.put("name", p.getName()); m.put("kind", p.getKind()); m.put("version", p.getVersion());
        m.put("evalSuite", p.getEvalSuite()); m.put("evalStatus", p.getEvalStatus()); m.put("evalScore", p.getEvalScore());
        m.put("trafficPercent", p.getTrafficPercent()); m.put("status", p.getStatus()); m.put("checksum", p.getChecksum());
        m.put("approvedBy", p.getApprovedBy()); m.put("rolledBackFrom", p.getRolledBackFrom());
        return m;
    }
    private String str(Object o) { return o == null ? null : String.valueOf(o); }
    private String sha256(String s) { try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8))); } catch (Exception e) { return "0"; } }
    private LoginUser requireRead() { return require("system:config:list"); }
    private LoginUser requireWrite() { return require("system:config:edit"); }
    private LoginUser require(String p) {
        LoginUser u = LoginHelper.getLoginUser();
        if (u == null || u.getUserId() == null) throw new ServiceException("[PS_FORBIDDEN] 未登录");
        if (!LoginHelper.isSuperAdmin(u.getUserId()) && (u.getMenuPermission() == null || !u.getMenuPermission().contains(p)))
            throw new ServiceException("[PS_FORBIDDEN] 缺少权限: " + p);
        TenantIsolationGuard.requireTenantId();
        return u;
    }
}