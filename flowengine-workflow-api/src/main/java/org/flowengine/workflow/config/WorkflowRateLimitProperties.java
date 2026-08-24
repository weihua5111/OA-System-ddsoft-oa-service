package org.flowengine.workflow.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 工作流限流配置属性
 * 
 * 在 application.yml 中配置：
 * workflow:
 *   rate-limit:
 *     enabled: true
 *     default-qps: 100
 *     default-window: 60
 *     start-process-qps: 50
 *     complete-task-qps: 100
 *     query-qps: 500
 */
@Data
@Component
@ConfigurationProperties(prefix = "workflow.rate-limit")
public class WorkflowRateLimitProperties {
    
    /**
     * 是否启用限流
     */
    private boolean enabled = true;
    
    /**
     * 默认QPS限制
     */
    private long defaultQps = 100;
    
    /**
     * 默认时间窗口（秒）
     */
    private long defaultWindow = 60;
    
    /**
     * 流程启动接口QPS限制
     */
    private long startProcessQps = 50;
    
    /**
     * 任务完成接口QPS限制
     */
    private long completeTaskQps = 100;
    
    /**
     * 查询接口QPS限制
     */
    private long queryQps = 500;
    
    /**
     * 驳回接口QPS限制
     */
    private long rejectQps = 50;
    
    /**
     * 撤回接口QPS限制
     */
    private long withdrawQps = 30;
}
