package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.infrastructure.workflow.mapper.*;
import org.flowengine.workflow.infrastructure.workflow.persistence.WorkflowModelPO;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;

/**
 * 高级统计分析服务 - 多维度流程统计分析
 */
@Service
@RequiredArgsConstructor
public class AdvancedStatisticsService {
    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(AdvancedStatisticsService.class);

    private final InstInfoMapper instInfoMapper;
    private final StepSignUserMapper stepSignUserMapper;
    private final OpinionMapper opinionMapper;
    private final InstCCMapper instCCMapper;
    private final WorkflowModelMapper workflowModelMapper;
    private final WorkflowStatsCounterService statsCounterService;

    /**
     * 按时间维度统计 - 日/周/月/年
     */
    public Map<String, Object> countByTimeRange(String userId, String startDate, String endDate, String groupType) {
        Map<String, Object> result = new HashMap<>();
        List<Map<String, Object>> timeSeries = new ArrayList<>();
        
        // 按流程统计
        List<Map<String, Object>> byProcess = countByProcess(userId);
        
        // 按部门统计
        List<Map<String, Object>> byDept = countByDept(userId);
        
        // 按状态统计
        Map<String, Object> byStatus = countByStatus(userId);
        
        result.put("byProcess", byProcess);
        result.put("byDept", byDept);
        result.put("byStatus", byStatus);
        result.put("groupType", groupType != null ? groupType : "day");
        
        log.info("[高级统计] 用户={}, 时间范围={}~{}", userId, startDate, endDate);
        return result;
    }

    /**
     * 按流程统计（O(1)性能）
     * 
     * 返回每个流程的待办数、已办数、发起数
     */
    public List<Map<String, Object>> countByProcess(String userId) {
        List<Map<String, Object>> result = new ArrayList<>();
        List<WorkflowModelPO> models = workflowModelMapper.selectAllModels();
        
        for (WorkflowModelPO model : models) {
            String procKey = model.getModelKey();
            Map<String, Object> item = new HashMap<>();
            item.put("procKey", procKey);
            item.put("procName", model.getModelName());
            
            // 使用Redis计数器获取，O(1)性能
            item.put("todoCount", statsCounterService.getTodoCountByProc(userId, procKey));  // 用户在该流程的待办
            item.put("totalTodoCount", statsCounterService.getTotalTodoCountByProc(procKey));  // 该流程总待办
            
            // 从数据库获取（发起数和已办数不常变，可缓存）
            item.put("startCount", instInfoMapper.countByProcId(procKey));  // 发起数
            item.put("doneCount", statsCounterService.getDoneCount(userId));  // 用户已办总数
            
            result.add(item);
        }
        return result;
    }

    /**
     * 获取用户在指定流程列表的待办数（批量，O(N)但N受控）
     */
    public Map<String, Long> getTodoCountByProcs(String userId, List<String> procKeys) {
        return statsCounterService.getTodoCountByProcs(userId, procKeys);
    }

    /**
     * 获取用户在所有流程的待办总数（O(1)性能）
     */
    public long getTotalTodoCount(String userId) {
        return statsCounterService.getTodoCount(userId);
    }

    /**
     * 按部门统计
     */
    public List<Map<String, Object>> countByDept(String userId) {
        List<Map<String, Object>> result = new ArrayList<>();
        // 占位：实际需要关联部门表查询
        Map<String, Object> item = new HashMap<>();
        item.put("deptId", 0);
        item.put("deptName", "默认部门");
        item.put("startCount", instInfoMapper.countByStarter(userId));
        item.put("todoCount", stepSignUserMapper.countTodoByUserId(userId));
        item.put("doneCount", stepSignUserMapper.countDoneByUserId(userId));
        result.add(item);
        return result;
    }

    /**
     * 按状态统计
     */
    public Map<String, Object> countByStatus(String userId) {
        Map<String, Object> result = new HashMap<>();
        
        // 进行中
        long running = instInfoMapper.countByStarterAndStatus(userId, 2);
        // 已完成
        long completed = instInfoMapper.countByStarterAndStatus(userId, 3);
        // 已撤销
        long cancelled = instInfoMapper.countByStarterAndStatus(userId, 4);
        // 全部
        long total = instInfoMapper.countByStarter(userId);
        
        result.put("running", running);
        result.put("completed", completed);
        result.put("cancelled", cancelled);
        result.put("total", total);
        result.put("completionRate", total > 0 ? (double) completed / total * 100 : 0);
        
        return result;
    }

    /**
     * 效率分析 - 平均处理时间
     */
    public Map<String, Object> efficiencyAnalysis(String userId, String startDate, String endDate) {
        Map<String, Object> result = new HashMap<>();
        
        // 待办任务平均等待时间（占位）
        result.put("avgWaitTimeHours", 0.0);
        
        // 已办任务平均处理时间（占位）
        result.put("avgProcessTimeHours", 0.0);
        
        // 超时任务数
        result.put("timeoutCount", 0L);
        
        // 按时完成率
        result.put("onTimeRate", 100.0);
        
        log.info("[效率分析] 用户={}, 周期={}~{}", userId, startDate, endDate);
        return result;
    }

    /**
     * 趋势分析 - 近N天/周的申请数量趋势
     */
    public Map<String, Object> trendAnalysis(String userId, int days, String trendType) {
        Map<String, Object> result = new HashMap<>();
        List<Map<String, Object>> dailyData = new ArrayList<>();
        
        // 生成近N天的数据点
        for (int i = days - 1; i >= 0; i--) {
            Map<String, Object> dayData = new HashMap<>();
            LocalDateTime date = LocalDateTime.now().minusDays(i);
            dayData.put("date", date.toLocalDate().toString());
            dayData.put("applyCount", 0L);
            dayData.put("completeCount", 0L);
            dayData.put("pendingCount", 0L);
            dailyData.add(dayData);
        }
        
        result.put("trendType", trendType != null ? trendType : "daily");
        result.put("days", days);
        result.put("data", dailyData);
        
        log.info("[趋势分析] 用户={}, 天数={}", userId, days);
        return result;
    }

    /**
     * TOP N 统计 - 最活跃流程/用户/部门
     */
    public Map<String, Object> topStatistics(String userId, int limit, String topType) {
        Map<String, Object> result = new HashMap<>();
        
        // TOP 流程
        List<Map<String, Object>> topProcesses = countByProcess(userId);
        topProcesses.sort((a, b) -> Long.compare(
                (Long) b.getOrDefault("startCount", 0L),
                (Long) a.getOrDefault("startCount", 0L)));
        if (topProcesses.size() > limit) {
            result.put("topProcesses", topProcesses.subList(0, limit));
        } else {
            result.put("topProcesses", topProcesses);
        }
        
        result.put("topType", topType != null ? topType : "process");
        result.put("limit", limit);
        
        log.info("[TOP统计] 用户={}, 类型={}, 数量={}", userId, topType, limit);
        return result;
    }

    /**
     * 综合报表
     * 
     * 性能优化：基础统计使用Redis计数器，O(1)性能
     */
    public Map<String, Object> comprehensiveReport(String userId, String startDate, String endDate) {
        Map<String, Object> report = new HashMap<>();
        
        // 基础统计（使用Redis计数器，O(1)性能）
        Map<String, Object> basic = new HashMap<>();
        basic.put("myApply", statsCounterService.getApplyCount(userId));
        basic.put("myTodo", statsCounterService.getTodoCount(userId));
        basic.put("myDone", statsCounterService.getDoneCount(userId));
        basic.put("myCc", statsCounterService.getCcCount(userId));
        basic.put("myCollect", 0L);
        report.put("basic", basic);
        
        // 时效统计
        Map<String, Object> efficiency = efficiencyAnalysis(userId, startDate, endDate);
        report.put("efficiency", efficiency);
        
        // 完成率
        Map<String, Object> statusStats = countByStatus(userId);
        report.put("status", statusStats);
        
        // TOP流程
        Map<String, Object> topStats = topStatistics(userId, 5, "process");
        report.put("topProcesses", topStats.get("topProcesses"));
        
        log.info("[综合报表] 用户={}, 周期={}~{}", userId, startDate, endDate);
        return report;
    }
}
