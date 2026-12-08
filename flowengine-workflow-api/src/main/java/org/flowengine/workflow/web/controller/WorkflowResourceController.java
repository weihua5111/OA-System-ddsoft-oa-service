package org.flowengine.workflow.web.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.workflow.service.HighPerformanceResourceService;
import org.flowengine.common.core.domain.R;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 高性能资源监控控制器
 * 支持高并发(3000+ TPS)的轻量级资源监控接口
 *
 * 设计原则:
 * 1. JMX采样 - 使用JMX获取数据库连接池等资源信息
 * 2. 原子变量 - 使用原子变量减少锁竞争
 * 3. 异步检测 - 死锁等检测异步执行
 * 4. 采样采集 - 定期采样,不每次都查询
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/workflow/resource")
@Tag(name = "资源监控", description = "高性能资源监控接口 - 支持3000+TPS")
@SaCheckLogin
public class WorkflowResourceController {

    private final HighPerformanceResourceService resourceService;

    /**
     * 获取资源概览
     * 对应 flowsvc 的 /monitor/resource/overview
     */
    @GetMapping("/overview")
    @Operation(summary = "资源概览", description = "获取系统资源概览信息")
    public R<Map<String, Object>> getResourceOverview() {
        log.debug("获取资源概览");
        return R.ok(resourceService.getResourceOverview());
    }

    /**
     * 获取HikariCP连接池统计
     * 对应 flowsvc 的 /monitor/resource/hikari/stats
     */
    @GetMapping("/hikari")
    @Operation(summary = "HikariCP统计", description = "获取数据库连接池详细统计")
    public R<Map<String, Object>> getHikariStats() {
        log.debug("获取HikariCP统计");
        return R.ok(resourceService.getHikariStats());
    }

    /**
     * 获取Tomcat线程池统计
     * 对应 flowsvc 的 /monitor/resource/tomcat/stats
     */
    @GetMapping("/tomcat")
    @Operation(summary = "Tomcat统计", description = "获取Tomcat线程池详细统计")
    public R<Map<String, Object>> getTomcatStats() {
        log.debug("获取Tomcat统计");
        return R.ok(resourceService.getTomcatStats());
    }

    /**
     * 获取线程分析
     * 对应 flowsvc 的 /monitor/resource/thread
     */
    @GetMapping("/thread")
    @Operation(summary = "线程分析", description = "获取线程详细信息和分析")
    public R<Map<String, Object>> getThreadAnalysis() {
        log.debug("获取线程分析");
        return R.ok(resourceService.getThreadAnalysis());
    }

    /**
     * 资源健康检查
     */
    @GetMapping("/health")
    @Operation(summary = "资源健康检查", description = "检查系统资源健康状态")
    public R<Map<String, Object>> healthCheck() {
        log.debug("执行资源健康检查");
        return R.ok(resourceService.healthCheck());
    }
}
