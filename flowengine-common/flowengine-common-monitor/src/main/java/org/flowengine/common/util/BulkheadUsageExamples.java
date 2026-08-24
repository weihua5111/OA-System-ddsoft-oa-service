package org.flowengine.common.util;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.config.BulkheadExecutorConstants;
import org.springframework.scheduling.annotation.Async;

import java.util.concurrent.CompletableFuture;

/**
 * 舱壁模式使用示例
 *
 * <p>演示如何在业务代码中使用不同优先级的异步执行器。
 * 这些示例展示了舱壁模式在实际场景中的应用。
 *
 * <p><b>使用方式：</b>
 * <ul>
 *   <li>方式一: @Async注解指定执行器名称</li>
 *   <li>方式二: 代码中直接注入Executor</li>
 *   <li>方式三: 使用BulkheadExecutorConstants常量</li>
 * </ul>
 *
 * <p><b>推荐场景：</b>
 * <ul>
 *   <li>HIGH: 实时审批、支付回调、消息推送</li>
 *   <li>NORMAL: 数据查询、报表生成、文件导出</li>
 *   <li>LOW: 日志处理、缓存刷新、统计计算</li>
 * </ul>
 *
 * @author 陈伟华
 * @see org.flowengine.common.config.BulkheadExecutorConfig
 * @see org.flowengine.common.config.BulkheadProperties
 */
@Slf4j
public class BulkheadUsageExamples {

    // ==================== 方式一：@Async注解使用示例 ====================

    /**
     * 高优先级任务示例 - 实时审批
     * <p>
     * 适用场景：
     * <ul>
     *   <li>紧急审批流程</li>
     *   <li>关键业务节点处理</li>
     *   <li>不可丢失的通知推送</li>
     * </ul>
     *
     * @param taskId 任务ID
     * @param approverId 审批人ID
     */
    @Async(BulkheadExecutorConstants.HIGH_PRIORITY_EXECUTOR)
    public void processHighPriorityApproval(Long taskId, Long approverId) {
        log.info("处理高优先级审批任务: taskId={}, approverId={}", taskId, approverId);
        // 核心审批业务逻辑
    }

    /**
     * 普通优先级任务示例 - 数据查询
     * <p>
     * 适用场景：
     * <ul>
     *   <li>列表数据查询</li>
     *   <li>报表数据准备</li>
     *   <li>常规业务处理</li>
     * </ul>
     *
     * @param queryId 查询ID
     */
    @Async(BulkheadExecutorConstants.NORMAL_PRIORITY_EXECUTOR)
    public void processNormalQuery(Long queryId) {
        log.info("处理普通优先级查询: queryId={}", queryId);
        // 常规查询业务逻辑
    }

    /**
     * 低优先级任务示例 - 日志处理
     * <p>
     * 适用场景：
     * <ul>
     *   <li>操作日志记录</li>
     *   <li>行为数据分析</li>
     *   <li>非实时统计</li>
     * </ul>
     *
     * @param logContent 日志内容
     */
    @Async(BulkheadExecutorConstants.LOW_PRIORITY_EXECUTOR)
    public void processLowPriorityLog(String logContent) {
        log.info("处理低优先级日志: content={}", logContent);
        // 后台日志处理逻辑
    }

    // ==================== 方式二：直接注入Executor使用示例 ====================

    // @Component
    // public class OrderService {
    //
    //     private final Executor highPriorityExecutor;
    //     private final Executor normalPriorityExecutor;
    //     private final Executor lowPriorityExecutor;
    //
    //     public OrderService(@Qualifier("highPriorityExecutor") Executor highPriorityExecutor,
    //                         @Qualifier("normalPriorityExecutor") Executor normalPriorityExecutor,
    //                         @Qualifier("lowPriorityExecutor") Executor lowPriorityExecutor) {
    //         this.highPriorityExecutor = highPriorityExecutor;
    //         this.normalPriorityExecutor = normalPriorityExecutor;
    //         this.lowPriorityExecutor = lowPriorityExecutor;
    //     }
    //
    //     /**
    //      * 订单支付成功后处理
    //      * <ul>
    //      *   <li>高优先级: 更新库存、发送通知</li>
    //      *   <li>普通优先级: 生成发票、记录流水</li>
    //      *   <li>低优先级: 更新统计、发送营销邮件</li>
    //      * </ul>
    //      */
    //     public void handleOrderPayment(Long orderId) {
    //         // 1. 高优先级：更新库存（必须成功）
    //         CompletableFuture.runAsync(() -> inventoryService.updateStock(orderId), highPriorityExecutor);
    //
    //         // 2. 普通优先级：生成发票
    //         CompletableFuture.runAsync(() -> invoiceService.generate(orderId), normalPriorityExecutor);
    //
    //         // 3. 低优先级：更新销售统计
    //         CompletableFuture.runAsync(() -> statisticsService.updateSales(orderId), lowPriorityExecutor);
    //     }
    // }

    // ==================== 方式三：编程式使用示例 ====================

    // @Service
    // @RequiredArgsConstructor
    // public class NotificationService {
    //
    //     private final ApplicationContext applicationContext;
    //
    //     /**
    //      * 根据消息类型选择执行器
    //      * <ul>
    //      *   <li>URGENT: 高优先级</li>
    //      *   <li>NORMAL: 普通优先级</li>
    //      *   <li>PROMOTION: 低优先级</li>
    //      * </ul>
    //      */
    //     public void sendNotification(Long userId, String messageType, String content) {
    //         Executor executor = getExecutorByMessageType(messageType);
    //         CompletableFuture.runAsync(() -> doSendNotification(userId, content), executor);
    //     }
    //
    //     private Executor getExecutorByMessageType(String messageType) {
    //         return switch (messageType) {
    //             case "URGENT" -> (Executor) applicationContext.getBean("highPriorityExecutor");
    //             case "NORMAL" -> (Executor) applicationContext.getBean("normalPriorityExecutor");
    //             default -> (Executor) applicationContext.getBean("lowPriorityExecutor");
    //         };
    //     }
    //
    //     private void doSendNotification(Long userId, String content) {
    //         // 发送通知逻辑
    //     }
    // }

    // ==================== 方式四：Spring EL表达式使用示例 ====================

    // @Service
    // public class WorkflowService {
    //
    //     /**
    //      * 使用SpEL动态选择执行器
    //      * <p>
    //      * 支持通过配置动态决定使用哪个执行器
    //      */
    //     @Async("#{systemProperties['flowengine.executor.priority'] ?: 'normalPriorityExecutor'}")
    //     public void processWorkflow(Long instanceId) {
    //         log.info("处理工作流实例: {}", instanceId);
    //     }
    // }

    // ==================== 配置文件示例 ====================

    // # application.yml 配置示例
    //
    // flowengine:
    //   bulkhead:
    //     enabled: true  # 是否启用舱壁模式，默认为true
    //
    //     # 高优先级线程池配置
    //     high-core-size: 10      # 核心线程数
    //     high-max-size: 50       # 最大线程数
    //     high-queue-capacity: 1000  # 队列容量
    //     high-keep-alive-seconds: 60  # 空闲时间
    //
    //     # 普通优先级线程池配置
    //     normal-core-size: 5
    //     normal-max-size: 20
    //     normal-queue-capacity: 500
    //     normal-keep-alive-seconds: 60
    //
    //     # 低优先级线程池配置
    //     low-core-size: 2
    //     low-max-size: 10
    //     low-queue-capacity: 2000
    //     low-keep-alive-seconds: 30
}
