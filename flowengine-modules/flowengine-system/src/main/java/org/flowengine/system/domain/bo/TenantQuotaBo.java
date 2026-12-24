package org.flowengine.system.domain.bo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Min;
import lombok.Data;

/**
 * 租户配额调整对象（D0-01-01）。
 *
 * <p>字段语义：{@code -1} 表示不限制；其余必须大于等于 0。更新动作统一经
 * {@code platform.quota.update} Action 执行，并同步 sys_tenant.account_count。</p>
 */
@Data
public class TenantQuotaBo {

    @NotBlank(message = "租户ID不能为空")
    private String tenantId;

    @Min(value = -1, message = "用户配额必须为 -1（不限制）或非负数")
    private Long maxUsers;

    @Min(value = -1, message = "存储配额必须为 -1（不限制）或非负数")
    private Long maxStorageMb;

    @Min(value = -1, message = "AI token 配额必须为 -1（不限制）或非负数")
    private Long monthlyAiTokens;

    @Min(value = 1, message = "每分钟请求配额必须大于 0")
    private Integer rateLimitPerMinute;
}