package org.flowengine.common.tenant.properties;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

/**
 * 租户 配置属性
 *
 * @author 陈伟华
 */
@Data
@ConfigurationProperties(prefix = "tenant")
public class TenantProperties {

    /**
     * 是否启用
     */
    private Boolean enable;

    /**
     * 排除表
     */
    private List<String> excludes;

    /**
     * 兜底租户号
     *
     * <p>开发时间：2026-10-05，作者：chenweihua</p>
     *
     * <p>用途：登录态里取不到租户号时（未登录的开放接口、异步线程、
     * 会话已过期的重建请求），用它作为租户条件而不是放弃过滤。
     * 此前这类场景直接放行「不过滤」，等于把租户隔离整体关闭；
     * 租户过滤条件写成 NULL 时 INSERT 又会把 tenant_code 写成 NULL，
     * 导致带租户条件的查询查不到自己刚插入的数据。
     * 配一个默认租户号可让这两类场景都落到确定的租户上。
     *
     * <p>取值约定：默认 000000，与初始化数据里 sys_tenant / sys_user
     * 使用的默认租户一致；多租户部署时应通过环境变量
     * {@code TENANT_DEFAULT_TENANT_ID} 覆盖为各自的主租户号。</p>
     */
    private String defaultTenantId = "000000";

}
