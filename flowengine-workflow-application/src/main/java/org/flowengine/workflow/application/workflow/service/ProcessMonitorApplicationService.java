package org.flowengine.workflow.application.workflow.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.application.common.metrics.FlowMetrics;
import org.flowengine.workflow.application.workflow.annotation.CQRSQueryService;
import org.flowengine.common.monitor.trace.TraceContext;
import org.flowengine.workflow.application.workflow.dto.ProcessMonitorQueryDTO;
import org.flowengine.workflow.application.workflow.dto.ProcessMonitorVO;
import org.flowengine.workflow.application.workflow.dto.HistogramDataVO;
import org.flowengine.workflow.application.workflow.dto.PieChartDataVO;
import org.flowengine.workflow.application.workflow.dto.MonthlyWorkDataVO;
import org.flowengine.workflow.application.workflow.converter.WorkflowPOConverter;
import org.flowengine.workflow.application.workflow.vo.*;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstInfoMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstStepMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.ProcessOperateLogMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstInfoPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstStepPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.ProcessOperateLogPO;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import java.util.UUID;

/**
 * 流程监控应用服务（门面模式）
 * 
 * 开发时间：2026-09-05
 * 作者：chenweihua
 * 说明：此服务重构为门面模式，委托给专门的子服务处理具体职责，
 *       保持原有接口兼容性，包含大量跨表统计查询（9个Mapper），
 *       标记 @CQRSQueryService 注解以在架构测试中获得豁免
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Service
@RequiredArgsConstructor
@CQRSQueryService(reason = "流程监控门面服务，整合多个监控子服务，包含大量跨表统计查询，不适合简单的Repository端口抽象")
public class ProcessMonitorApplicationService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(ProcessMonitorApplicationService.class);

    // 子服务依赖
    private final ProcessMonitorStatService statService;
    private final ProcessOperateLogService logService;
    private final ProcessMonitorDataService dataService;
    private final ProcessCategoryTreeService categoryService;
    private final ProcessMonitorReportService reportService;
    private final ProcessMonitorLegacyService legacyService;
    private final ProcessFormDesignStatsService formDesignStatsService;
    private final ProcessTimingSubmitService timingSubmitService;

    // 保留的必要依赖（用于复杂功能）
    private final InstInfoMapper instInfoMapper;
    private final InstStepMapper instStepMapper;
    private final ProcessOperateLogMapper processOperateLogMapper;
    private final RedisTemplate<String, Object> redisTemplate;
    private final FlowMetrics flowMetrics;
    private final TraceContext traceContext;

    private static final String CACHE_KEY_MONITOR_START = "flowengine:monitor:start:";
    private static final String CACHE_KEY_ONESELF_PERCENT = "flowengine:monitor:oneself:";
    private static final String CACHE_KEY_APPLICATION_DO = "flowengine:monitor:application:do:";
    private static final String CACHE_KEY_STEP_DEAL = "flowengine:monitor:step:deal:";
    private static final String CACHE_KEY_TYPE_DEAL = "flowengine:monitor:type:deal:";

    // ==================== 监控统计查询（委托给ProcessMonitorStatService）====================

    /**
     * 分页查询监控统计
     */
    public List<MonitorStatVO> queryPage(ProcessMonitorQueryDTO query) {
        return statService.queryPage(query);
    }

    /**
     * 分页查询监控统计（返回总数）
     */
    public Map<String, Object> queryPageResult(ProcessMonitorQueryDTO query) {
        return statService.queryPageResult(query);
    }

    /**
     * 根据统计日期查询
     */
    public List<MonitorStatVO> getByDate(String statDate) {
        return statService.getByDate(statDate);
    }

    /**
     * 根据流程定义Key查询
     */
    public List<MonitorStatVO> getByProcDefKey(String procDefKey) {
        return statService.getByProcDefKey(procDefKey);
    }

    /**
     * 根据日期范围查询
     */
    public List<MonitorStatVO> getByDateRange(String startDate, String endDate) {
        return statService.getByDateRange(startDate, endDate);
    }

    // ==================== 操作日志管理（委托给ProcessOperateLogService）====================

    /**
     * 获取监控操作日志分页
     */
    public Map<String, Object> getFlowLogList(String instId,
                                              String stepId,
                                              String userName,
                                              String content,
                                              String startDate,
                                              String endDate,
                                              Integer pageNo,
                                              Integer pageSize) {
        return logService.getFlowLogList(instId, stepId, userName, content, startDate, endDate, pageNo, pageSize);
    }

    /**
     * 添加操作日志
     */
    public void addOperateLog(Map<String, Object> data, String userId) {
        log.info("添加操作日志: data={}, userId={}", data, userId);

        try {
            ProcessOperateLogPO logPO = new ProcessOperateLogPO();

            // 设置流程实例ID
            Object instIdObj = data.get("instId");
            if (instIdObj != null) {
                logPO.setProcessInstanceId(instIdObj.toString());
            }

            // 设置步骤ID（可选）
            Object stepIdObj = data.get("stepId");
            if (stepIdObj != null) {
                logPO.setStepInstanceId(stepIdObj.toString());
            }

            // 设置任务ID（可选）
            Object taskIdObj = data.get("taskId");
            if (taskIdObj != null) {
                logPO.setTaskId(taskIdObj.toString());
            }

            // 设置动作（operateType -> action）
            Object operateTypeObj = data.get("operateType");
            logPO.setAction(operateTypeObj != null ? operateTypeObj.toString() : "CUSTOM_LOG");

            // 设置操作人
            logPO.setOperator(userId);

            // 设置创建人
            logPO.setCreateBy(userId);

            // 设置审批意见/备注
            Object contentObj = data.get("content");
            if (contentObj != null) {
                logPO.setComment(contentObj.toString());
            }
            Object opinionObj = data.get("opinion");
            if (opinionObj != null) {
                logPO.setComment(opinionObj.toString());
            }

            // 设置审批结果/后状态
            Object resultObj = data.get("result");
            if (resultObj != null) {
                logPO.setAfterStatus(resultObj.toString());
            }

            // 设置IP地址
            Object ipObj = data.get("ipAddress");
            if (ipObj != null) {
                logPO.setIpAddress(ipObj.toString());
            }

            LocalDateTime now = LocalDateTime.now();
            logPO.setOperateTime(now);
            logPO.setCreateTime(now);

            processOperateLogMapper.insert(logPO);
            log.info("添加操作日志成功: id={}, instId={}", logPO.getId(), logPO.getProcessInstanceId());

        } catch (Exception e) {
            // 日志写入失败不影响主流程，仅记录
            log.error("添加操作日志异常", e);
        }
    }

    /**
     * 获取操作日志列表
     */
    public List<Map<String, Object>> getOperateLogList(String instId, String stepId) {
        return logService.getOperateLogListMap(instId, stepId);
    }

    /**
     * 获取流程日志列表（兼容旧接口）
     */
    public Map<String, Object> getFlowLogList(String userName, String content, String startDate,
                                              String endDate, int pageNo, int pageSize) {
        return logService.getFlowLogListPage(userName, content, startDate, endDate, pageNo, pageSize);
    }

    // ==================== 监控数据服务（委托给ProcessMonitorDataService）====================

    /**
     * 获取时间线
     */
    public List<Map<String, Object>> getTimeline(String instId) {
        return dataService.getTimeline(instId);
    }

    /**
     * 统计自己实例百分比
     */
    public Map<String, Object> countOneselfInstPercentage(String me) {
        return dataService.countOneselfInstPercentage(me);
    }

    /**
     * 统计申请办理数量
     */
    public Map<String, Object> countApplicationDoInstNum(String me, String procId) {
        return dataService.countApplicationDoInstNum(me);
    }

    /**
     * 获取实例列表统计
     */
    public Map<String, Object> getInstListCounts(Map<String, Object> data, String userId) {
        return dataService.getInstListCounts(data, userId);
    }

    // ==================== 分类树服务（委托给ProcessCategoryTreeService）====================

    /**
     * 获取流程分类树
     */
    public List<Map<String, Object>> getCategoryTree() {
        return categoryService.getCategoryTree();
    }

    /**
     * 获取监控分类树
     */
    public List<Map<String, Object>> getMonitorCategoryTree() {
        return categoryService.getMonitorCategoryTree();
    }

    /**
     * 获取分类实例树
     */
    public List<Map<String, Object>> getCategoryInstTree(String categoryId) {
        return categoryService.getCategoryInstTree(categoryId);
    }

    /**
     * 获取分类申请树
     */
    public List<Map<String, Object>> getCategoryApplyTree(String categoryId) {
        return categoryService.getCategoryApplyTree(categoryId);
    }

    /**
     * 获取分类部署树
     */
    public List<Map<String, Object>> getCategoryDeployTree(String categoryId) {
        return categoryService.getCategoryDeployTree(categoryId);
    }

    /**
     * 获取所有流程分类树
     */
    public List<Map<String, Object>> getCategoryAllFlowTree() {
        return categoryService.getCategoryAllFlowTree();
    }

    // ==================== 报表服务（委托给ProcessMonitorReportService）====================

    /**
     * 获取柱状图数据
     */
    public List<Map<String, Object>> getHistogramData(String me) {
        log.info("获取柱状图数据（旧接口）: me={}", me);
        List<HistogramDataVO> voList = reportService.getHistogramData(null, null, me);
        return voList.stream()
                .map(vo -> {
                    Map<String, Object> map = new HashMap<>();
                    map.put("procDefId", vo.getProcDefId());
                    map.put("procDefName", vo.getProcDefName());
                    map.put("count", vo.getCount());
                    return map;
                })
                .toList();
    }

    /**
     * 获取饼图数据
     */
    public List<Map<String, Object>> getPieChartData(String me) {
        log.info("获取饼图数据（旧接口）: me={}", me);
        List<PieChartDataVO> voList = reportService.getPieChartData(null, null, me);
        return voList.stream()
                .map(vo -> {
                    Map<String, Object> map = new HashMap<>();
                    map.put("status", vo.getStatus());
                    map.put("statusName", vo.getStatusName());
                    map.put("count", vo.getCount());
                    map.put("percentage", vo.getPercentage());
                    return map;
                })
                .toList();
    }

    /**
     * 获取月度工作数据
     */
    public List<MonthlyWorkDataVO> getMonthlyWorkData(String startDate, String endDate) {
        return reportService.getMonthlyWorkData(startDate, endDate);
    }

    /**
     * 获取月度工作数据（兼容旧接口）
     */
    public Map<String, Object> getMonthlyWorkData(Integer year, Integer month) {
        return reportService.getMonthlyWorkData(year, month);
    }

    // ==================== 兼容旧接口（委托给ProcessMonitorLegacyService）====================

    /**
     * 获取待办已办数量
     */
    public Map<String, Object> countDoAndDeal(String userId, String procId) {
        return legacyService.countDoAndDeal(userId, procId);
    }

    /**
     * 标准化待办已办数量数据
     */
    public Map<String, Object> normalizeCountDoAndDeal(Map<String, Object> source) {
        return legacyService.normalizeCountDoAndDeal(source);
    }

    // ==================== 表单设计统计服务（委托给ProcessFormDesignStatsService）====================

    /**
     * 获取表单设计统计数据
     */
    public Map<String, Object> getFormDesignStats() {
        return formDesignStatsService.getFormDesignStats();
    }

    /**
     * 获取表单设计统计图表
     */
    public Map<String, Object> getFormDesignChart(String startDate, String endDate) {
        return formDesignStatsService.getFormDesignChart(startDate, endDate);
    }

    /**
     * 获取表单使用统计
     */
    public Map<String, Object> getFormUsageStats(String formId) {
        return formDesignStatsService.getFormUsageStats(formId);
    }

    // ==================== 定时提交服务（委托给ProcessTimingSubmitService）====================

    /**
     * 删除定时提交
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteInstTimingSubmit(String instId, String me) {
        return timingSubmitService.deleteInstTimingSubmit(instId, me);
    }

    /**
     * 查询定时提交记录
     */
    public List<InstTimingSubmitVO> getTimingSubmitByInstId(String instId) {
        return timingSubmitService.getTimingSubmitByInstId(instId);
    }

    /**
     * 获取待执行的定时提交列表
     */
    public List<InstTimingSubmitVO> getPendingTimingSubmitList() {
        return timingSubmitService.getPendingTimingSubmitList();
    }

    // ==================== 监控流程统计（新增方法）====================

    /**
     * 监控流程启动
     */
    public Map<String, Object> monitorStartProcess(String procDefKey, String procDefName, String startUser, String businessKey) {
        log.info("监控流程启动: procDefKey={}, procDefName={}, startUser={}, businessKey={}", 
                procDefKey, procDefName, startUser, businessKey);
        
        Map<String, Object> result = new HashMap<>();
        result.put("procDefKey", procDefKey);
        result.put("procDefName", procDefName);
        result.put("startUser", startUser);
        result.put("businessKey", businessKey);
        result.put("startTime", LocalDateTime.now());
        result.put("status", "STARTED");
        
        // 缓存监控信息
        String cacheKey = CACHE_KEY_MONITOR_START + businessKey;
        redisTemplate.opsForValue().set(cacheKey, result, 24, TimeUnit.HOURS);
        
        return result;
    }

    /**
     * 统计实例步骤办理数量
     */
    public Map<String, Object> countInstStepDealNum(String instId, String stepId, String userId, String procDefKey) {
        log.info("统计实例步骤办理数量: instId={}, stepId={}, userId={}, procDefKey={}", 
                instId, stepId, userId, procDefKey);
        
        Map<String, Object> result = new HashMap<>();
        
        // 统计指定步骤的办理数量
        var wrapper = new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<ProcessOperateLogPO>();
        if (instId != null && !instId.isBlank()) {
            wrapper.eq(ProcessOperateLogPO::getProcessInstanceId, instId);
        }
        if (stepId != null && !stepId.isBlank()) {
            wrapper.eq(ProcessOperateLogPO::getStepInstanceId, stepId);
        }
        if (userId != null && !userId.isBlank()) {
            wrapper.eq(ProcessOperateLogPO::getOperator, userId);
        }
        
        long count = processOperateLogMapper.selectCount(wrapper);
        result.put("count", count);
        result.put("instId", instId);
        result.put("stepId", stepId);
        result.put("userId", userId);
        result.put("procDefKey", procDefKey);
        
        // 缓存统计结果
        String cacheKey = CACHE_KEY_STEP_DEAL + instId + ":" + stepId;
        redisTemplate.opsForValue().set(cacheKey, result, 1, TimeUnit.HOURS);
        
        return result;
    }

    /**
     * 获取实例类型办理列表
     */
    public List<Map<String, Object>> getInstTypeDealList(String procDefKey, String startTime, String endTime, String status) {
        log.info("获取实例类型办理列表: procDefKey={}, startTime={}, endTime={}, status={}", 
                procDefKey, startTime, endTime, status);
        
        var wrapper = new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<InstInfoPO>();
        if (procDefKey != null && !procDefKey.isBlank()) {
            wrapper.eq(InstInfoPO::getProcKey, procDefKey);
        }
        if (startTime != null && !startTime.isBlank()) {
            wrapper.ge(InstInfoPO::getStartime, parseDateTime(startTime));
        }
        if (endTime != null && !endTime.isBlank()) {
            wrapper.le(InstInfoPO::getStartime, parseDateTime(endTime));
        }
        
        wrapper.orderByDesc(InstInfoPO::getStartime);
        
        List<InstInfoPO> instList = instInfoMapper.selectList(wrapper);
        
        return instList.stream().map(inst -> {
            Map<String, Object> map = new HashMap<>();
            map.put("instId", inst.getInstId());
            map.put("procKey", inst.getProcKey());
            map.put("procName", inst.getProcessName());
            map.put("starter", inst.getStarter());
            map.put("startTime", inst.getStartime());
            map.put("status", inst.getStatus());
            return map;
        }).toList();
    }

    /**
     * 获取实例步骤办理信息
     */
    public Map<String, Object> getInstStepDealInfo(String instId, String stepId, String userId, String procDefKey) {
        log.info("获取实例步骤办理信息: instId={}, stepId={}, userId={}, procDefKey={}", 
                instId, stepId, userId, procDefKey);
        
        Map<String, Object> result = new HashMap<>();
        
        // 获取步骤信息
        var stepWrapper = new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<InstStepPO>();
        if (instId != null && !instId.isBlank()) {
            stepWrapper.eq(InstStepPO::getInstId, instId);
        }
        if (stepId != null && !stepId.isBlank()) {
            stepWrapper.eq(InstStepPO::getStepId, stepId);
        }
        
        List<InstStepPO> steps = instStepMapper.selectList(stepWrapper);
        result.put("stepCount", steps.size());
        result.put("steps", steps);
        
        // 获取办理日志
        var logWrapper = new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<ProcessOperateLogPO>();
        if (instId != null && !instId.isBlank()) {
            logWrapper.eq(ProcessOperateLogPO::getProcessInstanceId, instId);
        }
        if (stepId != null && !stepId.isBlank()) {
            logWrapper.eq(ProcessOperateLogPO::getStepInstanceId, stepId);
        }
        if (userId != null && !userId.isBlank()) {
            logWrapper.eq(ProcessOperateLogPO::getOperator, userId);
        }
        
        List<ProcessOperateLogPO> logs = processOperateLogMapper.selectList(logWrapper);
        result.put("logCount", logs.size());
        result.put("logs", logs);
        
        return result;
    }

    /**
     * 获取柱状图数据（重载方法）
     */
    public List<Map<String, Object>> getHistogramData(String startDate, String endDate, String userId) {
        log.info("获取柱状图数据: startDate={}, endDate={}, userId={}", startDate, endDate, userId);
        
        List<HistogramDataVO> voList = reportService.getHistogramData(startDate, endDate, userId);
        return voList.stream()
                .map(vo -> {
                    Map<String, Object> map = new HashMap<>();
                    map.put("procDefId", vo.getProcDefId());
                    map.put("procDefName", vo.getProcDefName());
                    map.put("count", vo.getCount());
                    return map;
                })
                .toList();
    }

    /**
     * 获取饼图数据（重载方法）
     */
    public List<Map<String, Object>> getPieChartData(String startDate, String endDate, String userId) {
        log.info("获取饼图数据: startDate={}, endDate={}, userId={}", startDate, endDate, userId);
        
        List<PieChartDataVO> voList = reportService.getPieChartData(startDate, endDate, userId);
        return voList.stream()
                .map(vo -> {
                    Map<String, Object> map = new HashMap<>();
                    map.put("status", vo.getStatus());
                    map.put("statusName", vo.getStatusName());
                    map.put("count", vo.getCount());
                    map.put("percentage", vo.getPercentage());
                    return map;
                })
                .toList();
    }

    /**
     * 解析日期时间字符串
     */
    private LocalDateTime parseDateTime(String dateTimeStr) {
        if (dateTimeStr == null || dateTimeStr.isBlank()) {
            return null;
        }
        try {
            return LocalDateTime.parse(dateTimeStr, DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
        } catch (Exception e) {
            try {
                return LocalDateTime.parse(dateTimeStr, DateTimeFormatter.ofPattern("yyyy-MM-dd"));
            } catch (Exception ex) {
                return null;
            }
        }
    }
}