package org.flowengine.web.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.domain.event.AiEventOutbox;
import org.flowengine.domain.event.AiEventOutbox.OutboxMessage;
import org.flowengine.system.domain.bo.SysTenantBo;
import org.flowengine.system.domain.bo.SysTenantPackageBo;
import org.flowengine.system.domain.vo.SysTenantPackageVo;
import org.flowengine.system.domain.vo.SysTenantVo;
import org.flowengine.system.service.ISysTenantPackageService;
import org.flowengine.system.service.ISysTenantService;
import org.flowengine.system.service.TenantGovernanceActionPort;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 租户/套餐/配额 Action Mesh 实现（D0-01-01）。
 *
 * <p>传统 Controller 与本实现共用同一入口：所有写操作均产出标准 Outbox 事件，
 * 平台级治理动作强制超级管理员身份，且显式记录操作者租户上下文，缺失即拒绝。</p>
 */
@Service
public class TenantGovernanceActionService implements TenantGovernanceActionPort {

    private static final ObjectMapper OUTBOX_MAPPER = new ObjectMapper().registerModule(new JavaTimeModule());
    private static final String STATUS_NORMAL = "0";

    private final ISysTenantService tenantService;
    private final ISysTenantPackageService packageService;
    private final TenantQuotaStore quotaStore;
    private final ObjectProvider<AiEventOutbox> outboxProvider;

    public TenantGovernanceActionService(ISysTenantService tenantService,
                                         ISysTenantPackageService packageService,
                                         TenantQuotaStore quotaStore,
                                         ObjectProvider<AiEventOutbox> outboxProvider) {
        this.tenantService = tenantService;
        this.packageService = packageService;
        this.quotaStore = quotaStore;
        this.outboxProvider = outboxProvider;
    }

    @Override
    public Map<String, Object> queryTenant(Long id, String tenantId) {
        Operator op = requirePlatformOperator();
        SysTenantVo tenant = resolveTenant(id, tenantId);
        Map<String, Object> quota = quotaStore.loadOrDefault(tenant.getTenantId());
        if (Boolean.FALSE.equals(quota.get("persisted")) && tenant.getAccountCount() != null) {
            quota.put("maxUsers", tenant.getAccountCount());
        }
        quota.putAll(usage(tenant.getTenantId()));
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("tenantId", tenant.getTenantId());
        out.put("companyName", tenant.getCompanyName());
        out.put("status", tenant.getStatus());
        out.put("packageId", tenant.getPackageId());
        out.put("expireTime", tenant.getExpireTime());
        out.put("quota", quota);
        out.put("operatorTenantId", op.tenantId());
        return out;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> createTenant(SysTenantBo bo) {
        Operator op = requirePlatformOperator();
        if (bo == null) {
            throw new ServiceException("[TENANT_INPUT_REQUIRED] 租户参数不能为空");
        }
        if (bo.getCompanyName() == null || bo.getCompanyName().isBlank()) {
            throw new ServiceException("[TENANT_INPUT_REQUIRED] 企业名称不能为空");
        }
        if (!tenantService.checkCompanyNameUnique(bo)) {
            throw new ServiceException("[TENANT_DUPLICATE] 企业名称已存在");
        }
        long initialUsers = bo.getAccountCount() == null ? -1L : bo.getAccountCount();
        validateQuotaValue("maxUsers", initialUsers);
        bo.setAccountCount(initialUsers);
        Boolean ok = TenantHelper.ignore(() -> tenantService.insertByBo(bo));
        if (!Boolean.TRUE.equals(ok)) {
            throw new ServiceException("[TENANT_CREATE_FAILED] 创建租户失败");
        }
        SysTenantVo created = tenantService.queryById(bo.getId());
        if (created == null || created.getTenantId() == null) {
            throw new ServiceException("[TENANT_CREATE_FAILED] 创建租户后未能读取租户编号");
        }
        quotaStore.ensure(created.getTenantId(), initialUsers);
        Map<String, Object> after = new LinkedHashMap<>();
        after.put("tenantId", created.getTenantId());
        after.put("companyName", created.getCompanyName());
        after.put("packageId", created.getPackageId());
        after.put("maxUsers", initialUsers);
        appendOutbox("TenantCreated", "Tenant", created.getTenantId(), op,
                "tenant:" + created.getTenantId(), after);
        return result(true, "tenantId", created.getTenantId(), "accountCount", initialUsers);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> updateTenant(SysTenantBo bo) {
        Operator op = requirePlatformOperator();
        if (bo == null || bo.getId() == null) {
            throw new ServiceException("[TENANT_INPUT_REQUIRED] 租户主键不能为空");
        }
        SysTenantVo before = resolveTenant(bo.getId(), bo.getTenantId());
        String targetTenantId = before.getTenantId();
        tenantService.checkTenantAllowed(targetTenantId);
        bo.setTenantId(targetTenantId);
        if (!tenantService.checkCompanyNameUnique(bo)) {
            throw new ServiceException("[TENANT_DUPLICATE] 公司名称已存在");
        }
        Boolean ok = tenantService.updateByBo(bo);
        if (!Boolean.TRUE.equals(ok)) {
            throw new ServiceException("[TENANT_UPDATE_FAILED] 修改租户失败");
        }
        if (bo.getAccountCount() != null) {
            validateQuotaValue("maxUsers", bo.getAccountCount());
            Map<String, Object> cur = quotaStore.loadOrDefault(targetTenantId);
            quotaStore.upsert(targetTenantId, bo.getAccountCount(), asLong(cur.get("maxStorageMb"), -1L),
                    asLong(cur.get("monthlyAiTokens"), -1L), asInt(cur.get("rateLimitPerMinute"), 600),
                    op.userId());
        }
        Map<String, Object> after = new LinkedHashMap<>();
        after.put("tenantId", targetTenantId);
        after.put("companyName", bo.getCompanyName());
        after.put("accountCount", bo.getAccountCount());
        appendOutbox("TenantUpdated", "Tenant", targetTenantId, op, "tenant:" + targetTenantId, after);
        return result(true, "tenantId", targetTenantId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> changeTenantStatus(SysTenantBo bo) {
        Operator op = requirePlatformOperator();
        if (bo == null || bo.getStatus() == null || !(STATUS_NORMAL.equals(bo.getStatus()) || "1".equals(bo.getStatus()))) {
            throw new ServiceException("[TENANT_STATUS_INVALID] 租户状态只能为 0（正常）或 1（停用）");
        }
        SysTenantVo before = resolveTenant(bo.getId(), bo.getTenantId());
        String targetTenantId = before.getTenantId();
        tenantService.checkTenantAllowed(targetTenantId);
        bo.setId(before.getId());
        bo.setTenantId(targetTenantId);
        int rows = tenantService.updateTenantStatus(bo);
        if (rows <= 0) {
            throw new ServiceException("[TENANT_STATUS_FAILED] 修改租户状态失败");
        }
        Map<String, Object> after = new LinkedHashMap<>();
        after.put("tenantId", targetTenantId);
        after.put("fromStatus", before.getStatus());
        after.put("toStatus", bo.getStatus());
        appendOutbox("TenantStatusChanged", "Tenant", targetTenantId, op, "tenant:" + targetTenantId, after);
        return result(true, "tenantId", targetTenantId, "status", bo.getStatus());
    }

    @Override
    public Map<String, Object> switchTenant(String tenantId) {
        Operator op = requirePlatformOperator();
        if (tenantId == null || tenantId.isBlank()) {
            throw new ServiceException("[TENANT_INPUT_REQUIRED] 租户ID不能为空");
        }
        SysTenantVo target = tenantService.queryByTenantId(tenantId);
        if (target == null) {
            throw new ServiceException("[TENANT_NOT_FOUND] 目标租户不存在");
        }
        if (!STATUS_NORMAL.equals(target.getStatus())) {
            throw new ServiceException("[TENANT_DISABLED] 目标租户已停用，禁止切换");
        }
        if (!tenantService.checkExpireTime(tenantId)) {
            throw new ServiceException("[TENANT_EXPIRED] 目标租户已过期，禁止切换");
        }
        TenantHelper.setDynamic(tenantId, true);
        Map<String, Object> after = new LinkedHashMap<>();
        after.put("tenantId", tenantId);
        after.put("fromTenantId", op.tenantId());
        appendOutbox("TenantContextSwitched", "Tenant", tenantId, op, "tenant:" + tenantId, after);
        return result(true, "activeTenantId", tenantId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> savePackage(SysTenantPackageBo bo) {
        Operator op = requirePlatformOperator();
        if (bo == null || bo.getPackageName() == null || bo.getPackageName().isBlank()) {
            throw new ServiceException("[PACKAGE_INPUT_REQUIRED] 套餐名称不能为空");
        }
        if (!packageService.checkPackageNameUnique(bo)) {
            throw new ServiceException("[PACKAGE_DUPLICATE] 套餐名称已存在");
        }
        boolean create = bo.getPackageId() == null;
        Boolean ok = create ? packageService.insertByBo(bo) : packageService.updateByBo(bo);
        if (!Boolean.TRUE.equals(ok)) {
            throw new ServiceException("[PACKAGE_SAVE_FAILED] 保存套餐失败");
        }
        Long packageId = bo.getPackageId();
        if (packageId == null) {
            packageId = packageService.selectList().stream()
                    .filter(p -> bo.getPackageName().equals(p.getPackageName()))
                    .map(SysTenantPackageVo::getPackageId)
                    .findFirst().orElse(null);
        }
        Map<String, Object> after = new LinkedHashMap<>();
        after.put("packageId", packageId);
        after.put("packageName", bo.getPackageName());
        after.put("action", create ? "CREATE" : "UPDATE");
        appendOutbox("TenantPackageSaved", "TenantPackage", String.valueOf(packageId), op,
                "tenant-package:" + packageId, after);
        return result(true, "packageId", packageId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> changePackageStatus(SysTenantPackageBo bo) {
        Operator op = requirePlatformOperator();
        if (bo == null || bo.getPackageId() == null) {
            throw new ServiceException("[PACKAGE_INPUT_REQUIRED] 套餐主键不能为空");
        }
        if (!(STATUS_NORMAL.equals(bo.getStatus()) || "1".equals(bo.getStatus()))) {
            throw new ServiceException("[PACKAGE_STATUS_INVALID] 套餐状态只能为 0（正常）或 1（停用）");
        }
        SysTenantPackageVo before = packageService.queryById(bo.getPackageId());
        if (before == null) {
            throw new ServiceException("[PACKAGE_NOT_FOUND] 套餐不存在");
        }
        int rows = packageService.updatePackageStatus(bo);
        if (rows <= 0) {
            throw new ServiceException("[PACKAGE_STATUS_FAILED] 修改套餐状态失败");
        }
        Map<String, Object> after = new LinkedHashMap<>();
        after.put("packageId", bo.getPackageId());
        after.put("status", bo.getStatus());
        appendOutbox("TenantPackageStatusChanged", "TenantPackage", String.valueOf(bo.getPackageId()), op,
                "tenant-package:" + bo.getPackageId(), after);
        return result(true, "packageId", bo.getPackageId(), "status", bo.getStatus());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> syncTenantPackage(String tenantId, Long packageId) {
        Operator op = requirePlatformOperator();
        if (tenantId == null || tenantId.isBlank() || packageId == null) {
            throw new ServiceException("[PACKAGE_SYNC_INPUT_REQUIRED] 租户ID与套餐ID不能为空");
        }
        SysTenantVo tenant = resolveTenant(null, tenantId);
        tenantService.checkTenantAllowed(tenant.getTenantId());
        if (packageService.queryById(packageId) == null) {
            throw new ServiceException("[PACKAGE_NOT_FOUND] 套餐不存在");
        }
        Boolean ok = TenantHelper.ignore(() -> tenantService.syncTenantPackage(tenantId, packageId));
        if (!Boolean.TRUE.equals(ok)) {
            throw new ServiceException("[PACKAGE_SYNC_FAILED] 同步租户套餐失败");
        }
        Map<String, Object> after = new LinkedHashMap<>();
        after.put("tenantId", tenantId);
        after.put("packageId", packageId);
        appendOutbox("TenantPackageSynced", "Tenant", tenantId, op, "tenant:" + tenantId, after);
        return result(true, "tenantId", tenantId, "packageId", packageId);
    }

    @Override
    public Map<String, Object> getQuota(String tenantId) {
        Operator op = requirePlatformOperator();
        SysTenantVo tenant = resolveTenant(null, tenantId);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("tenantId", tenant.getTenantId());
        out.put("quota", quotaStore.loadOrDefault(tenant.getTenantId()));
        out.put("usage", usage(tenant.getTenantId()));
        out.put("operatorTenantId", op.tenantId());
        return out;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> updateQuota(String tenantId, Long maxUsers, Long maxStorageMb,
                                           Long monthlyAiTokens, Integer rateLimitPerMinute) {
        Operator op = requirePlatformOperator();
        SysTenantVo tenant = resolveTenant(null, tenantId);
        String targetTenantId = tenant.getTenantId();
        Map<String, Object> current = quotaStore.loadOrDefault(targetTenantId);
        long nextUsers = maxUsers == null ? asLong(current.get("maxUsers"), -1L) : maxUsers;
        long nextStorage = maxStorageMb == null ? asLong(current.get("maxStorageMb"), -1L) : maxStorageMb;
        long nextTokens = monthlyAiTokens == null ? asLong(current.get("monthlyAiTokens"), -1L) : monthlyAiTokens;
        int nextRate = rateLimitPerMinute == null ? asInt(current.get("rateLimitPerMinute"), 600) : rateLimitPerMinute;
        validateQuotaValue("maxUsers", nextUsers);
        validateQuotaValue("maxStorageMb", nextStorage);
        validateQuotaValue("monthlyAiTokens", nextTokens);
        if (nextRate <= 0) {
            throw new ServiceException("[TENANT_QUOTA_INVALID] rateLimitPerMinute 必须大于 0");
        }
        quotaStore.upsert(targetTenantId, nextUsers, nextStorage, nextTokens, nextRate, op.userId());
        Map<String, Object> after = new LinkedHashMap<>();
        after.put("tenantId", targetTenantId);
        after.put("maxUsers", nextUsers);
        after.put("maxStorageMb", nextStorage);
        after.put("monthlyAiTokens", nextTokens);
        after.put("rateLimitPerMinute", nextRate);
        appendOutbox("TenantQuotaUpdated", "TenantQuota", targetTenantId, op, "tenant:" + targetTenantId, after);
        Map<String, Object> out = new LinkedHashMap<>(after);
        out.put("success", true);
        return out;
    }

    private Map<String, Object> usage(String tenantId) {
        Map<String, Object> usage = new LinkedHashMap<>();
        usage.put("activeUsers", quotaStore.countActiveUsers(tenantId));
        usage.put("monthlyAiTokens", quotaStore.sumMonthlyAiTokens(tenantId));
        return usage;
    }

    private SysTenantVo resolveTenant(Long id, String tenantId) {
        SysTenantVo tenant = id != null ? tenantService.queryById(id) : tenantService.queryByTenantId(tenantId);
        if (tenant == null) {
            throw new ServiceException("[TENANT_NOT_FOUND] 租户不存在");
        }
        return tenant;
    }

    private Operator requirePlatformOperator() {
        Long userId = LoginHelper.getUserId();
        if (userId == null || !LoginHelper.isSuperAdmin(userId)) {
            throw new ServiceException("[TENANT_FORBIDDEN] 需要平台超级管理员权限");
        }
        String operatorTenantId = TenantHelper.getTenantIdOrDefault();
        if (operatorTenantId == null || operatorTenantId.isBlank()) {
            throw new ServiceException("[TENANT_CONTEXT_MISSING] 操作者租户上下文缺失");
        }
        return new Operator(userId, operatorTenantId);
    }

    private void validateQuotaValue(String field, long value) {
        if (value < -1) {
            throw new ServiceException("[TENANT_QUOTA_INVALID] " + field + " 必须为 -1（不限制）或非负数");
        }
    }

    private void appendOutbox(String eventType, String aggregateType, String aggregateId, Operator op,
                              String partitionKey, Map<String, Object> data) {
        AiEventOutbox outbox = outboxProvider == null ? null : outboxProvider.getIfAvailable();
        if (outbox == null) {
            // 20261228 修复：与 CAROUSEL/APP_ADMIN/SETTINGS 同口径 fail-closed，Outbox 缺失时拒绝写操作，避免事件静默丢失
            throw new ServiceException("[TENANT_OUTBOX_UNAVAILABLE] Outbox 未装配，写操作拒绝提交");
        }
        String eventId = UUID.randomUUID().toString();
        String eventTenantId = data.get("tenantId") instanceof String targetTenant && !targetTenant.isBlank()
                ? targetTenant : op.tenantId();
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("eventId", eventId);
        payload.put("event", eventType);
        payload.put("occurredAt", Instant.now().toString());
        payload.put("tenantId", eventTenantId);
        payload.put("aggregateId", aggregateId);
        payload.put("operatorId", op.userId());
        payload.put("operatorTenantId", op.tenantId());
        payload.put("correlationId", UUID.randomUUID().toString());
        payload.putAll(data);
        String json;
        try {
            json = OUTBOX_MAPPER.writeValueAsString(payload);
        } catch (Exception e) {
            throw new IllegalStateException("租户治理事件序列化失败: " + eventType, e);
        }
        outbox.append(new OutboxMessage(eventId, eventType, aggregateType, aggregateId,
                eventTenantId, partitionKey, json));
    }

    /** 第一个参数为 success，其余按 key,value 交替写入结果，避免奇数参数丢失字段。 */
    private static Map<String, Object> result(Object... items) {
        Map<String, Object> out = new LinkedHashMap<>();
        if (items.length > 0) {
            out.put("success", items[0]);
        }
        for (int i = 1; i + 1 < items.length; i += 2) {
            out.put(String.valueOf(items[i]), items[i + 1]);
        }
        return out;
    }

    private static long asLong(Object value, long fallback) {
        return value instanceof Number number ? number.longValue() : fallback;
    }

    private static int asInt(Object value, int fallback) {
        return value instanceof Number number ? number.intValue() : fallback;
    }

    private record Operator(Long userId, String tenantId) {
    }
}