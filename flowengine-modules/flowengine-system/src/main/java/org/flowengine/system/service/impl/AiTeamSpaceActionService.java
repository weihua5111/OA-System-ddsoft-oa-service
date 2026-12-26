package org.flowengine.system.service.impl;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantIsolationGuard;
import org.flowengine.system.domain.SysAiTeamMember;
import org.flowengine.system.domain.SysAiTeamSpace;
import org.flowengine.system.domain.SysAiTemplate;
import org.flowengine.system.domain.SysAiTemplateShare;
import org.flowengine.system.mapper.SysAiTeamMemberMapper;
import org.flowengine.system.mapper.SysAiTeamSpaceMapper;
import org.flowengine.system.mapper.SysAiTemplateMapper;
import org.flowengine.system.mapper.SysAiTemplateShareMapper;
import org.flowengine.system.service.AiTeamSpaceActionPort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 团队空间与模板分享协作：空间/成员角色、模板生命周期、分享令牌与模板市场。
 *
 * <p>20261225-chenweihua：以租户隔离 + 空间角色 + 分享令牌三层边界控制协作范围；
 * 模板内容仅作为 JSON 文本存储与校验，不执行其中任何脚本或 HTML，避免生成式内容注入。
 */
@Service
@Transactional(rollbackFor = Exception.class)
@RequiredArgsConstructor
public class AiTeamSpaceActionService implements AiTeamSpaceActionPort {

    private static final SecureRandom RND = new SecureRandom();
    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final Set<String> ROLES = Set.of("OWNER", "ADMIN", "EDITOR", "VIEWER");
    private static final Set<String> VISIBILITIES = Set.of("TEAM", "PUBLIC");
    private static final Set<String> CATEGORIES = Set.of("AGENT", "WORKFLOW", "PROMPT", "UI_SCHEMA", "SKILL");
    private static final Set<String> STATUSES = Set.of("DRAFT", "PUBLISHED", "ARCHIVED");
    private static final Set<String> SHARE_PERMISSIONS = Set.of("VIEW", "USE", "COPY");
    private static final Pattern DANGEROUS = Pattern.compile(
            "(?i)(<script|javascript:|onerror\\s*=|onload\\s*=|data:text/html|vbscript:|<iframe)");
    private static final int MAX_CONTENT_BYTES = 64 * 1024;

    private final SysAiTeamSpaceMapper spaceMapper;
    private final SysAiTeamMemberMapper memberMapper;
    private final SysAiTemplateMapper templateMapper;
    private final SysAiTemplateShareMapper shareMapper;

    // ---- 空间 ----

    @Override
    public List<Map<String, Object>> spaces() {
        LoginUser user = require("system:config:list");
        String tenantId = TenantIsolationGuard.requireTenantId();
        List<SysAiTeamSpace> all = spaceMapper.selectList(new LambdaQueryWrapper<SysAiTeamSpace>()
                .eq(SysAiTeamSpace::getTenantId, tenantId)
                .orderByDesc(SysAiTeamSpace::getUpdatedAt));
        List<Map<String, Object>> out = new ArrayList<>();
        for (SysAiTeamSpace s : all) {
            String role = roleOf(tenantId, s, user);
            // 仅成员、超管可见 TEAM 空间；PUBLIC 空间同租户可见
            if (role == null && !"PUBLIC".equals(s.getVisibility()) && !isSuper(user)) {
                continue;
            }
            Map<String, Object> view = spaceView(s);
            view.put("myRole", role == null ? "VIEWER" : role);
            out.add(view);
        }
        return out;
    }

    @Override
    public Map<String, Object> createSpace(Map<String, Object> body) {
        LoginUser user = require("system:config:edit");
        String tenantId = TenantIsolationGuard.requireTenantId();
        String code = upper(str(body.get("code")), "");
        String name = trunc(str(body.get("name")), 128);
        if (!code.matches("^[A-Za-z0-9_.-]{2,64}$")) {
            throw new ServiceException("[AI_TEAM_001] 空间标识需为 2-64 位字母、数字或 _ . -");
        }
        if (name.isEmpty()) {
            throw new ServiceException("[AI_TEAM_002] 空间名称不能为空");
        }
        SysAiTeamSpace existing = spaceMapper.selectOne(new LambdaQueryWrapper<SysAiTeamSpace>()
                .eq(SysAiTeamSpace::getTenantId, tenantId).eq(SysAiTeamSpace::getCode, code));
        if (existing != null) {
            throw new ServiceException("[AI_TEAM_003] 空间标识已存在：" + code);
        }
        SysAiTeamSpace s = new SysAiTeamSpace();
        s.setTenantId(tenantId);
        s.setCode(code);
        s.setName(name);
        s.setDescription(trunc(str(body.get("description")), 500));
        s.setVisibility(norm(body.get("visibility"), VISIBILITIES, "TEAM"));
        s.setOwner(user.getUserId());
        LocalDateTime now = LocalDateTime.now();
        s.setCreatedAt(now);
        s.setUpdatedAt(now);
        spaceMapper.insert(s);
        addOwnerMember(tenantId, s.getSpaceId(), user.getUserId());
        return spaceView(s);
    }

    @Override
    public Map<String, Object> updateSpace(Long spaceId, Map<String, Object> body) {
        LoginUser user = require("system:config:edit");
        SysAiTeamSpace s = requireSpace(spaceId);
        requireRole(user, s, "ADMIN");
        if (body.containsKey("name")) {
            String name = trunc(str(body.get("name")), 128);
            if (name.isEmpty()) throw new ServiceException("[AI_TEAM_002] 空间名称不能为空");
            s.setName(name);
        }
        if (body.containsKey("description")) s.setDescription(trunc(str(body.get("description")), 500));
        if (body.containsKey("visibility")) s.setVisibility(norm(body.get("visibility"), VISIBILITIES, s.getVisibility()));
        s.setUpdatedAt(LocalDateTime.now());
        spaceMapper.updateById(s);
        return spaceView(s);
    }

    @Override
    public void deleteSpace(Long spaceId) {
        LoginUser user = require("system:config:edit");
        SysAiTeamSpace s = requireSpace(spaceId);
        requireRole(user, s, "OWNER");
        Long count = templateMapper.selectCount(new LambdaQueryWrapper<SysAiTemplate>()
                .eq(SysAiTemplate::getTenantId, s.getTenantId())
                .eq(SysAiTemplate::getSpaceId, spaceId));
        if (count != null && count > 0) {
            throw new ServiceException("[AI_TEAM_004] 该空间下仍有模板，请先删除模板");
        }
        memberMapper.delete(new LambdaQueryWrapper<SysAiTeamMember>()
                .eq(SysAiTeamMember::getTenantId, s.getTenantId())
                .eq(SysAiTeamMember::getSpaceId, spaceId));
        spaceMapper.deleteById(spaceId);
    }

    // ---- 成员 ----

    @Override
    public List<Map<String, Object>> members(Long spaceId) {
        LoginUser user = require("system:config:list");
        SysAiTeamSpace s = requireSpace(spaceId);
        requireRole(user, s, "VIEWER");
        List<Map<String, Object>> out = new ArrayList<>();
        for (SysAiTeamMember m : memberMapper.selectList(new LambdaQueryWrapper<SysAiTeamMember>()
                .eq(SysAiTeamMember::getTenantId, s.getTenantId())
                .eq(SysAiTeamMember::getSpaceId, spaceId)
                .orderByAsc(SysAiTeamMember::getMemberId))) {
            Map<String, Object> view = new LinkedHashMap<>();
            view.put("userId", m.getUserId());
            view.put("role", m.getRole());
            view.put("createdAt", m.getCreatedAt());
            out.add(view);
        }
        return out;
    }

    @Override
    public Map<String, Object> addMember(Long spaceId, Map<String, Object> body) {
        LoginUser user = require("system:config:edit");
        SysAiTeamSpace s = requireSpace(spaceId);
        requireRole(user, s, "ADMIN");
        Long userId = longVal(body.get("userId"));
        if (userId == null) throw new ServiceException("[AI_TEAM_005] 请指定成员用户 ID");
        String role = norm(body.get("role"), ROLES, "VIEWER");
        if ("OWNER".equals(role)) throw new ServiceException("[AI_TEAM_006] 不能通过成员接口授予 OWNER 角色");
        SysAiTeamMember m = memberMapper.selectOne(new LambdaQueryWrapper<SysAiTeamMember>()
                .eq(SysAiTeamMember::getTenantId, s.getTenantId())
                .eq(SysAiTeamMember::getSpaceId, spaceId)
                .eq(SysAiTeamMember::getUserId, userId));
        if (m == null) {
            m = new SysAiTeamMember();
            m.setTenantId(s.getTenantId());
            m.setSpaceId(spaceId);
            m.setUserId(userId);
            m.setRole(role);
            m.setCreatedAt(LocalDateTime.now());
            memberMapper.insert(m);
        } else {
            m.setRole(role);
            memberMapper.updateById(m);
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("userId", m.getUserId());
        out.put("role", m.getRole());
        out.put("spaceId", spaceId);
        return out;
    }

    @Override
    public void removeMember(Long spaceId, Long userId) {
        LoginUser user = require("system:config:edit");
        SysAiTeamSpace s = requireSpace(spaceId);
        requireRole(user, s, "ADMIN");
        if (userId != null && userId.equals(s.getOwner())) {
            throw new ServiceException("[AI_TEAM_007] 不能移除空间创建者");
        }
        memberMapper.delete(new LambdaQueryWrapper<SysAiTeamMember>()
                .eq(SysAiTeamMember::getTenantId, s.getTenantId())
                .eq(SysAiTeamMember::getSpaceId, spaceId)
                .eq(SysAiTeamMember::getUserId, userId));
    }

    // ---- 模板 ----

    @Override
    public List<Map<String, Object>> templates(Long spaceId, String category) {
        LoginUser user = require("system:config:list");
        SysAiTeamSpace s = requireSpace(spaceId);
        requireRole(user, s, "VIEWER");
        LambdaQueryWrapper<SysAiTemplate> q = new LambdaQueryWrapper<SysAiTemplate>()
                .eq(SysAiTemplate::getTenantId, s.getTenantId())
                .eq(SysAiTemplate::getSpaceId, spaceId)
                .orderByDesc(SysAiTemplate::getUpdatedAt);
        if (category != null && !category.isBlank()) q.eq(SysAiTemplate::getCategory, category.trim().toUpperCase(Locale.ROOT));
        List<Map<String, Object>> out = new ArrayList<>();
        for (SysAiTemplate t : templateMapper.selectList(q)) out.add(templateView(t));
        return out;
    }

    @Override
    public Map<String, Object> createTemplate(Long spaceId, Map<String, Object> body) {
        LoginUser user = require("system:config:edit");
        SysAiTeamSpace s = requireSpace(spaceId);
        requireRole(user, s, "EDITOR");
        String code = trunc(upper(str(body.get("code")), ""), 64);
        String name = trunc(str(body.get("name")), 128);
        if (!code.matches("^[A-Za-z0-9_.-]{2,64}$")) {
            throw new ServiceException("[AI_TEAM_008] 模板标识需为 2-64 位字母、数字或 _ . -");
        }
        if (name.isEmpty()) throw new ServiceException("[AI_TEAM_009] 模板名称不能为空");
        Long dup = templateMapper.selectCount(new LambdaQueryWrapper<SysAiTemplate>()
                .eq(SysAiTemplate::getTenantId, s.getTenantId())
                .eq(SysAiTemplate::getSpaceId, spaceId)
                .eq(SysAiTemplate::getCode, code));
        if (dup != null && dup > 0) throw new ServiceException("[AI_TEAM_010] 同空间内模板标识已存在：" + code);

        SysAiTemplate t = new SysAiTemplate();
        t.setTenantId(s.getTenantId());
        t.setSpaceId(spaceId);
        t.setCode(code);
        t.setName(name);
        t.setCategory(norm(body.get("category"), CATEGORIES, "AGENT"));
        t.setDescription(trunc(str(body.get("description")), 500));
        t.setContentJson(validateContent(body.get("content")));
        t.setTags(trunc(str(body.get("tags")), 500));
        t.setVersion(1);
        t.setStatus(norm(body.get("status"), STATUSES, "DRAFT"));
        t.setShareEnabled(false);
        t.setCreatedBy(user.getUserId());
        LocalDateTime now = LocalDateTime.now();
        t.setCreatedAt(now);
        t.setUpdatedAt(now);
        templateMapper.insert(t);
        return templateView(t);
    }

    @Override
    public Map<String, Object> updateTemplate(Long templateId, Map<String, Object> body) {
        LoginUser user = require("system:config:edit");
        SysAiTemplate t = requireTemplate(templateId);
        requireRole(user, requireSpace(t.getSpaceId()), "EDITOR");
        if (body.containsKey("name")) {
            String name = trunc(str(body.get("name")), 128);
            if (name.isEmpty()) throw new ServiceException("[AI_TEAM_009] 模板名称不能为空");
            t.setName(name);
        }
        if (body.containsKey("description")) t.setDescription(trunc(str(body.get("description")), 500));
        if (body.containsKey("tags")) t.setTags(trunc(str(body.get("tags")), 500));
        if (body.containsKey("category")) t.setCategory(norm(body.get("category"), CATEGORIES, t.getCategory()));
        if (body.containsKey("content")) t.setContentJson(validateContent(body.get("content")));
        if (body.containsKey("status")) t.setStatus(norm(body.get("status"), STATUSES, t.getStatus()));
        t.setVersion((t.getVersion() == null ? 1 : t.getVersion()) + 1);
        // 内容或状态变更使既有分享失效，避免旧令牌读到过期快照
        invalidateShare(t);
        t.setUpdatedAt(LocalDateTime.now());
        templateMapper.updateById(t);
        return templateView(t);
    }

    @Override
    public void deleteTemplate(Long templateId) {
        LoginUser user = require("system:config:edit");
        SysAiTemplate t = requireTemplate(templateId);
        requireRole(user, requireSpace(t.getSpaceId()), "EDITOR");
        shareMapper.delete(new LambdaQueryWrapper<SysAiTemplateShare>()
                .eq(SysAiTemplateShare::getTenantId, t.getTenantId())
                .eq(SysAiTemplateShare::getTemplateId, templateId));
        templateMapper.deleteById(templateId);
    }

    @Override
    public Map<String, Object> publishTemplate(Long templateId) {
        return changeStatus(templateId, "PUBLISHED");
    }

    @Override
    public Map<String, Object> archiveTemplate(Long templateId) {
        return changeStatus(templateId, "ARCHIVED");
    }

    private Map<String, Object> changeStatus(Long templateId, String status) {
        LoginUser user = require("system:config:edit");
        SysAiTemplate t = requireTemplate(templateId);
        requireRole(user, requireSpace(t.getSpaceId()), "EDITOR");
        t.setStatus(status);
        invalidateShare(t);
        t.setUpdatedAt(LocalDateTime.now());
        templateMapper.updateById(t);
        return templateView(t);
    }

    // ---- 分享 ----

    @Override
    public Map<String, Object> shareTemplate(Long templateId, Map<String, Object> body) {
        LoginUser user = require("system:config:edit");
        SysAiTemplate t = requireTemplate(templateId);
        requireRole(user, requireSpace(t.getSpaceId()), "EDITOR");
        if (!"PUBLISHED".equals(t.getStatus())) {
            throw new ServiceException("[AI_TEAM_011] 仅已发布的模板可生成分享链接");
        }
        String permission = norm(body.get("permission"), SHARE_PERMISSIONS, "VIEW");
        LocalDateTime expiresAt = null;
        String rawExp = str(body.get("expiresAt"));
        if (rawExp != null && !rawExp.isBlank()) {
            try {
                expiresAt = LocalDateTime.parse(rawExp.trim());
            } catch (Exception e) {
                throw new ServiceException("[AI_TEAM_012] 过期时间格式不合法，需为 ISO 本地日期时间");
            }
            if (!expiresAt.isAfter(LocalDateTime.now())) {
                throw new ServiceException("[AI_TEAM_013] 分享过期时间必须晚于当前时间");
            }
        }
        // 重新分享先撤销旧令牌，保证同一模板仅有一个有效分享
        revokeActiveShares(t.getTenantId(), templateId);
        byte[] bytes = new byte[24];
        RND.nextBytes(bytes);
        String token = "tpl_" + HexFormat.of().formatHex(bytes);
        SysAiTemplateShare share = new SysAiTemplateShare();
        share.setTenantId(t.getTenantId());
        share.setTemplateId(templateId);
        share.setToken(token);
        share.setPermission(permission);
        share.setExpiresAt(expiresAt);
        share.setCreatedBy(user.getUserId());
        share.setCreatedAt(LocalDateTime.now());
        shareMapper.insert(share);

        t.setShareToken(token);
        t.setShareEnabled(true);
        t.setShareAclJson("{\"permission\":\"" + permission + "\"}");
        t.setShareExpiresAt(expiresAt);
        t.setUpdatedAt(LocalDateTime.now());
        templateMapper.updateById(t);
        Map<String, Object> out = templateView(t);
        out.put("shareToken", token);
        out.put("shareUrl", "/ai/team-space/shared/" + token);
        out.put("permission", permission);
        return out;
    }

    @Override
    public Map<String, Object> revokeShare(Long templateId) {
        LoginUser user = require("system:config:edit");
        SysAiTemplate t = requireTemplate(templateId);
        requireRole(user, requireSpace(t.getSpaceId()), "EDITOR");
        invalidateShare(t);
        templateMapper.updateById(t);
        return templateView(t);
    }

    @Override
    public Map<String, Object> resolveShared(String token) {
        require("system:config:list");
        String tenantId = TenantIsolationGuard.requireTenantId();
        SysAiTemplateShare share = activeShare(tenantId, token);
        SysAiTemplate t = requireTemplate(share.getTemplateId());
        if (!tenantId.equals(t.getTenantId()) || !Boolean.TRUE.equals(t.getShareEnabled())
                || !token.equals(t.getShareToken()) || !"PUBLISHED".equals(t.getStatus())) {
            throw new ServiceException("[AI_TEAM_014] 分享链接已失效或已被撤销");
        }
        Map<String, Object> out = templateView(t);
        out.put("permission", share.getPermission());
        out.put("shared", true);
        return out;
    }

    @Override
    public Map<String, Object> copyToSpace(String token, Long targetSpaceId) {
        LoginUser user = require("system:config:edit");
        String tenantId = TenantIsolationGuard.requireTenantId();
        SysAiTemplateShare share = activeShare(tenantId, token);
        if (!"COPY".equals(share.getPermission())) {
            throw new ServiceException("[AI_TEAM_015] 该分享未授权复制权限");
        }
        SysAiTemplate source = requireTemplate(share.getTemplateId());
        if (!tenantId.equals(source.getTenantId()) || !Boolean.TRUE.equals(source.getShareEnabled())
                || !token.equals(source.getShareToken())) {
            throw new ServiceException("[AI_TEAM_014] 分享链接已失效或已被撤销");
        }
        SysAiTeamSpace target = requireSpace(targetSpaceId);
        if (!tenantId.equals(target.getTenantId())) {
            throw new ServiceException("[AI_TEAM_016] 目标空间不存在或无权访问");
        }
        requireRole(user, target, "EDITOR");
        SysAiTemplate copy = new SysAiTemplate();
        copy.setTenantId(tenantId);
        copy.setSpaceId(targetSpaceId);
        String suffix = HexFormat.of().formatHex(new byte[] { (byte) RND.nextInt(256), (byte) RND.nextInt(256) });
        copy.setCode(trunc(source.getCode() + "_" + suffix, 64));
        copy.setName(trunc(source.getName() + "（副本）", 128));
        copy.setCategory(source.getCategory());
        copy.setDescription(source.getDescription());
        copy.setContentJson(source.getContentJson());
        copy.setTags(source.getTags());
        copy.setVersion(1);
        copy.setStatus("DRAFT");
        copy.setShareEnabled(false);
        copy.setCreatedBy(user.getUserId());
        LocalDateTime now = LocalDateTime.now();
        copy.setCreatedAt(now);
        copy.setUpdatedAt(now);
        templateMapper.insert(copy);
        return templateView(copy);
    }

    @Override
    public List<Map<String, Object>> market(String category, String keyword) {
        require("system:config:list");
        String tenantId = TenantIsolationGuard.requireTenantId();
        LambdaQueryWrapper<SysAiTemplate> q = new LambdaQueryWrapper<SysAiTemplate>()
                .eq(SysAiTemplate::getTenantId, tenantId)
                .eq(SysAiTemplate::getStatus, "PUBLISHED")
                .orderByDesc(SysAiTemplate::getUpdatedAt);
        if (category != null && !category.isBlank()) {
            q.eq(SysAiTemplate::getCategory, category.trim().toUpperCase(Locale.ROOT));
        }
        List<Map<String, Object>> out = new ArrayList<>();
        String kw = keyword == null ? "" : keyword.trim().toLowerCase(Locale.ROOT);
        for (SysAiTemplate t : templateMapper.selectList(q)) {
            if (!kw.isEmpty() && !(safeLower(t.getName()).contains(kw) || safeLower(t.getDescription()).contains(kw)
                    || safeLower(t.getTags()).contains(kw))) {
                continue;
            }
            Map<String, Object> view = templateView(t);
            view.put("spaceName", safeNameOfSpace(tenantId, t.getSpaceId()));
            out.add(view);
        }
        return out;
    }

    // ---- 内部工具 ----

    private LoginUser require(String permission) {
        LoginUser u = LoginHelper.getLoginUser();
        if (u == null || u.getUserId() == null) throw new ServiceException("[AI_TEAM_FORBIDDEN] 未登录");
        if (!isSuper(u) && (u.getMenuPermission() == null || !u.getMenuPermission().contains(permission))) {
            throw new ServiceException("[AI_TEAM_FORBIDDEN] 缺少权限：" + permission);
        }
        TenantIsolationGuard.requireTenantId();
        return u;
    }

    private static boolean isSuper(LoginUser u) {
        return LoginHelper.isSuperAdmin(u.getUserId());
    }

    private String roleOf(String tenantId, SysAiTeamSpace s, LoginUser user) {
        if (s.getOwner() != null && s.getOwner().equals(user.getUserId())) return "OWNER";
        SysAiTeamMember m = memberMapper.selectOne(new LambdaQueryWrapper<SysAiTeamMember>()
                .eq(SysAiTeamMember::getTenantId, tenantId)
                .eq(SysAiTeamMember::getSpaceId, s.getSpaceId())
                .eq(SysAiTeamMember::getUserId, user.getUserId()));
        return m == null ? null : m.getRole();
    }

    private void requireRole(LoginUser user, SysAiTeamSpace space, String minRole) {
        if (isSuper(user)) return;
        String role = roleOf(space.getTenantId(), space, user);
        if (role == null || rank(role) < rank(minRole)) {
            throw new ServiceException("[AI_TEAM_FORBIDDEN] 需要 " + minRole + " 及以上空间角色");
        }
    }

    private static int rank(String role) {
        return switch (role) {
            case "OWNER" -> 4;
            case "ADMIN" -> 3;
            case "EDITOR" -> 2;
            case "VIEWER" -> 1;
            default -> 0;
        };
    }

    private void addOwnerMember(String tenantId, Long spaceId, Long userId) {
        SysAiTeamMember m = new SysAiTeamMember();
        m.setTenantId(tenantId);
        m.setSpaceId(spaceId);
        m.setUserId(userId);
        m.setRole("OWNER");
        m.setCreatedAt(LocalDateTime.now());
        memberMapper.insert(m);
    }

    private SysAiTeamSpace requireSpace(Long spaceId) {
        if (spaceId == null) throw new ServiceException("[AI_TEAM_017] 空间 ID 不能为空");
        SysAiTeamSpace s = spaceMapper.selectById(spaceId);
        if (s == null || !TenantIsolationGuard.requireTenantId().equals(s.getTenantId())) {
            throw new ServiceException("[AI_TEAM_018] 团队空间不存在或无权访问");
        }
        return s;
    }

    private SysAiTemplate requireTemplate(Long templateId) {
        if (templateId == null) throw new ServiceException("[AI_TEAM_019] 模板 ID 不能为空");
        SysAiTemplate t = templateMapper.selectById(templateId);
        if (t == null || !TenantIsolationGuard.requireTenantId().equals(t.getTenantId())) {
            throw new ServiceException("[AI_TEAM_020] 模板不存在或无权访问");
        }
        return t;
    }

    private SysAiTemplateShare activeShare(String tenantId, String token) {
        if (token == null || token.isBlank()) throw new ServiceException("[AI_TEAM_021] 分享令牌不能为空");
        SysAiTemplateShare share = shareMapper.selectOne(new LambdaQueryWrapper<SysAiTemplateShare>()
                .eq(SysAiTemplateShare::getTenantId, tenantId)
                .eq(SysAiTemplateShare::getToken, token.trim()));
        if (share == null || share.getRevokedAt() != null
                || (share.getExpiresAt() != null && share.getExpiresAt().isBefore(LocalDateTime.now()))) {
            throw new ServiceException("[AI_TEAM_014] 分享链接已失效或已被撤销");
        }
        return share;
    }

    private void invalidateShare(SysAiTemplate t) {
        revokeActiveShares(t.getTenantId(), t.getTemplateId());
        t.setShareToken(null);
        t.setShareEnabled(false);
        t.setShareAclJson(null);
        t.setShareExpiresAt(null);
    }

    private void revokeActiveShares(String tenantId, Long templateId) {
        List<SysAiTemplateShare> active = shareMapper.selectList(new LambdaQueryWrapper<SysAiTemplateShare>()
                .eq(SysAiTemplateShare::getTenantId, tenantId)
                .eq(SysAiTemplateShare::getTemplateId, templateId)
                .isNull(SysAiTemplateShare::getRevokedAt));
        for (SysAiTemplateShare s : active) {
            s.setRevokedAt(LocalDateTime.now());
            shareMapper.updateById(s);
        }
    }

    /** 模板内容必须是合法 JSON 对象/数组，且不含脚本载荷；拒绝任意 HTML 片段 */
    private String validateContent(Object content) {
        if (!(content instanceof Map<?, ?>) && !(content instanceof List<?>)) {
            throw new ServiceException("[AI_TEAM_022] 模板内容必须为结构化 JSON");
        }
        String json;
        try {
            json = MAPPER.writeValueAsString(content);
        } catch (Exception e) {
            throw new ServiceException("[AI_TEAM_022] 模板内容序列化失败");
        }
        if (json.length() > MAX_CONTENT_BYTES) {
            throw new ServiceException("[AI_TEAM_023] 模板内容不得超过 64KB");
        }
        if (DANGEROUS.matcher(json).find()) {
            throw new ServiceException("[AI_TEAM_024] 模板内容包含不允许的脚本或 HTML 片段");
        }
        return json;
    }

    private String safeNameOfSpace(String tenantId, Long spaceId) {
        try {
            SysAiTeamSpace s = spaceMapper.selectOne(new LambdaQueryWrapper<SysAiTeamSpace>()
                    .eq(SysAiTeamSpace::getTenantId, tenantId).eq(SysAiTeamSpace::getSpaceId, spaceId));
            return s == null ? "" : s.getName();
        } catch (Exception e) {
            return "";
        }
    }

    private static Map<String, Object> spaceView(SysAiTeamSpace s) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("spaceId", s.getSpaceId());
        m.put("code", s.getCode());
        m.put("name", s.getName());
        m.put("description", s.getDescription());
        m.put("owner", s.getOwner());
        m.put("visibility", s.getVisibility());
        m.put("createdAt", s.getCreatedAt());
        m.put("updatedAt", s.getUpdatedAt());
        return m;
    }

    private static Map<String, Object> templateView(SysAiTemplate t) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("templateId", t.getTemplateId());
        m.put("spaceId", t.getSpaceId());
        m.put("code", t.getCode());
        m.put("name", t.getName());
        m.put("category", t.getCategory());
        m.put("description", t.getDescription());
        m.put("content", parse(t.getContentJson()));
        m.put("tags", t.getTags());
        m.put("version", t.getVersion());
        m.put("status", t.getStatus());
        m.put("shareEnabled", Boolean.TRUE.equals(t.getShareEnabled()));
        m.put("shareToken", t.getShareToken());
        m.put("shareExpiresAt", t.getShareExpiresAt());
        m.put("createdBy", t.getCreatedBy());
        m.put("createdAt", t.getCreatedAt());
        m.put("updatedAt", t.getUpdatedAt());
        return m;
    }

    private static Object parse(String json) {
        if (json == null || json.isBlank()) return Map.of();
        try {
            return MAPPER.readValue(json, Object.class);
        } catch (Exception e) {
            return Map.of();
        }
    }

    private static String safeLower(String s) {
        return s == null ? "" : s.toLowerCase(Locale.ROOT);
    }

    private static String str(Object o) {
        return o == null ? "" : String.valueOf(o).trim();
    }

    private static Long longVal(Object o) {
        if (o == null || String.valueOf(o).isBlank()) return null;
        try {
            return Long.valueOf(String.valueOf(o).trim());
        } catch (NumberFormatException e) {
            throw new ServiceException("[AI_TEAM_025] 数字参数格式不合法");
        }
    }

    private static String upper(String s, String fallback) {
        return s.isEmpty() ? fallback : s.toUpperCase(Locale.ROOT);
    }

    private static String trunc(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max);
    }

    private static String norm(Object o, Set<String> allowed, String fallback) {
        String v = str(o).toUpperCase(Locale.ROOT);
        return allowed.contains(v) ? v : fallback;
    }
}
