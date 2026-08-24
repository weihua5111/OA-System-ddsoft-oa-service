package org.flowengine.infrastructure.form.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 20260328-陈伟华-表单设计模块配置属性
 */
@Data
@ConfigurationProperties(prefix = "flowengine.form")
public class FormProperties {

    /** 是否启用表单设计模块 */
    private boolean enabled = true;

    /** 表单内容缓存开关 */
    private boolean contentCacheEnabled = true;

    /** 表单内容缓存最大条数 */
    private int contentCacheMaxSize = 500;

    /** 表单内容缓存过期时间（秒） */
    private long contentCacheTtlSeconds = 3600;
}
