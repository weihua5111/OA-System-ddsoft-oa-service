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
import org.flowengine.workflow.domain.model.instance.InstInfo;
import org.flowengine.workflow.domain.model.instance.InstStep;
import org.flowengine.workflow.domain.model.instance.ProcessOperateLog;
import org.flowengine.workflow.domain.repository.InstInfoRepository;
import org.flowengine.workflow.domain.repository.InstStepQueryRepository;
import org.flowengine.workflow.domain.repository.ProcessOperateLogRepository;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;
import java.util.UUID;

/**
 * 流程监控应用服务（门面模式）
 * 
 * 开发时间：2026-09-05
 * 作者：chenweihua
 * 说明：此服务重构为门面模式，委托给专门的子服务处理具体职责，
 *       保持原有接口兼容性；原先直连的 3 个 Mapper（InstInfo / InstStep / ProcessOperateLog）
 *       已于 20261014-A0-2 第 6 批改为走 domain 端口，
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
    private final InstInfoRepository instInfoRepository;
    private final InstStepQueryRepository instStepQueryRepository;
    private final ProcessOperateLogRepository processOperateLogRepository;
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
            ProcessOperateLog logPO = new ProcessOperateLog();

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

            processOperateLogRepository.insert(logPO);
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
     *
     * <p>20261017-chenweihua-修复（原实现的三处问题）：
     * <ol>
     *   <li><b>签名与调用方错位</b>：调用方（ProcessMonitorController#monitorStartProcess /
     *       #monitorStartProcessCompat / #statistics、InstStepController#monitorStartProcess）传的是
     *       {@code (procId, startDate, endDate, me)}，而本方法形参是
     *       {@code (procDefKey, procDefName, startUser, businessKey)} ——
     *       {@code startDate} 落进 {@code procDefName}、{@code endDate} 落进 {@code startUser}、
     *       {@code me} 落进 {@code businessKey}。</li>
     *   <li><b>缓存键被客户端控制</b>：原实现用 {@code CACHE_KEY_MONITOR_START + businessKey} 作 Redis 键，
     *       而 {@code businessKey} 来自 {@code me}，等于让任意调用方决定往 Redis 写哪个键。</li>
     *   <li><b>缓存是死写入</b>：全库检索确认 {@link #CACHE_KEY_MONITOR_START} 只有这一处写、没有读取方，
     *       监控看板也从不过 Redis，故整段缓存逻辑删除。</li>
     * </ol>
     *
     * <p><b>仍未解决、需要产品口径决定</b>：本方法没有任何数据库查询，返回的 startTime 是
     * {@link LocalDateTime#now()}、status 是硬编码 {@code "STARTED"}，即
     * <b>接口宣称「统计流程启动情况，返回启动数量、趋势」但返回的是编造数据</b>。
     * 真正实现它需要先确定「启动数量 / 趋势」的口径（按 procId + 日期范围统计实例数并按日聚合？）
     * 并新增相应仓储查询，属新增业务功能，未擅自实现。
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
        
        return result;
    }

    /**
     * 统计实例步骤办理数量
     *
     * <p>20261017-chenweihua-修复：
     * <ol>
     *   <li><b>签名与调用方错位</b>：调用方（ProcessMonitorController#countInstStepDealNum /
     *       #countInstStepDealNumCompat）传的是 {@code (procId, startDate, endDate, me)}，而本方法形参是
     *       {@code (instId, stepId, userId, procDefKey)} —— 四个参数<b>全部错位</b>，
     *       导致下面的 {@code countByInstIdAndStepIdAndOperator(instId, stepId, userId)}
     *       实际拿到的是 {@code (procId, startDate, endDate)}，查询条件无意义。</li>
     *   <li><b>缓存是死写入</b>：{@link #CACHE_KEY_STEP_DEAL} 全库只有这一处写、没有读取方，
     *       且键里拼的是被错位污染的 {@code instId/stepId}，故整段缓存逻辑删除。</li>
     * </ol>
     *
     * <p><b>仍未解决、需要产品口径决定</b>：正确的统计口径应是「按 procId + 日期范围统计各步骤办理数，
     * 可选按操作人过滤」，但 {@code ProcessOperateLogRepository} 只有
     * {@code countByInstIdAndStepIdAndOperator} 与 {@code countByProcessInstanceId}，
     * 没有「按 procDefKey + 操作时间区间」的查询。需要先定口径再补仓储方法，未擅自新增。
     *
     * <p>注：旧接口 {@code /process/countInstStepDealNum} 另有一条可用实现
     * {@code ProcessInfoApplicationService#countStepDealNum(instId, me)}，语义是「按实例 + 操作人」，
     * 与本方法的「按 procId + 日期范围」不同，二者不可混用。
     */
    public Map<String, Object> countInstStepDealNum(String instId, String stepId, String userId, String procDefKey) {
        log.info("统计实例步骤办理数量: instId={}, stepId={}, userId={}, procDefKey={}", 
                instId, stepId, userId, procDefKey);
        
        Map<String, Object> result = new HashMap<>();
        
        // 统计指定步骤的办理数量
        long count = processOperateLogRepository.countByInstIdAndStepIdAndOperator(instId, stepId, userId);
        result.put("count", count);
        result.put("instId", instId);
        result.put("stepId", stepId);
        result.put("userId", userId);
        result.put("procDefKey", procDefKey);
        
        return result;
    }

    /**
     * 获取实例类型办理列表
     *
     * <p>20261017-chenweihua-核实：本方法<b>没有参数错位 bug</b>。调用方传
     * {@code (procId, startDate, endDate, me)}，与方法体实际使用的
     * {@code (procDefKey, startTime, endTime)} 恰好一一对应，查询
     * {@code findByProcKeyAndStartimeOrderByStartimeDesc(procDefKey, startTime, endTime)} 口径正确。
     *
     * <p>唯一遗留：第 4 个形参 {@code status} 在方法体内<b>从未被使用</b>，调用方传进来的 {@code me}
     * 会被丢弃，因此不构成越权，但也说明这个形参是多余的。为避免调用方继续误以为它在按用户过滤，
     * 已在此写明；删除该形参属于公开方法签名变更，未擅自执行。
     */
    public List<Map<String, Object>> getInstTypeDealList(String procDefKey, String startTime, String endTime, String status) {
        log.info("获取实例类型办理列表: procDefKey={}, startTime={}, endTime={}, status={}", 
                procDefKey, startTime, endTime, status);
        
        List<InstInfo> instList = instInfoRepository.findByProcKeyAndStartimeOrderByStartimeDesc(
                procDefKey, startTime, endTime);
        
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
        List<InstStep> steps = instStepQueryRepository.findByInstIdAndStepId(instId, stepId);
        result.put("stepCount", steps.size());
        result.put("steps", steps);

        // 获取办理日志
        List<ProcessOperateLog> logs = processOperateLogRepository
                .findByInstIdAndStepIdAndOperator(instId, stepId, userId);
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

}