package org.flowengine.notice.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 通知公告模块配置属性
 * <p>
 * 用于配置通知公告模块的启用状态和相关参数
 *
 * @author 陈伟华
 * @date 2026-04-07
 */
@Data
@ConfigurationProperties(prefix = "flowengine.notice")
public class NoticeProperties {

    /**
     * 是否启用通知公告模块，默认true
     */
    private boolean enabled = true;

    /**
     * 虚拟线程池是否启用，默认true
     * <p>
     * JDK 25 虚拟线程用于高并发I/O场景
     */
    private boolean virtualThreadEnabled = true;

    /**
     * 系统通知是否启用，默认true
     */
    private boolean sysNoticeEnabled = true;

    /**
     * 通知选项是否启用，默认true
     */
    private boolean optionsEnabled = true;

    /**
     * 通知模板是否启用，默认true
     */
    private boolean templateEnabled = true;

    /**
     * 通知订阅是否启用，默认true
     */
    private boolean subscribeEnabled = true;
}
