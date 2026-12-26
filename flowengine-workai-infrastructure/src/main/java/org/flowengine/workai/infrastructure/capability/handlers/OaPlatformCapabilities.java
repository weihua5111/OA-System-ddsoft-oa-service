package org.flowengine.workai.infrastructure.capability.handlers;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.workai.domain.model.ai.AiModels.CapabilityContext;
import org.flowengine.workai.domain.port.WaCapabilityHandler;
import org.flowengine.workai.domain.service.AiRules;
import org.flowengine.workai.domain.service.OaActionGateway;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

/**
 * 平台治理域（platform.*）能力处理器：2 个只读能力（JDBC 直查）+ 8 个写能力（经 Action 网关透传）。
 *
 * <p>平台治理读为跨租户治理读：始终校验 {@code system:tenant:query} 权限（超管放行），
 * 只返回必要字段；手机号脱敏。写能力一律经 {@link OaActionGateway#invokeAction} 走网关，
 * 超级管理员身份与租户上下文由 {@code TenantGovernanceActionService} 再次校验。</p>
 */
@Configuration
public class OaPlatformCapabilities {

    private static final String TENANT_QUERY_SCHEMA = "{\"type\":\"object\",\"properties\":{"
            + "\"keyword\":{\"type\":\"string\",\"description\":\"企业名称或联系人关键词，可空\"},"
            + "\"tenantId\":{\"type\":\"string\",\"description\":\"租户编号过滤，可空\"},"
            + "\"id\":{\"type\":\"string\",\"description\":\"租户主键ID过滤，可空\"},"
            + "\"packageId\":{\"type\":\"string\",\"description\":\"套餐ID过滤，可空\"},"
            + "\"status\":{\"type\":\"string\",\"description\":\"状态过滤：0正常 1停用，可空\"},"
            + "\"limit\":{\"type\":\"integer\",\"minimum\":1,\"maximum\":30,\"description\":\"最多返回条数，默认20，最大30\"}},"
            + "\"required\":[],\"additionalProperties\":false}";

    private static final String QUOTA_GET_SCHEMA = "{\"type\":\"object\",\"properties\":{"
            + "\"tenantId\":{\"type\":\"string\",\"description\":\"租户编号，缺省为当前租户；查询其他租户需 system:tenant:query 权限\"}},"
            + "\"required\":[],\"additionalProperties\":false}";

    private static final String TENANT_CREATE_SCHEMA = "{\"type\":\"object\",\"additionalProperties\":true,\"properties\":{"
            + "\"companyName\":{\"type\":\"string\",\"description\":\"企业名称，必填\"},"
            + "\"username\":{\"type\":\"string\",\"description\":\"租户初始管理员账号，必填\"},"
            + "\"password\":{\"type\":\"string\",\"description\":\"租户初始管理员明文密码，必填\"},"
            + "\"packageId\":{\"type\":[\"string\",\"integer\"],\"description\":\"租户套餐ID，必填\"},"
            + "\"contactUserName\":{\"type\":\"string\",\"description\":\"联系人\"},"
            + "\"contactPhone\":{\"type\":\"string\",\"description\":\"联系电话\"},"
            + "\"accountCount\":{\"type\":[\"string\",\"integer\"],\"description\":\"初始用户名额，-1 不限制\"},"
            + "\"maxUsers\":{\"type\":[\"string\",\"integer\"],\"description\":\"初始用户名额（accountCount 别名），-1 不限制\"},"
            + "\"licenseNumber\":{\"type\":\"string\",\"description\":\"统一社会信用代码\"},"
            + "\"address\":{\"type\":\"string\",\"description\":\"地址\"},"
            + "\"domain\":{\"type\":\"string\",\"description\":\"域名\"},"
            + "\"intro\":{\"type\":\"string\",\"description\":\"企业简介\"},"
            + "\"remark\":{\"type\":\"string\",\"description\":\"备注\"},"
            + "\"expireTime\":{\"type\":\"string\",\"description\":\"过期时间 yyyy-MM-dd 或 yyyy-MM-dd HH:mm:ss\"},"
            + "\"status\":{\"type\":[\"string\",\"integer\"],\"enum\":[\"0\",\"1\",0,1],\"description\":\"状态：0正常 1停用，缺省 0\"}},\"required\":[]}";

    private static final String TENANT_UPDATE_SCHEMA = "{\"type\":\"object\",\"additionalProperties\":true,\"properties\":{"
            + "\"id\":{\"type\":[\"string\",\"integer\"],\"description\":\"租户主键ID，必填\"},"
            + "\"tenantId\":{\"type\":\"string\",\"description\":\"租户编号（可选，用于定位与缓存失效）\"},"
            + "\"companyName\":{\"type\":\"string\",\"description\":\"企业名称\"},"
            + "\"contactUserName\":{\"type\":\"string\",\"description\":\"联系人\"},"
            + "\"contactPhone\":{\"type\":\"string\",\"description\":\"联系电话\"},"
            + "\"accountCount\":{\"type\":[\"string\",\"integer\"],\"description\":\"用户名额，-1 不限制；传入时同步配额\"},"
            + "\"maxUsers\":{\"type\":[\"string\",\"integer\"],\"description\":\"用户名额（accountCount 别名），-1 不限制\"},"
            + "\"licenseNumber\":{\"type\":\"string\",\"description\":\"统一社会信用代码\"},"
            + "\"address\":{\"type\":\"string\",\"description\":\"地址\"},"
            + "\"domain\":{\"type\":\"string\",\"description\":\"域名\"},"
            + "\"intro\":{\"type\":\"string\",\"description\":\"企业简介\"},"
            + "\"remark\":{\"type\":\"string\",\"description\":\"备注\"},"
            + "\"expireTime\":{\"type\":\"string\",\"description\":\"过期时间 yyyy-MM-dd 或 yyyy-MM-dd HH:mm:ss\"},\"required\":[]}";

    private static final String TENANT_STATUS_SCHEMA = "{\"type\":\"object\",\"additionalProperties\":true,\"properties\":{"
            + "\"id\":{\"type\":[\"string\",\"integer\"],\"description\":\"租户主键ID（与 tenantId 至少传一个）\"},"
            + "\"tenantId\":{\"type\":\"string\",\"description\":\"租户编号（与 id 至少传一个）\"},"
            + "\"status\":{\"type\":[\"string\",\"integer\"],\"enum\":[\"0\",\"1\",0,1],\"description\":\"目标状态：0正常 1停用，必填\"}},\"required\":[]}";

    private static final String TENANT_SWITCH_SCHEMA = "{\"type\":\"object\",\"additionalProperties\":true,\"properties\":{"
            + "\"tenantId\":{\"type\":\"string\",\"description\":\"目标租户编号（业务编号，必填；未传时回退 id）\"},"
            + "\"id\":{\"type\":[\"string\",\"integer\"],\"description\":\"目标租户编号兼容字段\"}},\"required\":[]}";

    private static final String PACKAGE_SAVE_SCHEMA = "{\"type\":\"object\",\"additionalProperties\":true,\"properties\":{"
            + "\"packageId\":{\"type\":[\"string\",\"integer\"],\"description\":\"套餐ID，空为新增、非空为修改（未传时回退 id）\"},"
            + "\"id\":{\"type\":[\"string\",\"integer\"],\"description\":\"套餐ID兼容字段\"},"
            + "\"packageName\":{\"type\":\"string\",\"description\":\"套餐名称，必填\"},"
            + "\"menuIds\":{\"type\":\"array\",\"items\":{\"type\":[\"string\",\"integer\"]},\"description\":\"关联菜单ID列表，缺省空数组\"},"
            + "\"menuCheckStrictly\":{\"type\":\"boolean\",\"description\":\"菜单树选择项是否关联显示\"},"
            + "\"status\":{\"type\":[\"string\",\"integer\"],\"enum\":[\"0\",\"1\",0,1],\"description\":\"状态：0正常 1停用，新增缺省 0\"},"
            + "\"remark\":{\"type\":\"string\",\"description\":\"备注\"}},\"required\":[]}";

    private static final String PACKAGE_STATUS_SCHEMA = "{\"type\":\"object\",\"additionalProperties\":true,\"properties\":{"
            + "\"packageId\":{\"type\":[\"string\",\"integer\"],\"description\":\"套餐ID，必填（未传时回退 id）\"},"
            + "\"id\":{\"type\":[\"string\",\"integer\"],\"description\":\"套餐ID兼容字段\"},"
            + "\"status\":{\"type\":[\"string\",\"integer\"],\"enum\":[\"0\",\"1\",0,1],\"description\":\"目标状态：0正常 1停用，必填\"}},\"required\":[]}";

    private static final String PACKAGE_SYNC_SCHEMA = "{\"type\":\"object\",\"additionalProperties\":true,\"properties\":{"
            + "\"tenantId\":{\"type\":\"string\",\"description\":\"租户编号，必填（必须从 args 传入，不回退上下文）\"},"
            + "\"packageId\":{\"type\":[\"string\",\"integer\"],\"description\":\"套餐ID，必填（未传时回退 id）\"},"
            + "\"id\":{\"type\":[\"string\",\"integer\"],\"description\":\"套餐ID兼容字段\"}},\"required\":[]}";

    private static final String QUOTA_UPDATE_SCHEMA = "{\"type\":\"object\",\"additionalProperties\":true,\"properties\":{"
            + "\"tenantId\":{\"type\":\"string\",\"description\":\"租户编号，必填\"},"
            + "\"maxUsers\":{\"type\":\"integer\",\"minimum\":-1,\"description\":\"用户名额，-1 不限制\"},"
            + "\"maxStorageMb\":{\"type\":\"integer\",\"minimum\":-1,\"description\":\"存储配额(MB)，-1 不限制\"},"
            + "\"monthlyAiTokens\":{\"type\":\"integer\",\"minimum\":-1,\"description\":\"每月 AI token 配额，-1 不限制\"},"
            + "\"rateLimitPerMinute\":{\"type\":\"integer\",\"minimum\":1,\"description\":\"每分钟请求配额，必须大于 0\"}},\"required\":[]}";

    private static final String TENANT_QUERY_PERMISSION = "system:tenant:query";

    private static OaActionGateway requireGateway(ObjectProvider<OaActionGateway> gateways) {
        OaActionGateway gateway = gateways == null ? null : gateways.getIfAvailable();
        if (gateway == null) {
            throw new IllegalStateException("OaActionGateway 未装配，平台治理写能力不可用");
        }
        return gateway;
    }

    /** 统一委派：经 Action 网关真实执行（dryRun=false），独立幂等键；网关拒绝原样返回。 */
    private static Map<String, Object> invoke(OaActionGateway gateway, CapabilityContext ctx,
                                              Map<String, Object> args, String actionCode) {
        String requestKey = "kernel:" + actionCode + ":" + UUID.randomUUID();
        return gateway.invokeAction(ctx.tenantId(), ctx.userId(), actionCode, null,
                args == null ? Map.of() : args, requestKey, true, null, Boolean.FALSE);
    }

    /**
     * 平台治理读权限校验：超管放行；其他用户校验 Sa-Token 登录态中的权限码。
     * 每次调用都按 ctx.userId() 判定，不依赖 admin 标志（能力试调用接口也会置 admin=true）。
     */
    private static void requireTenantQueryPermission(CapabilityContext ctx) {
        Long userId = ctx.userId();
        if (userId == null) {
            throw new IllegalArgumentException("缺少当前员工身份");
        }
        if (LoginHelper.isSuperAdmin(userId)) {
            return;
        }
        Set<String> permissions = null;
        try {
            LoginUser loginUser = LoginHelper.getLoginUser();
            permissions = loginUser == null ? null : loginUser.getMenuPermission();
        } catch (Exception ignore) {
            permissions = null;
        }
        if (permissions != null && permissions.contains(TENANT_QUERY_PERMISSION)) {
            return;
        }
        throw new IllegalArgumentException("当前用户缺少权限: " + TENANT_QUERY_PERMISSION);
    }

    @Bean
    WaCapabilityHandler oaPlatformTenantQuery(NamedParameterJdbcTemplate jdbc) {
        return new SimpleCapability("platform.tenant.query", "查询租户",
                "平台级查询租户列表（跨租户治理读，需 system:tenant:query 权限；支持关键词/租户编号/主键/套餐/状态过滤，手机号脱敏）",
                "平台", "READ", TENANT_QUERY_SCHEMA, (ctx, args) -> {
                    requireTenantQueryPermission(ctx);
                    String keyword = OaCapabilitySupport.str(args, "keyword", false, 50);
                    String tenantId = OaCapabilitySupport.str(args, "tenantId", false, 32);
                    Long id = OaCapabilitySupport.longArg(args, "id", false);
                    Long packageId = OaCapabilitySupport.longArg(args, "packageId", false);
                    String status = OaCapabilitySupport.str(args, "status", false, 4);
                    int limit = OaCapabilitySupport.limit(args, 20);
                    Map<String, Object> out = new LinkedHashMap<>();
                    List<Map<String, Object>> rows = jdbc.query(
                            "SELECT id, tenant_id, company_name, contact_user_name, contact_phone, package_id, "
                                    + "account_count, status, expire_time FROM sys_tenant "
                                    + "WHERE COALESCE(del_flag, '0') = '0' "
                                    + "AND (:kw = '' OR company_name ILIKE :like OR COALESCE(contact_user_name, '') ILIKE :like) "
                                    + "AND (:tenantId = '' OR tenant_id = :tenantId) "
                                    + "AND (CAST(:id AS BIGINT) IS NULL OR id = :id) "
                                    + "AND (CAST(:packageId AS BIGINT) IS NULL OR package_id = :packageId) "
                                    + "AND (:status = '' OR status = :status) "
                                    + "ORDER BY id ASC LIMIT :lim",
                            OaCapabilitySupport.params(ctx).addValue("kw", keyword)
                                    .addValue("like", "%" + keyword + "%")
                                    .addValue("tenantId", tenantId).addValue("id", id)
                                    .addValue("packageId", packageId).addValue("status", status)
                                    .addValue("lim", limit), (rs, i) -> {
                                        Object packageIdVal = rs.getObject("package_id");
                                        return OaCapabilitySupport.mapOf(
                                                "id", String.valueOf(rs.getLong("id")),
                                                "tenantId", rs.getString("tenant_id"),
                                                "companyName", rs.getString("company_name"),
                                                "contactUserName", rs.getString("contact_user_name"),
                                                "contactPhone", AiRules.maskSensitive(rs.getString("contact_phone")),
                                                "packageId", packageIdVal == null ? null : String.valueOf(packageIdVal),
                                                "accountCount", rs.getObject("account_count"),
                                                "status", rs.getString("status"),
                                                "expireTime", OaCapabilitySupport.fmtTimestamp(rs.getObject("expire_time")));
                                    });
                    out.put("count", rows.size());
                    out.put("items", rows);
                    return out;
                });
    }

    @Bean
    WaCapabilityHandler oaPlatformQuotaGet(NamedParameterJdbcTemplate jdbc) {
        return new SimpleCapability("platform.quota.get", "查询租户配额",
                "查询指定租户的配额（maxUsers/maxStorageMb/monthlyAiTokens/rateLimitPerMinute；无记录时返回默认不限制值不报错）；"
                        + "缺省当前租户，查询其他租户需 system:tenant:query 权限",
                "平台", "READ", QUOTA_GET_SCHEMA, (ctx, args) -> {
                    String target = OaCapabilitySupport.str(args, "tenantId", false, 32);
                    if (target.isEmpty()) {
                        target = ctx.tenantId();
                    }
                    if (target == null || target.isBlank()) {
                        throw new IllegalArgumentException("tenantId 不能为空（且当前上下文无租户）");
                    }
                    if (!target.equals(ctx.tenantId())) {
                        requireTenantQueryPermission(ctx);
                    }
                    Map<String, Object> out = new LinkedHashMap<>();
                    out.put("tenantId", target);
                    List<Map<String, Object>> rows = jdbc.query(
                            "SELECT max_users, max_storage_mb, monthly_ai_tokens, rate_limit_per_minute, update_time "
                                    + "FROM sys_tenant_quota WHERE tenant_id = :tenantId",
                            OaCapabilitySupport.params(ctx).addValue("tenantId", target), (rs, i) ->
                                    OaCapabilitySupport.mapOf(
                                            "maxUsers", rs.getLong("max_users"),
                                            "maxStorageMb", rs.getLong("max_storage_mb"),
                                            "monthlyAiTokens", rs.getLong("monthly_ai_tokens"),
                                            "rateLimitPerMinute", rs.getInt("rate_limit_per_minute"),
                                            "updateTime", OaCapabilitySupport.fmtTimestamp(rs.getObject("update_time"))));
                    if (rows.isEmpty()) {
                        // 与 TenantQuotaStore.loadOrDefault 一致：未落库时返回默认值，不写库、不报 500
                        out.put("maxUsers", -1L);
                        out.put("maxStorageMb", -1L);
                        out.put("monthlyAiTokens", -1L);
                        out.put("rateLimitPerMinute", 600);
                        out.put("persisted", false);
                        return out;
                    }
                    out.putAll(rows.get(0));
                    out.put("persisted", true);
                    return out;
                });
    }

    @Bean
    WaCapabilityHandler oaPlatformTenantCreate(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("platform.tenant.create", "创建租户",
                "创建租户并初始化配额与管理账号（平台级写操作，需平台超级管理员；经 Action 网关审计）",
                "平台", "WRITE", TENANT_CREATE_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "platform.tenant.create"));
    }

    @Bean
    WaCapabilityHandler oaPlatformTenantUpdate(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("platform.tenant.update", "修改租户",
                "修改租户基本资料（平台级写操作，需平台超级管理员；经 Action 网关审计）",
                "平台", "WRITE", TENANT_UPDATE_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "platform.tenant.update"));
    }

    @Bean
    WaCapabilityHandler oaPlatformTenantStatus(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("platform.tenant.status", "启停租户",
                "启用/停用租户（0正常/1停用；平台级写操作，需平台超级管理员；经 Action 网关审计）",
                "平台", "WRITE", TENANT_STATUS_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "platform.tenant.status"));
    }

    @Bean
    WaCapabilityHandler oaPlatformTenantSwitch(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("platform.tenant.switch", "切换租户上下文",
                "切换超级管理员的动态租户上下文（平台级写操作，需平台超级管理员；经 Action 网关审计）",
                "平台", "WRITE", TENANT_SWITCH_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "platform.tenant.switch"));
    }

    @Bean
    WaCapabilityHandler oaPlatformPackageSave(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("platform.package.save", "保存租户套餐",
                "新增或修改租户套餐（packageId 为空新增、非空修改；平台级写操作，需平台超级管理员；经 Action 网关审计）",
                "平台", "WRITE", PACKAGE_SAVE_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "platform.package.save"));
    }

    @Bean
    WaCapabilityHandler oaPlatformPackageStatus(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("platform.package.status", "启停租户套餐",
                "启用/停用租户套餐（0正常/1停用；平台级写操作，需平台超级管理员；经 Action 网关审计）",
                "平台", "WRITE", PACKAGE_STATUS_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "platform.package.status"));
    }

    @Bean
    WaCapabilityHandler oaPlatformPackageSync(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("platform.package.sync", "同步租户套餐菜单",
                "把套餐菜单同步到指定租户（tenantId 与 packageId 必须从 args 传入；平台级写操作，经 Action 网关审计）",
                "平台", "WRITE", PACKAGE_SYNC_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "platform.package.sync"));
    }

    @Bean
    WaCapabilityHandler oaPlatformQuotaUpdate(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("platform.quota.update", "调整租户配额",
                "调整租户配额并同步用户名额（-1 不限制；平台级写操作，需平台超级管理员；经 Action 网关审计）",
                "平台", "WRITE", QUOTA_UPDATE_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "platform.quota.update"));
    }
}
