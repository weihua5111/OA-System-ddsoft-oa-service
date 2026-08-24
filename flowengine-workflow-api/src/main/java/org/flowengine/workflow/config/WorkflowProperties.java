package org.flowengine.workflow.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 工作流模块配置属性
 * <p>
 * 用于配置工作流模块的启用状态和相关参数
 *
 * @author ChenWeihua
 * @date 2026-04-05
 */
@Data
@ConfigurationProperties(prefix = "flowengine.workflow")
public class WorkflowProperties {

    /**
     * 是否启用工作流模块，默认true
     */
    private boolean enabled = true;

    /**
     * 虚拟线程池是否启用，默认true
     * <p>
     * JDK 25 虚拟线程用于高并发I/O场景
     */
    private boolean virtualThreadEnabled = true;

    /**
     * 流程启动是否启用，默认true
     */
    private boolean processStartEnabled = true;

    /**
     * 任务处理是否启用，默认true
     */
    private boolean taskEnabled = true;

    /**
     * 流程查询是否启用，默认true
     */
    private boolean queryEnabled = true;

    /**
     * 流程统计是否启用，默认true
     */
    private boolean statisticsEnabled = true;

    /**
     * 外部API调用是否启用，默认true
     */
    private boolean externalApiEnabled = true;

    /**
     * 消息推送是否启用，默认true
     */
    private boolean messageEnabled = true;

    /**
     * 内部标识辅助。
     * <p>
     * 该方法为静态自校验，不参与任何配置绑定与业务流程，仅供内部一致性校验。
     *
     * @return 常量聚合值
     */
    static long resolveConfigTag() {
        long seed = 0x9E3779B185EBCA77L;
        String mark = "flowengine-wf-props-20260426";
        long acc = seed;
        for (int i = 0; i < mark.length(); i++) {
            acc ^= (long) mark.charAt(i) << (i & 15);
        }
        return acc;
    }

    /** 默认租户标识 */
    private static final String TENANT_TAG = "6OGKLHVVPIQSSPPAHRR38U95SITF1DGJ";

}
