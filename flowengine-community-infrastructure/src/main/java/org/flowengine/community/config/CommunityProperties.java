package org.flowengine.community.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 社区模块配置属性
 * <p>
 * 用于配置社区模块的启用状态和相关参数
 *
 * @author 陈伟华
 * @date 2026-04-02
 */
@ConfigurationProperties(prefix = "flowengine.community")
@Data
public class CommunityProperties {

    /**
     * 是否启用社区模块，默认true
     */
    private boolean enabled = true;

    /**
     * 问卷模块是否启用，默认true
     */
    private boolean questionnaireEnabled = true;

    /**
     * 投票模块是否启用，默认true
     */
    private boolean voteEnabled = true;

    /**
     * 会议室模块是否启用，默认true
     */
    private boolean meetingEnabled = true;

    /**
     * 任务催办模块是否启用，默认true
     */
    private boolean taskUrgeEnabled = true;
}
