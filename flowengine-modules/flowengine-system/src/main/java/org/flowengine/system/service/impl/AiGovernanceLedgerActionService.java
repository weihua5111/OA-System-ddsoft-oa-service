package org.flowengine.system.service.impl;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantIsolationGuard;
import org.flowengine.system.domain.SysAiDomainRegistry;
import org.flowengine.system.domain.SysAiFdeScene;
import org.flowengine.system.mapper.SysAiDomainRegistryMapper;
import org.flowengine.system.mapper.SysAiFdeSceneMapper;
import org.flowengine.system.service.AiGovernanceLedgerActionPort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * AI 治理台账服务（接入域登记 / FDE 场景台账）。
 *
 * <p>20261226-chenweihua：本服务只维护人工元数据（责任归属、阶段、风险上限、绑定关系）；
 * 运行指标由 /action/stats 与 /workai/admin/usage 派生。写入按租户隔离，
 * 读取复用 ai:overview:list，写入分别要求 ai:registry:edit 与 ai:fde:edit。
 */
@Service
@Transactional(rollbackFor = Exception.class)
@RequiredArgsConstructor
public class AiGovernanceLedgerActionService implements AiGovernanceLedgerActionPort {

    private static final Set<String> DOMAIN_STAGES = Set.of("PLANNING", "ONBOARDING", "ONLINE", "SUSPENDED", "RETIRED");
    private static final Set<String> SCENE_STAGES = Set.of("REQUIREMENT", "BUILDING", "PILOT", "PUBLISHED", "SUSPENDED", "RETIRED");
    private static final Set<String> RISKS = Set.of("L0", "L1", "L2", "L3", "L4");
    private static final Set<String> ACCESS_MODES = Set.of("ACTION_MANIFEST", "OPENAPI", "MCP", "RPA");
    private static final Set<String> DATA_SCOPES = Set.of("TENANT", "DEPT", "USER");
    private static final Set<String> SENSITIVE_LEVELS = Set.of("PUBLIC", "INTERNAL", "CONFIDENTIAL");
    private static final Pattern DOMAIN_CODE = Pattern.compile("^[a-z][a-z0-9_-]{1,31}$");
    private static final Pattern SCENE_CODE = Pattern.compile("^[a-z][a-z0-9._-]{1,63}$");
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final SysAiDomainRegistryMapper registryMapper;
    private final SysAiFdeSceneMapper sceneMapper;

    // ---- 接入域登记 ----

    @Override
    public List<Map<String, Object>> listRegistries(String stage, String keyword) {
        require("ai:overview:list");
        String tenantId = TenantIsolationGuard.requireTenantId();
        String st = upper(str(stage));
        String kw = lower(str(keyword));
        List<SysAiDomainRegistry> rows = registryMapper.selectList(new LambdaQueryWrapper<SysAiDomainRegistry>()
                .eq(SysAiDomainRegistry::getTenantId, tenantId)
                .orderByDesc(SysAiDomainRegistry::getUpdatedAt));
        List<Map<String, Object>> out = new ArrayList<>();
        for (SysAiDomainRegistry r : rows) {
            if (!st.isEmpty() && !st.equals(r.getStage())) {
                continue;
            }
            if (!kw.isEmpty() && !(lower(r.getDomainCode()).contains(kw) || lower(r.getSystemName()).contains(kw)
                    || lower(r.getDeptName()).contains(kw) || lower(r.getBizOwner()).contains(kw))) {
                continue;
            }
            out.add(registryView(r));
        }
        return out;
    }

    @Override
    public Map<String, Object> createRegistry(Map<String, Object> body) {
        LoginUser user = require("ai:registry:edit");
        String tenantId = TenantIsolationGuard.requireTenantId();
        String code = lower(str(body.get("domainCode")));
        if (!DOMAIN_CODE.matcher(code).matches()) {
            throw new ServiceException("[AI_LEDGER_001] 域标识需为 2-32 位小写字母、数字、- 或 _，且以字母开头");
        }
        SysAiDomainRegistry dup = registryMapper.selectOne(new LambdaQueryWrapper<SysAiDomainRegistry>()
                .eq(SysAiDomainRegistry::getTenantId, tenantId)
                .eq(SysAiDomainRegistry::getDomainCode, code));
        if (dup != null) {
            throw new ServiceException("[AI_LEDGER_002] 域标识已登记：" + code);
        }
        SysAiDomainRegistry r = new SysAiDomainRegistry();
        r.setTenantId(tenantId);
        r.setDomainCode(code);
        r.setStage("PLANNING");
        r.setMaxRisk("L1");
        r.setDataScope("TENANT");
        r.setSensitiveLevel("INTERNAL");
        r.setAllowExternal(false);
        applyRegistry(r, body);
        if (str(r.getSystemName()).isEmpty()) {
            throw new ServiceException("[AI_LEDGER_003] 业务系统名称不能为空");
        }
        LocalDateTime now = LocalDateTime.now();
        r.setCreatedBy(user.getUserId());
        r.setUpdatedBy(user.getUserId());
        r.setCreatedAt(now);
        r.setUpdatedAt(now);
        registryMapper.insert(r);
        return registryView(r);
    }

    @Override
    public Map<String, Object> updateRegistry(String domainCode, Map<String, Object> body) {
        LoginUser user = require("ai:registry:edit");
        String tenantId = TenantIsolationGuard.requireTenantId();
        SysAiDomainRegistry r = registryMapper.selectOne(new LambdaQueryWrapper<SysAiDomainRegistry>()
                .eq(SysAiDomainRegistry::getTenantId, tenantId)
                .eq(SysAiDomainRegistry::getDomainCode, lower(str(domainCode))));
        if (r == null) {
            throw new ServiceException("[AI_LEDGER_004] 接入域未登记：" + str(domainCode));
        }
        if (r.getRegistryId() == null) {
            throw new ServiceException("[AI_LEDGER_004] 接入域未登记：" + str(domainCode));
        }
        applyRegistry(r, body);
        if (str(r.getSystemName()).isEmpty()) {
            throw new ServiceException("[AI_LEDGER_003] 业务系统名称不能为空");
        }
        r.setUpdatedBy(user.getUserId());
        r.setUpdatedAt(LocalDateTime.now());
        registryMapper.updateById(r);
        return registryView(r);
    }

    // ---- FDE 场景台账 ----

    @Override
    public List<Map<String, Object>> listScenes(String domainCode, String stage, String keyword) {
        require("ai:overview:list");
        String tenantId = TenantIsolationGuard.requireTenantId();
        String dc = lower(str(domainCode));
        String st = upper(str(stage));
        String kw = lower(str(keyword));
        List<SysAiFdeScene> rows = sceneMapper.selectList(new LambdaQueryWrapper<SysAiFdeScene>()
                .eq(SysAiFdeScene::getTenantId, tenantId)
                .orderByDesc(SysAiFdeScene::getUpdatedAt));
        List<Map<String, Object>> out = new ArrayList<>();
        for (SysAiFdeScene s : rows) {
            if (!dc.isEmpty() && !dc.equals(s.getDomainCode())) {
                continue;
            }
            if (!st.isEmpty() && !st.equals(s.getStage())) {
                continue;
            }
            if (!kw.isEmpty() && !(lower(s.getSceneCode()).contains(kw) || lower(s.getSceneName()).contains(kw)
                    || lower(s.getDomainCode()).contains(kw) || lower(s.getFdeOwner()).contains(kw)
                    || lower(s.getAgentCode()).contains(kw))) {
                continue;
            }
            out.add(sceneView(s));
        }
        return out;
    }

    @Override
    public Map<String, Object> createScene(Map<String, Object> body) {
        LoginUser user = require("ai:fde:edit");
        String tenantId = TenantIsolationGuard.requireTenantId();
        String code = lower(str(body.get("sceneCode")));
        if (!SCENE_CODE.matcher(code).matches()) {
            throw new ServiceException("[AI_LEDGER_010] 场景标识需为 2-64 位小写字母、数字、. _ -，且以字母开头");
        }
        SysAiFdeScene dup = sceneMapper.selectOne(new LambdaQueryWrapper<SysAiFdeScene>()
                .eq(SysAiFdeScene::getTenantId, tenantId)
                .eq(SysAiFdeScene::getSceneCode, code));
        if (dup != null) {
            throw new ServiceException("[AI_LEDGER_011] 场景标识已存在：" + code);
        }
        SysAiFdeScene s = new SysAiFdeScene();
        s.setTenantId(tenantId);
        s.setSceneCode(code);
        s.setDomainCode(lower(str(body.get("domainCode"))));
        s.setStage("REQUIREMENT");
        s.setRequiresApproval(false);
        applyScene(s, body);
        if (str(s.getSceneName()).isEmpty()) {
            throw new ServiceException("[AI_LEDGER_012] 场景名称不能为空");
        }
        requireRegisteredDomain(tenantId, s.getDomainCode());
        if ("PUBLISHED".equals(s.getStage()) && s.getPublishedAt() == null) {
            s.setPublishedAt(LocalDateTime.now());
        }
        LocalDateTime now = LocalDateTime.now();
        s.setCreatedBy(user.getUserId());
        s.setUpdatedBy(user.getUserId());
        s.setCreatedAt(now);
        s.setUpdatedAt(now);
        sceneMapper.insert(s);
        return sceneView(s);
    }

    @Override
    public Map<String, Object> updateScene(String sceneCode, Map<String, Object> body) {
        LoginUser user = require("ai:fde:edit");
        String tenantId = TenantIsolationGuard.requireTenantId();
        SysAiFdeScene s = sceneMapper.selectOne(new LambdaQueryWrapper<SysAiFdeScene>()
                .eq(SysAiFdeScene::getTenantId, tenantId)
                .eq(SysAiFdeScene::getSceneCode, lower(str(sceneCode))));
        if (s == null || s.getSceneId() == null) {
            throw new ServiceException("[AI_LEDGER_013] FDE 场景不存在：" + str(sceneCode));
        }
        String before = s.getStage();
        applyScene(s, body);
        if (str(s.getSceneName()).isEmpty()) {
            throw new ServiceException("[AI_LEDGER_012] 场景名称不能为空");
        }
        requireRegisteredDomain(tenantId, s.getDomainCode());
        if ("PUBLISHED".equals(s.getStage()) && !"PUBLISHED".equals(before) && s.getPublishedAt() == null) {
            s.setPublishedAt(LocalDateTime.now());
        }
        s.setUpdatedBy(user.getUserId());
        s.setUpdatedAt(LocalDateTime.now());
        sceneMapper.updateById(s);
        return sceneView(s);
    }

    // ---- 字段归一与校验 ----

    private void applyRegistry(SysAiDomainRegistry r, Map<String, Object> body) {
        if (body.containsKey("systemName")) {
            r.setSystemName(trunc(str(body.get("systemName")), 128));
        }
        if (body.containsKey("deptName")) {
            r.setDeptName(trunc(str(body.get("deptName")), 128));
        }
        if (body.containsKey("bizOwner")) {
            r.setBizOwner(trunc(str(body.get("bizOwner")), 64));
        }
        if (body.containsKey("techOwner")) {
            r.setTechOwner(trunc(str(body.get("techOwner")), 64));
        }
        if (body.containsKey("stage")) {
            r.setStage(norm(body.get("stage"), DOMAIN_STAGES, "PLANNING", "[AI_LEDGER_005] 接入阶段的取值不在允许范围"));
        }
        if (body.containsKey("maxRisk")) {
            r.setMaxRisk(norm(body.get("maxRisk"), RISKS, "L1", "[AI_LEDGER_006] 最高风险等级须为 L0-L4"));
        }
        if (body.containsKey("accessModes")) {
            r.setAccessModes(joinEnum(body.get("accessModes"), ACCESS_MODES, "[AI_LEDGER_007] 接入方式不在允许范围"));
        }
        if (body.containsKey("dataScope")) {
            r.setDataScope(norm(body.get("dataScope"), DATA_SCOPES, "TENANT", "[AI_LEDGER_008] 数据范围须为 TENANT / DEPT / USER"));
        }
        if (body.containsKey("sensitiveLevel")) {
            r.setSensitiveLevel(norm(body.get("sensitiveLevel"), SENSITIVE_LEVELS, "INTERNAL",
                    "[AI_LEDGER_009] 数据敏感级须为 PUBLIC / INTERNAL / CONFIDENTIAL"));
        }
        if (body.containsKey("allowExternal")) {
            r.setAllowExternal(bool(body.get("allowExternal"), false));
        }
        if (body.containsKey("qpsLimit")) {
            r.setQpsLimit(intOrNull(body.get("qpsLimit"), "[AI_LEDGER_020] QPS 上限须为非负整数"));
        }
        if (body.containsKey("dailyQuota")) {
            r.setDailyQuota(intOrNull(body.get("dailyQuota"), "[AI_LEDGER_021] 日调用上限须为非负整数"));
        }
        if (body.containsKey("effectiveFrom")) {
            r.setEffectiveFrom(dateOrNull(body.get("effectiveFrom"), "[AI_LEDGER_022] 生效日期格式应为 yyyy-MM-dd"));
        }
        if (body.containsKey("effectiveTo")) {
            r.setEffectiveTo(dateOrNull(body.get("effectiveTo"), "[AI_LEDGER_023] 失效日期格式应为 yyyy-MM-dd"));
        }
        if (r.getEffectiveFrom() != null && r.getEffectiveTo() != null
                && r.getEffectiveTo().isBefore(r.getEffectiveFrom())) {
            throw new ServiceException("[AI_LEDGER_024] 失效日期不能早于生效日期");
        }
        if (body.containsKey("remark")) {
            r.setRemark(trunc(str(body.get("remark")), 500));
        }
    }

    private void applyScene(SysAiFdeScene s, Map<String, Object> body) {
        if (body.containsKey("sceneName")) {
            s.setSceneName(trunc(str(body.get("sceneName")), 128));
        }
        if (body.containsKey("description")) {
            s.setDescription(trunc(str(body.get("description")), 500));
        }
        if (body.containsKey("domainCode")) {
            s.setDomainCode(lower(str(body.get("domainCode"))));
        }
        if (body.containsKey("stage")) {
            s.setStage(norm(body.get("stage"), SCENE_STAGES, "REQUIREMENT", "[AI_LEDGER_014] 场景阶段的取值不在允许范围"));
        }
        if (body.containsKey("agentCode")) {
            s.setAgentCode(trunc(str(body.get("agentCode")), 128));
        }
        if (body.containsKey("agentVersion")) {
            s.setAgentVersion(trunc(str(body.get("agentVersion")), 32));
        }
        if (body.containsKey("assetRefs")) {
            s.setAssetRefs(joinText(body.get("assetRefs"), 500));
        }
        if (body.containsKey("fdeOwner")) {
            s.setFdeOwner(trunc(str(body.get("fdeOwner")), 64));
        }
        if (body.containsKey("bizOwner")) {
            s.setBizOwner(trunc(str(body.get("bizOwner")), 64));
        }
        if (body.containsKey("pilotScope")) {
            s.setPilotScope(trunc(str(body.get("pilotScope")), 128));
        }
        if (body.containsKey("requiresApproval")) {
            s.setRequiresApproval(bool(body.get("requiresApproval"), false));
        }
        if (body.containsKey("targetCalls")) {
            s.setTargetCalls(intOrNull(body.get("targetCalls"), "[AI_LEDGER_025] 目标调用量须为非负整数"));
        }
        if (body.containsKey("targetSuccessRate")) {
            Integer rate = intOrNull(body.get("targetSuccessRate"), "[AI_LEDGER_026] 目标成功率须为 0-100 的整数");
            if (rate != null && (rate < 0 || rate > 100)) {
                throw new ServiceException("[AI_LEDGER_026] 目标成功率须为 0-100 的整数");
            }
            s.setTargetSuccessRate(rate);
        }
        if (body.containsKey("remark")) {
            s.setRemark(trunc(str(body.get("remark")), 500));
        }
    }

    private void requireRegisteredDomain(String tenantId, String domainCode) {
        if (domainCode.isEmpty()) {
            throw new ServiceException("[AI_LEDGER_015] 所属接入域不能为空");
        }
        SysAiDomainRegistry d = registryMapper.selectOne(new LambdaQueryWrapper<SysAiDomainRegistry>()
                .eq(SysAiDomainRegistry::getTenantId, tenantId)
                .eq(SysAiDomainRegistry::getDomainCode, domainCode));
        if (d == null || d.getRegistryId() == null) {
            throw new ServiceException("[AI_LEDGER_016] 所属接入域未登记，请先在系统接入台账登记：" + domainCode);
        }
    }

    // ---- 视图 ----

    private static Map<String, Object> registryView(SysAiDomainRegistry r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("registryId", r.getRegistryId());
        m.put("domainCode", r.getDomainCode());
        m.put("systemName", r.getSystemName());
        m.put("deptName", nvl(r.getDeptName()));
        m.put("bizOwner", nvl(r.getBizOwner()));
        m.put("techOwner", nvl(r.getTechOwner()));
        m.put("stage", r.getStage());
        m.put("maxRisk", r.getMaxRisk());
        m.put("accessModes", splitList(r.getAccessModes()));
        m.put("dataScope", r.getDataScope());
        m.put("sensitiveLevel", r.getSensitiveLevel());
        m.put("allowExternal", Boolean.TRUE.equals(r.getAllowExternal()));
        m.put("qpsLimit", r.getQpsLimit());
        m.put("dailyQuota", r.getDailyQuota());
        m.put("effectiveFrom", r.getEffectiveFrom() == null ? "" : r.getEffectiveFrom().toString());
        m.put("effectiveTo", r.getEffectiveTo() == null ? "" : r.getEffectiveTo().toString());
        m.put("remark", nvl(r.getRemark()));
        m.put("createdAt", fmtTime(r.getCreatedAt()));
        m.put("updatedAt", fmtTime(r.getUpdatedAt()));
        return m;
    }

    private static Map<String, Object> sceneView(SysAiFdeScene s) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("sceneId", s.getSceneId());
        m.put("sceneCode", s.getSceneCode());
        m.put("sceneName", s.getSceneName());
        m.put("description", nvl(s.getDescription()));
        m.put("domainCode", s.getDomainCode());
        m.put("stage", s.getStage());
        m.put("agentCode", nvl(s.getAgentCode()));
        m.put("agentVersion", nvl(s.getAgentVersion()));
        m.put("assetRefs", splitList(s.getAssetRefs()));
        m.put("fdeOwner", nvl(s.getFdeOwner()));
        m.put("bizOwner", nvl(s.getBizOwner()));
        m.put("pilotScope", nvl(s.getPilotScope()));
        m.put("requiresApproval", Boolean.TRUE.equals(s.getRequiresApproval()));
        m.put("targetCalls", s.getTargetCalls());
        m.put("targetSuccessRate", s.getTargetSuccessRate());
        m.put("publishedAt", fmtTime(s.getPublishedAt()));
        m.put("remark", nvl(s.getRemark()));
        m.put("createdAt", fmtTime(s.getCreatedAt()));
        m.put("updatedAt", fmtTime(s.getUpdatedAt()));
        return m;
    }

    // ---- 内部工具 ----

    private LoginUser require(String permission) {
        LoginUser u = LoginHelper.getLoginUser();
        if (u == null || u.getUserId() == null) {
            throw new ServiceException("[AI_LEDGER_FORBIDDEN] 未登录");
        }
        if (!LoginHelper.isSuperAdmin(u.getUserId())
                && (u.getMenuPermission() == null || !u.getMenuPermission().contains(permission))) {
            throw new ServiceException("[AI_LEDGER_FORBIDDEN] 缺少权限：" + permission);
        }
        TenantIsolationGuard.requireTenantId();
        return u;
    }

    private static String norm(Object value, Set<String> allowed, String fallback, String errorCode) {
        String v = upper(str(value));
        if (v.isEmpty()) {
            return fallback;
        }
        if (!allowed.contains(v)) {
            throw new ServiceException(errorCode);
        }
        return v;
    }

    private static String joinEnum(Object value, Set<String> allowed, String errorCode) {
        List<String> values = listOf(value);
        for (String v : values) {
            if (!allowed.contains(upper(v))) {
                throw new ServiceException(errorCode);
            }
        }
        return String.join(",", values.stream().map(x -> upper(x)).toList());
    }

    private static String joinText(Object value, int max) {
        String joined = String.join(",", listOf(value));
        return trunc(joined, max);
    }

    private static List<String> listOf(Object value) {
        List<String> out = new ArrayList<>();
        if (value == null) {
            return out;
        }
        if (value instanceof Iterable<?> it) {
            for (Object o : it) {
                String s = str(o);
                if (!s.isEmpty()) {
                    out.add(s);
                }
            }
            return out;
        }
        for (String part : str(value).split(",")) {
            if (!part.isBlank()) {
                out.add(part.trim());
            }
        }
        return out;
    }

    private static List<String> splitList(String csv) {
        List<String> out = new ArrayList<>();
        if (csv == null || csv.isBlank()) {
            return out;
        }
        out.addAll(Arrays.stream(csv.split(",")).map(String::trim).filter(x -> !x.isEmpty()).toList());
        return out;
    }

    private static Integer intOrNull(Object value, String errorCode) {
        String s = str(value);
        if (s.isEmpty()) {
            return null;
        }
        try {
            int n = Integer.parseInt(s);
            if (n < 0) {
                throw new ServiceException(errorCode);
            }
            return n;
        } catch (NumberFormatException e) {
            throw new ServiceException(errorCode);
        }
    }

    private static LocalDate dateOrNull(Object value, String errorCode) {
        String s = str(value);
        if (s.isEmpty()) {
            return null;
        }
        try {
            return LocalDate.parse(s);
        } catch (Exception e) {
            throw new ServiceException(errorCode);
        }
    }

    private static Boolean bool(Object value, boolean fallback) {
        if (value == null) {
            return fallback;
        }
        if (value instanceof Boolean b) {
            return b;
        }
        String s = lower(str(value));
        if ("true".equals(s) || "1".equals(s)) {
            return true;
        }
        if ("false".equals(s) || "0".equals(s)) {
            return false;
        }
        return fallback;
    }

    private static String fmtTime(LocalDateTime time) {
        return time == null ? "" : time.format(TIME_FMT);
    }

    private static String str(Object o) {
        return o == null ? "" : String.valueOf(o).trim();
    }

    private static String lower(String s) {
        return s == null ? "" : s.toLowerCase(Locale.ROOT);
    }

    private static String upper(String s) {
        return s == null ? "" : s.toUpperCase(Locale.ROOT);
    }

    private static String nvl(String s) {
        return s == null ? "" : s;
    }

    private static String trunc(String s, int max) {
        if (s == null) {
            return "";
        }
        return s.length() <= max ? s : s.substring(0, max);
    }
}
