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
import org.flowengine.workflow.infrastructure.workflow.mapper.InstTimingSubmitMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.ProcessOperateLogMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstInfoPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstStepPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstTimingSubmitPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.ProcessOperateLogPO;
import org.flowengine.workflow.infrastructure.workflow.mapper.FormDesignMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.FormDesignPO;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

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

    // 保留的必要依赖（用于复杂功能和定时提交）
    private final InstInfoMapper instInfoMapper;
    private final InstStepMapper instStepMapper;
    private final InstTimingSubmitMapper instTimingSubmitMapper;
    private final ProcessOperateLogMapper processOperateLogMapper;
    private final FormDesignMapper formDesignMapper;
    private final RedisTemplate<String, Object> redisTemplate;
    private final FlowMetrics flowMetrics;
    private final TraceContext traceContext;

    private static final String CACHE_KEY_MONITOR_START = "flowengine:monitor:start:";
    private static final String CACHE_KEY_ONESELF_PERCENT = "flowengine:monitor:oneself:";
    private static final String CACHE_KEY_APPLICATION_DO = "flowengine:monitor:application:do:";
    private static final String CACHE_KEY_STEP_DEAL = "flowengine:monitor:step:deal:";
    private static final String CACHE_KEY_TYPE_DEAL = "flowengine:monitor:type:deal:";
    private static final String TIMING_SUBMIT_KEY = "flowengine:timing:submit:";
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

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
        log.info("获取操作日志列表: instId={}, stepId={}", instId, stepId);

        List<Map<String, Object>> result = new ArrayList<>();

        try {
            var wrapper = new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<ProcessOperateLogPO>();

            // 流程实例ID必须
            if (instId != null && !instId.isBlank()) {
                wrapper.eq(ProcessOperateLogPO::getProcessInstanceId, instId);
            } else {
                log.warn("流程实例ID不能为空");
                return result;
            }

            // 步骤ID过滤（可选）
            if (stepId != null && !stepId.isBlank()) {
                wrapper.eq(ProcessOperateLogPO::getStepInstanceId, stepId);
            }

            // 20260718-修复：fe_wf_operate_log 表无 del_flag 列，移除过滤
            wrapper.orderByDesc(ProcessOperateLogPO::getOperateTime);

            List<ProcessOperateLogPO> logList = processOperateLogMapper.selectList(wrapper);

            for (ProcessOperateLogPO log : logList) {
                Map<String, Object> logMap = new HashMap<>();
                logMap.put("id", log.getId());
                logMap.put("logId", log.getLogId());
                logMap.put("processInstanceId", log.getProcessInstanceId());
                logMap.put("stepInstanceId", log.getStepInstanceId());
                logMap.put("taskId", log.getTaskId());
                logMap.put("operator", log.getOperator());
                logMap.put("operateType", log.getAction());
                logMap.put("operateContent", log.getComment());
                logMap.put("comment", log.getComment());
                logMap.put("action", log.getAction());
                logMap.put("approvalResult", log.getApprovalResult());
                logMap.put("beforeStatus", log.getBeforeStatus());
                logMap.put("afterStatus", log.getAfterStatus());
                logMap.put("ipAddress", log.getIpAddress());
                logMap.put("userAgent", log.getUserAgent());
                logMap.put("operateTime", log.getOperateTime());
                logMap.put("createTime", log.getCreateTime());
                logMap.put("createBy", log.getCreateBy());
                result.add(logMap);
            }

            log.info("获取操作日志列表完成: 共{}条", result.size());
        } catch (Exception e) {
            log.error("获取操作日志列表异常", e);
        }

        return result;
    }

    /**
     * 获取流程日志列表（兼容旧接口）
     */
    public Map<String, Object> getFlowLogList(String userName, String content, String startDate,
                                              String endDate, int pageNo, int pageSize) {
        log.info("获取流程日志列表: userName={}, content={}, startDate={}, endDate={}, pageNo={}, pageSize={}",
                userName, content, startDate, endDate, pageNo, pageSize);

        Map<String, Object> result = new HashMap<>();

        try {
            // 20260718-修复：fe_wf_operate_log 表无 del_flag/operator_name/operate_content 列
            // - 删除 del_flag 过滤
            // - 操作人模糊查询用 operator（账号）
            // - 内容模糊查询用 comment
            var wrapper = new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<ProcessOperateLogPO>();

            if (userName != null && !userName.isBlank()) {
                wrapper.like(ProcessOperateLogPO::getOperator, userName);
            }

            if (content != null && !content.isBlank()) {
                wrapper.like(ProcessOperateLogPO::getComment, content);
            }

            if (startDate != null && !startDate.isBlank()) {
                LocalDateTime startDateTime = parseDate(startDate);
                wrapper.ge(ProcessOperateLogPO::getOperateTime, startDateTime);
            }
            if (endDate != null && !endDate.isBlank()) {
                LocalDateTime endDateTime = parseDateEnd(endDate);
                wrapper.le(ProcessOperateLogPO::getOperateTime, endDateTime);
            }

            wrapper.orderByDesc(ProcessOperateLogPO::getOperateTime);

            Page<ProcessOperateLogPO> page = new Page<>(pageNo, pageSize);
            Page<ProcessOperateLogPO> resultPage = processOperateLogMapper.selectPage(page, wrapper);

            List<Map<String, Object>> records = resultPage.getRecords().stream()
                    .map(log -> {
                        // 20260718-修复：返回字段对齐 fe_wf_operate_log 真实列
                        Map<String, Object> record = new HashMap<>();
                        record.put("id", log.getId());
                        record.put("logId", log.getLogId());
                        record.put("processInstanceId", log.getProcessInstanceId());
                        record.put("stepInstanceId", log.getStepInstanceId());
                        record.put("taskId", log.getTaskId());
                        record.put("operator", log.getOperator());
                        record.put("operatorName", log.getOperator());
                        record.put("operateType", log.getAction());
                        record.put("operateContent", log.getComment());
                        record.put("comment", log.getComment());
                        record.put("action", log.getAction());
                        record.put("approvalResult", log.getApprovalResult());
                        record.put("beforeStatus", log.getBeforeStatus());
                        record.put("afterStatus", log.getAfterStatus());
                        record.put("ipAddress", log.getIpAddress());
                        record.put("userAgent", log.getUserAgent());
                        record.put("operateTime", log.getOperateTime());
                        record.put("createTime", log.getCreateTime());
                        record.put("createBy", log.getCreateBy());
                        return record;
                    })
                    .toList();

            result.put("data", records);
            result.put("list", records);
            result.put("totalCount", resultPage.getTotal());
            result.put("total", resultPage.getTotal());
            result.put("pageNo", pageNo);
            result.put("pageNum", pageNo);
            result.put("pageSize", pageSize);

            log.info("获取流程日志列表完成: 共{}条", records.size());
        } catch (Exception e) {
            log.error("获取流程日志列表异常", e);
            result.put("data", List.of());
            result.put("list", List.of());
            result.put("totalCount", 0);
            result.put("total", 0);
            result.put("pageNo", pageNo);
            result.put("pageNum", pageNo);
            result.put("pageSize", pageSize);
        }

        return result;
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

    // ==================== 保留的复杂功能（待进一步拆分）====================

    /**
     * 获取表单设计统计数据
     */
    public Map<String, Object> getFormDesignStats() {
        log.info("获取表单设计统计数据");
        Map<String, Object> result = new HashMap<>();

        try {
            var wrapper = new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<FormDesignPO>();
            wrapper.eq(FormDesignPO::getDelFlag, 0);
            List<FormDesignPO> forms = formDesignMapper.selectList(wrapper);

            long totalForms = forms.size();
            long publishedForms = forms.stream()
                    .filter(form -> form.getStatus() != null && form.getStatus() == 1)
                    .count();
            long draftForms = forms.stream()
                    .filter(form -> form.getStatus() == null || form.getStatus() == 0)
                    .count();

            // 兼容旧端统计口径：字段总数来自表单json根节点components/fields长度，解析失败按0处理避免污染总数。
            long totalFields = forms.stream()
                    .mapToLong(this::countFormFields)
                    .sum();

            result.put("totalForms", totalForms);
            result.put("publishedForms", publishedForms);
            result.put("draftForms", draftForms);
            result.put("totalFields", totalFields);
        } catch (Exception e) {
            log.error("获取表单设计统计异常", e);
            result.put("totalForms", 0);
            result.put("publishedForms", 0);
            result.put("draftForms", 0);
            result.put("totalFields", 0);
        }

        return result;
    }

    /**
     * 统计表单字段数量
     */
    private long countFormFields(FormDesignPO form) {
        try {
            if (form.getJson() == null || form.getJson().isBlank()) {
                return 0;
            }
            JsonNode root = OBJECT_MAPPER.readTree(form.getJson());
            JsonNode components = root.path("components");
            if (components.isArray()) {
                return components.size();
            }
            JsonNode fields = root.path("fields");
            if (fields.isArray()) {
                return fields.size();
            }
            return 0;
        } catch (Exception e) {
            log.warn("解析表单字段数量失败: formId={}", form.getId(), e);
            return 0;
        }
    }

    /**
     * 删除定时提交
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteInstTimingSubmit(String instId, String me) {
        log.info("删除定时提交: instId={}, me={}", instId, me);

        if (instId == null || instId.isBlank()) {
            throw new IllegalArgumentException("流程实例ID不能为空");
        }

        String redisKey = TIMING_SUBMIT_KEY + instId;
        Boolean redisDeleted = redisTemplate.delete(redisKey);
        log.debug("[定时提交] 删除Redis缓存: key={}, success={}", redisKey, redisDeleted);

        int dbDeleted = instTimingSubmitMapper.deleteByInstId(instId);
        log.debug("[定时提交] 删除数据库记录: instId={}, count={}", instId, dbDeleted);

        int cancelled = instTimingSubmitMapper.cancelByInstId(instId);
        log.debug("[定时提交] 取消待执行任务: instId={}, count={}", instId, cancelled);

        // 兼容旧端删除语义：缓存或数据库任一层删除/取消成功即视为成功，双0时按"记录不存在"失败处理。
        boolean success = Boolean.TRUE.equals(redisDeleted) || dbDeleted > 0 || cancelled > 0;
        if (!success) {
            throw new IllegalStateException("未找到可删除的定时提交记录");
        }

        log.info("[定时提交] 删除定时提交成功: instId={}, redisDeleted={}, dbDeleted={}, cancelled={}",
                instId, redisDeleted, dbDeleted, cancelled);
        return true;
    }

    /**
     * 查询定时提交记录
     */
    public List<InstTimingSubmitVO> getTimingSubmitByInstId(String instId) {
        log.info("查询定时提交记录: instId={}", instId);

        try {
            List<InstTimingSubmitPO> poList = instTimingSubmitMapper.selectByInstId(instId);
            return WorkflowPOConverter.INSTANCE.toInstTimingSubmitVOList(poList);
        } catch (Exception e) {
            log.error("查询定时提交记录异常: instId={}", instId, e);
            return List.of();
        }
    }

    /**
     * 获取待执行的定时提交列表
     */
    public List<InstTimingSubmitVO> getPendingTimingSubmitList() {
        log.info("获取待执行的定时提交列表");

        try {
            List<InstTimingSubmitPO> poList = instTimingSubmitMapper.selectPendingSubmit();
            return WorkflowPOConverter.INSTANCE.toInstTimingSubmitVOList(poList);
        } catch (Exception e) {
            log.error("获取待执行定时提交列表异常", e);
            return List.of();
        }
    }

    /**
     * 获取表单设计统计图表
     */
    public Map<String, Object> getFormDesignChart(String startDate, String endDate) {
        log.info("获取表单设计统计数据: startDate={}, endDate={}", startDate, endDate);

        Map<String, Object> result = new HashMap<>();

        try {
            // 查询所有未删除的表单
            var formWrapper = new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<FormDesignPO>();
            formWrapper.eq(FormDesignPO::getDelFlag, 0);

            List<FormDesignPO> allForms = formDesignMapper.selectList(formWrapper);

            // 统计总数
            long totalForms = allForms.size();

            // 统计已部署数量
            long deployedForms = allForms.stream()
                    .filter(f -> f.getStatus() != null && f.getStatus() == 1)
                    .count();

            // 统计草稿数量
            long draftForms = allForms.stream()
                    .filter(f -> f.getStatus() != null && f.getStatus() == 0)
                    .count();

            // 按版本统计
            Map<Integer, Long> versionCount = allForms.stream()
                    .filter(f -> f.getVersion() != null)
                    .collect(Collectors.groupingBy(FormDesignPO::getVersion, Collectors.counting()));

            // 按月份统计新增表单
            Map<String, Long> monthlyCount = allForms.stream()
                    .filter(f -> f.getCreateTime() != null)
                    .collect(Collectors.groupingBy(
                            f -> f.getCreateTime().format(DateTimeFormatter.ofPattern("yyyy-MM")),
                            Collectors.counting()
                    ));

            // 图表数据 - 表单使用趋势（近6个月）
            List<Map<String, Object>> usageTrend = new ArrayList<>();
            LocalDate today = LocalDate.now();
            for (int i = 5; i >= 0; i--) {
                String monthKey = today.minusMonths(i).format(DateTimeFormatter.ofPattern("yyyy-MM"));
                Map<String, Object> monthData = new HashMap<>();
                monthData.put("month", monthKey);
                monthData.put("count", monthlyCount.getOrDefault(monthKey, 0L));
                usageTrend.add(monthData);
            }

            // 图表数据 - 表单状态分布（饼图数据）
            List<Map<String, Object>> statusDistribution = new ArrayList<>();
            Map<Integer, String> statusNames = Map.of(0, "草稿", 1, "已部署");
            for (Map.Entry<Integer, Long> entry : Map.of(0, draftForms, 1, deployedForms).entrySet()) {
                Map<String, Object> statusData = new HashMap<>();
                statusData.put("status", entry.getKey());
                statusData.put("statusName", statusNames.getOrDefault(entry.getKey(), "未知"));
                statusData.put("count", entry.getValue());
                statusData.put("percentage", totalForms > 0 ? Math.round(entry.getValue() * 100.0 / totalForms * 100) / 100.0 : 0.0);
                statusDistribution.add(statusData);
            }

            // 图表数据 - 版本分布（柱状图数据）
            List<Map<String, Object>> versionDistribution = new ArrayList<>();
            for (Map.Entry<Integer, Long> entry : versionCount.entrySet()) {
                Map<String, Object> versionData = new HashMap<>();
                versionData.put("version", "V" + entry.getKey());
                versionData.put("count", entry.getValue());
                versionDistribution.add(versionData);
            }

            // 组装结果
            result.put("totalForms", totalForms);
            result.put("deployedForms", deployedForms);
            result.put("draftForms", draftForms);
            result.put("versionCount", versionCount);
            result.put("usageTrend", usageTrend);
            result.put("statusDistribution", statusDistribution);
            result.put("versionDistribution", versionDistribution);
            result.put("success", true);

            log.info("获取表单设计统计图表完成: totalForms={}, deployedForms={}, draftForms={}",
                    totalForms, deployedForms, draftForms);
        } catch (Exception e) {
            log.error("获取表单设计统计图表异常", e);
            result.put("totalForms", 0);
            result.put("deployedForms", 0);
            result.put("draftForms", 0);
            result.put("versionCount", new HashMap<>());
            result.put("usageTrend", List.of());
            result.put("statusDistribution", List.of());
            result.put("versionDistribution", List.of());
            result.put("success", false);
            result.put("error", e.getMessage());
        }

        return result;
    }

    /**
     * 获取表单使用统计
     */
    public Map<String, Object> getFormUsageStats(String formId) {
        log.info("获取表单使用统计: formId={}", formId);

        Map<String, Object> result = new HashMap<>();

        try {
            // 查询使用该表单的流程实例数量
            var instWrapper = new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<InstInfoPO>();
            instWrapper.eq(InstInfoPO::getDeleteStatus, 0);
            if (formId != null && !formId.isBlank()) {
                instWrapper.eq(InstInfoPO::getFormId, formId);
            }
            long usedInInstCount = instInfoMapper.selectCount(instWrapper);

            // 查询该表单的版本数量
            long versionCount = 0;
            if (formId != null && !formId.isBlank()) {
                var versionWrapper = new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<FormDesignPO>();
                versionWrapper.eq(FormDesignPO::getDelFlag, 0);
                versionWrapper.eq(FormDesignPO::getId, Long.parseLong(formId));
                versionCount = formDesignMapper.selectCount(versionWrapper);
            }

            result.put("formId", formId);
            result.put("usedInInstCount", usedInInstCount);
            result.put("versionCount", versionCount);
            result.put("success", true);

            log.info("获取表单使用统计完成: formId={}, usedInInstCount={}", formId, usedInInstCount);
        } catch (Exception e) {
            log.error("获取表单使用统计异常: formId={}", formId, e);
            result.put("formId", formId);
            result.put("usedInInstCount", 0);
            result.put("versionCount", 0);
            result.put("success", false);
            result.put("error", e.getMessage());
        }

        return result;
    }

    // ==================== 辅助方法 ====================

    /**
     * 解析日期字符串为开始时间（00:00:00）
     */
    private LocalDateTime parseDate(String dateStr) {
        if (dateStr == null || dateStr.isBlank()) {
            return LocalDateTime.now().minusMonths(12);
        }
        try {
            return LocalDateTime.parse(dateStr + " 00:00:00",
                    DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
        } catch (Exception e) {
            return LocalDateTime.now().minusMonths(12);
        }
    }

    /**
     * 解析日期字符串为结束时间（23:59:59）
     */
    private LocalDateTime parseDateEnd(String dateStr) {
        if (dateStr == null || dateStr.isBlank()) {
            return LocalDateTime.now();
        }
        try {
            return LocalDateTime.parse(dateStr + " 23:59:59",
                    DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
        } catch (Exception e) {
            return LocalDateTime.now();
        }
    }
}