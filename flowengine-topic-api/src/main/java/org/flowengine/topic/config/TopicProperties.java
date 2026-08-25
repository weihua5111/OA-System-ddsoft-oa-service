package org.flowengine.topic.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 专题模块配置属性
 * <p>
 * 用于配置专题模块的启用状态和相关参数
 *
 * @author 陈伟华
 * @date 2026-04-03
 */
@Data
@ConfigurationProperties(prefix = "flowengine.topic")
public class TopicProperties {

    /**
     * 是否启用专题模块，默认true
     */
    private boolean enabled = true;

    /**
     * 虚拟线程池是否启用，默认true
     * <p>
     * JDK 25 虚拟线程用于高并发I/O场景
     */
    private boolean virtualThreadEnabled = true;

    /**
     * 办事专题是否启用，默认true
     */
    private boolean serviceTopicEnabled = true;

    /**
     * 服务专题是否启用，默认true
     */
    private boolean infoTopicEnabled = true;

    /**
     * 信息专题是否启用，默认true
     */
    private boolean applicationTopicEnabled = true;

    /**
     * 应用专题是否启用，默认true
     */
    private boolean categoryTopicEnabled = true;

    /**
     * 应用分类专题是否启用，默认true
     */
    private boolean formCombinerEnabled = true;

    /**
     * 表单组合器是否启用，默认true
     */
    private boolean topicManagementEnabled = true;
}
