package org.flowengine.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantIsolationGuard;
import org.flowengine.system.domain.SysClientRelease;
import org.flowengine.system.mapper.SysClientReleaseMapper;
import org.flowengine.system.service.ClientReleaseActionPort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 客户端发布治理：权限+租户+灰度确定性分流+回滚。 */
@Service
@RequiredArgsConstructor
public class ClientReleaseActionService implements ClientReleaseActionPort {

    private final SysClientReleaseMapper mapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> publish(Map<String, Object> body) {
        requireWrite("system:client:edit");
        rejectAi(body);
        String clientId = str(body.get("clientId"));
        String version = str(body.get("version"));
        if (clientId == null || version == null) {
            throw new ServiceException("clientId/version 不能为空");
        }
        int gray = intVal(body.get("grayPercent"));
        if (gray < 0 || gray > 100) {
            throw new ServiceException("grayPercent 必须在 0-100");
        }
        String tenantId = TenantIsolationGuard.requireTenantId();
        Long exists = mapper.selectCount(new LambdaQueryWrapper<SysClientRelease>()
            .eq(SysClientRelease::getTenantId, tenantId)
            .eq(SysClientRelease::getClientId, clientId)
            .eq(SysClientRelease::getVersion, version));
        if (exists != null && exists > 0) {
            throw new ServiceException("[CLIENT_VERSION_EXISTS] 版本已存在");
        }
        SysClientRelease r = new SysClientRelease();
        r.setTenantId(TenantIsolationGuard.requireTenantId());
        r.setClientId(clientId);
        r.setVersion(version);
        r.setDownloadUrl(str(body.get("downloadUrl")));
        r.setSha256(str(body.get("sha256")));
        r.setGrayPercent(gray);
        r.setStatus(gray >= 100 ? "PUBLISHED" : "GRAY");
        r.setCreatedBy(safeUserId());
        r.setCreatedAt(LocalDateTime.now());
        r.setPublishedAt(LocalDateTime.now());
        mapper.insert(r);
        return toMap(r);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> rollback(Long releaseId) {
        requireWrite("system:client:edit");
        SysClientRelease target = mapper.selectById(releaseId);
        if (target == null) {
            throw new ServiceException("发布记录不存在");
        }
        String tenantId = TenantIsolationGuard.requireTenantId();
        if (!tenantId.equals(target.getTenantId())) {
            throw new ServiceException("[CLIENT_TENANT_MISMATCH]");
        }
        SysClientRelease previous = mapper.selectOne(new LambdaQueryWrapper<SysClientRelease>()
            .eq(SysClientRelease::getTenantId, tenantId)
            .eq(SysClientRelease::getClientId, target.getClientId())
            .eq(SysClientRelease::getStatus, "PUBLISHED")
            .ne(SysClientRelease::getReleaseId, releaseId)
            .orderByDesc(SysClientRelease::getReleaseId).last("limit 1"));
        target.setStatus("ROLLED_BACK");
        mapper.updateById(target);
        if (previous != null) {
            previous.setStatus("PUBLISHED");
            previous.setGrayPercent(100);
            mapper.updateById(previous);
        }
        Map<String, Object> out = toMap(target);
        out.put("restoredReleaseId", previous == null ? null : previous.getReleaseId());
        return out;
    }

    @Override
    public Map<String, Object> resolve(String clientId, String currentVersion, String deviceId) {
        LoginUser user = LoginHelper.getLoginUser();
        if (user == null || user.getUserId() == null) {
            throw new ServiceException("[CLIENT_AUTH_REQUIRED] 未认证");
        }
        String tenantId = TenantIsolationGuard.requireTenantId();
        List<SysClientRelease> rows = mapper.selectList(new LambdaQueryWrapper<SysClientRelease>()
            .eq(SysClientRelease::getTenantId, tenantId)
            .eq(SysClientRelease::getClientId, clientId)
            .in(SysClientRelease::getStatus, "PUBLISHED", "GRAY")
            .orderByDesc(SysClientRelease::getReleaseId));
        SysClientRelease chosen = null;
        int bucket = Math.floorMod((deviceId == null ? "" : deviceId).hashCode(), 100);
        for (SysClientRelease r : rows) {
            if ("PUBLISHED".equals(r.getStatus()) || bucket < r.getGrayPercent()) {
                chosen = r;
                break;
            }
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("clientId", clientId);
        out.put("currentVersion", currentVersion);
        out.put("hasUpdate", chosen != null && !chosen.getVersion().equals(currentVersion));
        if (chosen != null) {
            out.put("releaseId", chosen.getReleaseId());
            out.put("version", chosen.getVersion());
            out.put("downloadUrl", chosen.getDownloadUrl());
            out.put("sha256", chosen.getSha256());
            out.put("strategy", chosen.getStatus());
        }
        return out;
    }

    private void rejectAi(Map<String, Object> body) {
        if (body != null && "AI".equalsIgnoreCase(str(body.get("actorType")))) {
            throw new ServiceException("[CLIENT_AI_FORBIDDEN] AI 只能查询诊断，不能发布或回滚");
        }
    }

    private void requireWrite(String permission) {
        LoginUser user = LoginHelper.getLoginUser();
        if (user == null || user.getUserId() == null) {
            throw new ServiceException("[CLIENT_AUTH_REQUIRED] 未登录");
        }
        if (!LoginHelper.isSuperAdmin(user.getUserId())) {
            if (user.getMenuPermission() == null || !user.getMenuPermission().contains(permission)) {
                throw new ServiceException("[CLIENT_FORBIDDEN] 缺少权限: " + permission);
            }
        }
        TenantIsolationGuard.requireTenantId();
    }

    private Long safeUserId() {
        try { return LoginHelper.getUserId(); } catch (Exception e) { return null; }
    }

    private String str(Object o) {
        if (o == null) return null;
        String s = String.valueOf(o).trim();
        return s.isEmpty() ? null : s;
    }

    private int intVal(Object o) {
        if (o == null) return 0;
        try { return Integer.parseInt(String.valueOf(o)); }
        catch (NumberFormatException e) { throw new ServiceException("grayPercent 必须为整数"); }
    }

    private Map<String, Object> toMap(SysClientRelease r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("releaseId", r.getReleaseId());
        m.put("clientId", r.getClientId());
        m.put("version", r.getVersion());
        m.put("grayPercent", r.getGrayPercent());
        m.put("status", r.getStatus());
        m.put("downloadUrl", r.getDownloadUrl());
        return m;
    }
}
