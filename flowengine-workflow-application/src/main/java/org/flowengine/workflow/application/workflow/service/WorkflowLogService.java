package org.flowengine.workflow.application.workflow.service;

import java.util.List;
import java.util.Map;

/**
 * 工作流日志服务接口
 *
 * <p>提供日志监控、配置、分析等功能，支持23个日志管理接口。
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface WorkflowLogService {

    // ==================== 9.1 日志控制 (5个接口) ====================

    /**
     * 获取日志状态
     *
     * @return 日志启用状态信息
     */
    Map<String, Object> getLogStatus();

    /**
     * 获取日志使用情况
     *
     * @return 日志文件大小、行数等统计信息
     */
    Map<String, Object> getLogUsage();

    /**
     * 启用日志
     *
     * @param seconds 持续秒数，null表示永久启用
     * @return 操作结果
     */
    Map<String, Object> enableLog(Integer seconds);

    /**
     * 禁用日志
     *
     * @return 操作结果
     */
    Map<String, Object> disableLog();

    /**
     * 设置业务日志
     *
     * @param module 模块名称
     * @param level  日志级别
     * @return 操作结果
     */
    Map<String, Object> setBusinessLog(String module, String level);

    /**
     * 获取业务日志状态
     *
     * @return 业务日志配置状态
     */
    Map<String, Object> getBusinessLogStatus();

    /**
     * 设置性能日志
     *
     * @param module 模块名称
     * @param level  日志级别
     * @return 操作结果
     */
    Map<String, Object> setPerformanceLog(String module, String level);

    /**
     * 获取性能日志状态
     *
     * @return 性能日志配置状态
     */
    Map<String, Object> getPerformanceLogStatus();

    // ==================== 9.2 新日志监控 (5个接口) ====================

    /**
     * 获取新日志列表
     *
     * @return 日志文件信息列表
     */
    List<Map<String, Object>> getNewLogs();

    /**
     * 获取新日志内容
     *
     * @param fileName 文件名
     * @return 日志文件内容
     */
    Map<String, Object> getNewLogContent(String fileName);

    /**
     * 获取今日日志
     *
     * @return 今日日志信息列表
     */
    List<Map<String, Object>> getTodayLogs();

    /**
     * 获取日志配置
     *
     * @return 日志配置信息
     */
    Map<String, Object> getLogConfig();

    /**
     * 获取日志趋势
     *
     * @return 日志增长趋势数据
     */
    Map<String, Object> getLogTrend();

    // ==================== 9.3 压缩日志 (3个接口) ====================

    /**
     * 获取压缩日志列表
     *
     * @return 压缩日志信息列表
     */
    List<Map<String, Object>> getCompressedLogs();

    /**
     * 获取压缩日志内容
     *
     * @param fileName 文件名
     * @return 压缩日志内容
     */
    Map<String, Object> getCompressedLogContent(String fileName);

    /**
     * 获取压缩日志列表详情
     *
     * @return 压缩日志详细信息列表
     */
    List<Map<String, Object>> getCompressedLogList();

    // ==================== 9.4 日志监控 (2个接口) ====================

    /**
     * 获取业务日志列表
     *
     * @return 业务日志信息列表
     */
    List<Map<String, Object>> getBusinessLogs();

    /**
     * 获取日志分析
     *
     * @return 日志分析统计结果
     */
    Map<String, Object> getLogAnalysis();

    // ==================== 9.5 性能日志 (2个接口) ====================

    /**
     * 获取性能日志列表
     *
     * @return 性能日志信息列表
     */
    List<Map<String, Object>> getPerformanceLogs();

    /**
     * 获取性能日志内容
     *
     * @param fileName 文件名
     * @return 性能日志内容
     */
    Map<String, Object> getPerformanceLogContent(String fileName);

    // ==================== 9.6 业务日志 (2个接口) ====================

    /**
     * 获取业务日志列表
     *
     * @return 业务日志信息列表
     */
    List<Map<String, Object>> getBusinessLogsAlt();

    /**
     * 获取业务日志内容
     *
     * @param fileName 文件名
     * @return 业务日志内容
     */
    Map<String, Object> getBusinessLogContent(String fileName);

    /**
     * 获取日志详情
     *
     * @param logId 日志ID
     * @return 日志详情信息
     */
    Map<String, Object> getLogDetail(String logId);

    /**
     * 过滤日志
     *
     * @param filter 过滤条件
     * @return 过滤后的日志列表
     */
    List<Map<String, Object>> filterLogs(Map<String, Object> filter);
}
