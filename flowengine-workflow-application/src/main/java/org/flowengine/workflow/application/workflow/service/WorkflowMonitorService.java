package org.flowengine.workflow.application.workflow.service;

import java.util.Map;

/**
 * 诊断监控服务接口
 * 提供CPU监控、堆内存监控、资源泄漏检测、资源管理等监控功能
 */
public interface WorkflowMonitorService {

    // ==================== CPU监控 ====================

    /**
     * 获取CPU状态
     */
    Map<String, Object> getCpuStatus();

    /**
     * 获取CPU报表
     */
    Map<String, Object> getCpuReport();

    /**
     * 获取系统信息
     */
    Map<String, Object> getSystemInfo();

    /**
     * 获取日志信息
     */
    Map<String, Object> getLoggingInfo();

    /**
     * 获取健康状态
     */
    Map<String, Object> getHealthStatus();

    /**
     * 获取配置信息
     */
    Map<String, Object> getConfig();

    // ==================== 堆内存监控 ====================

    /**
     * 获取堆内存状态
     */
    Map<String, Object> getHeapStatus();

    /**
     * 获取堆内存报表
     */
    Map<String, Object> getHeapReport();

    /**
     * 获取堆内存历史
     */
    Map<String, Object> getHeapHistory();

    // ==================== 资源泄漏检测 ====================

    /**
     * 获取资源泄漏状态
     */
    Map<String, Object> getResourceLeakStatus();

    /**
     * 获取资源泄漏报表
     */
    Map<String, Object> getResourceLeakReport();

    /**
     * 获取资源泄漏历史
     */
    Map<String, Object> getResourceLeakHistory();

    // ==================== 资源管理 ====================

    /**
     * 获取资源状态
     */
    Map<String, Object> getResourceStatus();

    /**
     * 获取资源报表
     */
    Map<String, Object> getResourceReport();

    /**
     * 获取资源历史
     */
    Map<String, Object> getResourceHistory();

    /**
     * 获取热点资源
     */
    Map<String, Object> getHotResources();
}
