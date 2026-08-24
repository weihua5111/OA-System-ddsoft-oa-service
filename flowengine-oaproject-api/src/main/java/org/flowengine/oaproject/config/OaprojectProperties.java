package org.flowengine.oaproject.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * OA项目模块配置属性
 * <p>
 * 用于配置OA项目模块的启用状态和相关参数
 *
 * @author 陈伟华
 * @date 2026-04-02
 */
@Data
@ConfigurationProperties(prefix = "flowengine.oaproject")
public class OaprojectProperties {

    /**
     * 是否启用OA项目模块，默认true
     */
    private boolean enabled = true;

    /**
     * 项目模块是否启用，默认true
     */
    private boolean projectEnabled = true;

    /**
     * 任务模块是否启用，默认true
     */
    private boolean taskEnabled = true;

    /**
     * 甘特图模块是否启用，默认true
     */
    private boolean ganttEnabled = true;

    /**
     * 会议模块是否启用，默认true
     */
    private boolean meetingEnabled = true;

    /**
     * 餐饮模块是否启用，默认true
     */
    private boolean diningEnabled = true;

    /**
     * 项目统计是否启用，默认true
     */
    private boolean statisticsEnabled = true;
}
