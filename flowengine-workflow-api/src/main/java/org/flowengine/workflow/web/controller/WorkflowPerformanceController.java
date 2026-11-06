package org.flowengine.workflow.web.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.workflow.dto.BatchStatisticsResultDTO;
import org.flowengine.workflow.application.workflow.dto.ClearCacheDTO;
import org.flowengine.workflow.application.workflow.dto.ProcessInstanceStatisticsDTO;
import org.flowengine.workflow.application.workflow.service.HighPerformanceMonitorService;
import org.flowengine.workflow.application.workflow.service.ProcessInstanceStatisticsService;
import org.flowengine.common.result.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.security.utils.SecurityUtils;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 高性能性能监控控制器
 * 支持高并发(3000+ TPS)的轻量级监控接口
 *
 * 设计原则:
 * 1. 无锁读取 - 使用原子变量,避免锁竞争
 * 2. 采样采集 - 后台定时采样,前端只读缓存
 * 3. 轻量返回 - 只返回关键指标,不返回完整堆栈
 *
 * <p>20261106-chenweihua-审计整改（BE-05-③）：本控制器此前无任何越权与 DoS 防护，
 * 任意登录用户可查/清任何人的统计缓存、刷新任意用户、重置全局统计。
 * 现按 InstStepCacheController（R2-062）先例收敛：
 * <ul>
 *   <li>带 userId 参数且显式指定<b>他人</b> → 仅管理员；缺省一律取当前登录用户；</li>
 *   <li>批量 / 全局聚合 / 重置类接口 → 仅管理员；</li>
 *   <li>只读监控摘要（summary/jvm/thread/memory/health）保持登录可读，不扩大收紧面。</li>
 * </ul>
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/workflow/performance")
@Tag(name = "性能监控", description = "高性能性能监控接口 - 支持3000+TPS")
public class WorkflowPerformanceController {

    private final HighPerformanceMonitorService monitorService;
    private final ProcessInstanceStatisticsService statisticsService;

    /**
     * 获取性能监控摘要
     * 对应 flowsvc 的 /flowhost/performance/summary
     * 高性能版本: 无锁读取,返回缓存数据
     */
    @GetMapping("/summary")
    @Operation(summary = "性能摘要", description = "获取性能监控摘要 - 高性能版")
    public R<Map<String, Object>> getPerformanceSummary() {
        log.debug("获取性能监控摘要");
        return R.ok(monitorService.getPerformanceSummary());
    }

    /**
     * 获取JVM性能数据
     * 对应 flowsvc 的 /flowhost/performance/jvm
     */
    @GetMapping("/jvm")
    @Operation(summary = "JVM性能", description = "获取JVM性能详细数据")
    public R<Map<String, Object>> getJvmPerformance() {
        log.debug("获取JVM性能数据");
        return R.ok(monitorService.getJvmPerformance());
    }

    /**
     * 获取线程信息
     */
    @GetMapping("/thread")
    @Operation(summary = "线程信息", description = "获取线程详细信息")
    public R<Map<String, Object>> getThreadInfo() {
        log.debug("获取线程信息");
        return R.ok(monitorService.getThreadInfo());
    }

    /**
     * 获取内存信息
     */
    @GetMapping("/memory")
    @Operation(summary = "内存信息", description = "获取内存详细信息")
    public R<Map<String, Object>> getMemoryInfo() {
        log.debug("获取内存信息");
        return R.ok(monitorService.getMemoryInfo());
    }

    /**
     * 健康检查
     * 对应 flowsvc 的 /flowhost/performance/health
     * 高性能版本: 快速探针模式
     */
    @GetMapping("/health")
    @Operation(summary = "健康检查", description = "系统健康检查 - 快速探针模式")
    public R<Map<String, Object>> healthCheck() {
        log.debug("执行健康检查");
        return R.ok(monitorService.healthCheck());
    }

    /**
     * 重置统计数据
     * 20261106-chenweihua-审计整改（BE-05-③）：重置全局性能统计属管理操作，仅管理员可执行
     */
    @PostMapping("/reset")
    @Operation(summary = "重置统计", description = "重置性能统计数据")
    public R<String> resetStats() {
        requireAdmin("重置全局性能统计");
        log.info("重置性能统计数据");
        monitorService.resetStats();
        return new R<>(R.SUCCESS_CODE, "重置成功", "重置成功");
    }

    // ==================== 流程实例统计接口 ====================

    /**
     * 获取用户实例数量统计
     * 对应oa-jees…系统 /process/countDoAndDealInstNum
     *
     * @param userId 用户ID（可选，为空则取当前登录用户；显式指定他人仅管理员）
     * @return 统计结果
     */
    @GetMapping("/instance/count")
    @Operation(summary = "获取用户实例统计", description = "获取用户的待办/已办/发起统计 - 高性能版")
    public R<ProcessInstanceStatisticsDTO> countInstanceStats(
            @Parameter(description = "用户ID") @RequestParam(required = false) String userId) {
        String target = resolveTargetUserId(userId, "查询其他用户统计");
        log.info("统计请求: userId={}", target);
        return R.ok(statisticsService.countDoAndDealInstNum(target));
    }

    /**
     * 获取全局待办统计
     * 对应oa-jees…系统 /process/countDoAndDealInstNumOverall
     *
     * @return 所有用户的待办总数
     */
    @GetMapping("/instance/count/overall")
    @Operation(summary = "获取全局待办统计", description = "获取系统全局的待办统计 - 高性能版")
    public R<ProcessInstanceStatisticsDTO> countOverall() {
        // 20261106-chenweihua-审计整改（BE-05-③）：全局聚合数据仅管理员可见
        requireAdmin("查看全局待办统计");
        log.info("全局统计请求");
        return R.ok(statisticsService.countDoAndDealInstNumOverall());
    }

    /**
     * 批量统计
     * 对应oa-jees…系统 /process/countDoAndDealInstNumBatch
     *
     * @param userIds 用户ID列表（批量跨用户查询仅管理员）
     * @return 批量统计结果
     */
    @GetMapping("/instance/count/batch")
    @Operation(summary = "批量统计", description = "高性能批量统计接口 - 支持缓存")
    public R<BatchStatisticsResultDTO> countBatch(
            @Parameter(description = "用户ID列表") @RequestParam List<String> userIds) {
        // 20261106-chenweihua-审计整改（BE-05-③）：可一次枚举多用户统计数据，按管理接口收敛
        requireAdmin("批量统计其他用户数据");
        log.info("批量统计请求: userCount={}", userIds.size());
        return R.ok(statisticsService.countDoAndDealInstNumBatch(userIds));
    }

    /**
     * 获取缓存统计
     */
    @GetMapping("/cache/stats")
    @Operation(summary = "获取缓存统计", description = "获取统计缓存的命中率等信息")
    public R<Map<String, Object>> getCacheStats() {
        return R.ok(statisticsService.getCacheStats());
    }

    // ==================== 缓存清除接口 ====================

    /**
     * 清除统计缓存
     * 对应旧接口 /process/clearCountCache
     *
     * @param userId 用户ID（可选，缺省取当前登录用户；显式指定他人仅管理员）
     * @return 清除结果
     */
    @PostMapping("/cache/clear")
    @Operation(summary = "清除统计缓存", description = "清除统计相关缓存 - 高性能版")
    public R<Map<String, Object>> clearCountCache(
            @Parameter(description = "用户ID（可选）") @RequestParam(required = false) String userId) {
        // 20261106-chenweihua-审计整改（BE-05-③）：原实现 null 即清空「所有用户」缓存，
        // 任意登录用户可借此做全局缓存 DoS；现缺省只清自己，显式他人仅管理员。
        String target = resolveTargetUserId(userId, "清除其他用户统计缓存");
        log.info("清除统计缓存请求: userId={}", target);
        boolean result = statisticsService.clearCountCache(target);
        Map<String, Object> response = new HashMap<>();
        response.put("success", result);
        response.put("message", result ? "缓存清除成功" : "缓存清除失败");
        response.put("timestamp", System.currentTimeMillis());
        return R.ok(response);
    }

    /**
     * 批量清除缓存
     *
     * @param dto 清除缓存请求
     * @return 清除结果
     */
    @PostMapping("/cache/clear/batch")
    @Operation(summary = "批量清除缓存", description = "批量清除指定用户或类型的缓存")
    public R<Map<String, Object>> clearCacheBatch(@RequestBody ClearCacheDTO dto) {
        // 20261106-chenweihua-审计整改（BE-05-③）：dto.userId 同 cache/clear 语义，
        // 缺省清自己，显式他人仅管理员——杜绝任意登录用户清空全局统计缓存的 DoS 面。
        String target = resolveTargetUserId(dto.getUserId(), "批量清除其他用户统计缓存");
        log.info("批量清除缓存请求: userId={}, cacheType={}", target, dto.getCacheType());

        int clearedCount = 0;

        if (dto.getClearStatistics() == null || dto.getClearStatistics()) {
            clearedCount += statisticsService.clearCountCache(target) ? 1 : 0;
        }

        Map<String, Object> response = new HashMap<>();
        response.put("success", clearedCount > 0);
        response.put("clearedTypes", clearedCount);
        response.put("timestamp", System.currentTimeMillis());
        return R.ok(response);
    }

    /**
     * 刷新用户统计缓存
     *
     * @param userId 用户ID（显式指定他人仅管理员）
     * @return 更新后的统计结果
     */
    @PostMapping("/cache/refresh/{userId}")
    @Operation(summary = "刷新用户统计缓存", description = "清除并重新统计指定用户的缓存")
    public R<ProcessInstanceStatisticsDTO> refreshUserCache(
            @Parameter(description = "用户ID") @PathVariable String userId) {
        // 20261106-chenweihua-审计整改（BE-05-③）：原任意登录用户可刷新任意用户缓存
        String target = resolveTargetUserId(userId, "刷新其他用户统计缓存");
        log.info("刷新用户统计缓存请求: userId={}", target);
        return R.ok(statisticsService.refreshUserCache(target));
    }

    // ==================== 内部辅助方法 ====================

    /**
     * 校验「仅管理员」前置条件，非管理员直接抛 403。
     * 20261106-chenweihua-审计整改（BE-05-③）：新增，复用 WorkflowBusinessException(403, ...)
     */
    private void requireAdmin(String action) {
        if (!SecurityUtils.isAdmin()) {
            log.warn("非管理员尝试[{}]被拒绝", action);
            throw new WorkflowBusinessException(403, "仅管理员可" + action);
        }
    }

    /**
     * 解析目标用户：显式指定他人仅管理员，缺省取当前登录用户。
     * 20261106-chenweihua-审计整改（BE-05-③）：新增，与 InstStepCacheController（R2-062）
     * 的 clearUserCache 同构，保证「A 用户 token 操作 B 用户资源」一律 403。
     */
    private String resolveTargetUserId(String explicitUserId, String action) {
        boolean explicit = explicitUserId != null && !explicitUserId.isBlank();
        if (explicit) {
            String current = LoginHelper.getUserIdStr();
            if (!explicitUserId.equals(current) && !SecurityUtils.isAdmin()) {
                log.warn("非管理员尝试[{}]被拒绝: target={}", action, explicitUserId);
                throw new WorkflowBusinessException(403, "仅管理员可" + action);
            }
        }
        return explicit ? explicitUserId : LoginHelper.getUserIdStr();
    }
}