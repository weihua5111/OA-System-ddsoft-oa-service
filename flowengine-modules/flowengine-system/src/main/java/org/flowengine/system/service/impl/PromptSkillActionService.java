package org.flowengine.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantIsolationGuard;
import org.flowengine.system.domain.SysPromptSkill;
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

    @Override
    public Map<String, Object> submitEval(String code, String version, Double score) {
        requireWrite();
        SysPromptSkill p = require(code, version);
        if (!List.of("DRAFT", "REVIEWED").contains(p.getStatus())) throw new ServiceException("[PS_EVAL_STATE_INVALID]");
        BigDecimal s = BigDecimal.valueOf(score == null ? 0.0 : score).setScale(4, RoundingMode.HALF_UP);
        p.setEvalScore(s); p.setEvalStatus(s.doubleValue() >= 0.8 ? "PASSED" : "FAILED");
        p.setStatus("REVIEWED"); p.setUpdatedAt(LocalDateTime.now()); mapper.updateById(p);
        Map<String, Object> out = view(p); out.put("threshold", 0.8); out.put("passed", s.doubleValue() >= 0.8);
        return out;
    }

    @Override
    public Map<String, Object> approve(String code, String version) {
        LoginUser u = requireWrite();
        SysPromptSkill p = require(code, version);
        if (!"PASSED".equals(p.getEvalStatus())) throw new ServiceException("[PS_EVAL_NOT_PASSED] 未评测通过不得上线");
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
        requireRead();
        String tenantId = TenantIsolationGuard.requireTenantId();
        List<SysPromptSkill> rows = mapper.selectList(new LambdaQueryWrapper<SysPromptSkill>()
            .eq(SysPromptSkill::getTenantId, tenantId).eq(SysPromptSkill::getCode, code)
            .in(SysPromptSkill::getStatus, List.of("ACTIVE", "GRAY")).orderByDesc(SysPromptSkill::getUpdatedAt));
        if (rows.isEmpty()) throw new ServiceException("[PS_NOT_FOUND]");
        int bucket = Math.floorMod((bucketKey == null ? code : bucketKey).hashCode(), 100);
        SysPromptSkill gray = rows.stream().filter(r -> "GRAY".equals(r.getStatus()) && r.getTrafficPercent() != null && r.getTrafficPercent() > 0).findFirst().orElse(null);
        SysPromptSkill active = rows.stream().filter(r -> "ACTIVE".equals(r.getStatus())).findFirst().orElse(null);
        SysPromptSkill pick = gray != null && bucket < gray.getTrafficPercent() ? gray : (active != null ? active : gray);
        if (pick == null) throw new ServiceException("[PS_NOT_FOUND]");
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("code", pick.getCode()); out.put("kind", pick.getKind()); out.put("version", pick.getVersion());
        out.put("content", pick.getContent()); out.put("checksum", pick.getChecksum());
        out.put("trafficPercent", pick.getTrafficPercent()); out.put("bucket", bucket); out.put("evalStatus", pick.getEvalStatus());
        out.put("source", pick.getStatus()); out.put("traceable", true);
        return out;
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