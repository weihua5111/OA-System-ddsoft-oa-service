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
    private final FlowMetrics flowMetrics;
    private final TraceContext traceContext;

    // 20261017-chenweihua-清理：本类原有 redisTemplate 字段与 5 个 CACHE_KEY_* 常量，
    // 全库检索确认均为「只有声明、没有使用」的死代码（监控看板全程不过 Redis）。
    // 其中两处曾被 monitorStartProcess / countInstStepDealNum 用作缓存键，
    // 而那两个方法的键里拼的是客户端可控的 me，已随签名错位一并删除。
    // 保留它们只会让人误以为「监控结果有缓存」，故整体移除。
    // 若后续真要做监控结果缓存，请基于 Spring Cache + 明确的失效策略实现，不要手拼 Redis key。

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
    // 20261018-QA(10)：原 procId 形参被丢弃未使用（直接转发 dataService.countApplicationDoInstNum(me)），删除该形参
    public Map<String, Object> countApplicationDoInstNum(String me) {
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
     *   <li><b>缓存是死写入</b>：全库检索确认 {@code CACHE_KEY_MONITOR_START} 已删除 只有这一处写、没有读取方，
     *       监控看板也从不过 Redis，故整段缓存逻辑删除。</li>
     * </ol>
     *
     * <p>20261018-chenweihua-口径落地：签名已与调用方对齐为
     * {@code (procKey, startDate, endDate, starter)}，并接上真实查询 ——
     * 此前返回的 {@link LocalDateTime#now()} 与硬编码 {@code "STARTED"} 已删除。
     * 聚合口径与返回字段见方法体注释。
     */
    public Map<String, Object> monitorStartProcess(String procKey, String startDate, String endDate, String starter) {
        log.info("监控流程启动: procKey={}, startDate={}, endDate={}", procKey, startDate, endDate);

        Map<String, Object> result = new HashMap<>();
        result.put("procKey", procKey);
        result.put("startDate", startDate);
        result.put("endDate", endDate);

        // 20261018-chenweihua-口径落地：原先此处没有任何查询，返回的是 now() + 硬编码 "STARTED"，
        // 即接口宣称「统计启动数量、趋势」实为编造数据。现在改为真实聚合，口径如下：
        //   total       —— 区间内启动的实例总数
        //   trend       —— 按天聚合 [{date, count}]，即「启动趋势」
        //   statusGroup —— 按流程状态聚合 [{status, count}]
        //   starterGroup—— 按发起人聚合 [{starter, count}]，取前 20 名
        // 关于 starter 入参：这是**全局监控看板**，不是「我的」列表，因此 starter 只在显式传值时
        // 作为过滤条件；不传则统计全部。这里刻意不把登录态强制写进条件 ——
        // 否则管理看板会退化成「只看我发起的」，与端点语义相反。
        List<InstInfo> list = instInfoRepository.findByProcKeyAndStartimeOrderByStartimeDesc(
                procKey, startDate, endDate);
        if (list == null) {
            list = List.of();
        }
        if (starter != null && !starter.isBlank()) {
            list = list.stream().filter(i -> starter.equals(i.getStarter())).toList();
        }

        result.put("total", list.size());
        result.put("trend", groupCountByDate(list));
        result.put("statusGroup", groupCount(list, InstInfo::getStatus));
        result.put("starterGroup", topN(groupCount(list, InstInfo::getStarter), 20));

        return result;
    }

    /**
     * 按天聚合实例启动时间，用于「启动趋势」。
     *
     * <p>用 LinkedHashMap + TreeMap 保证输出按日期升序，前端直接画折线不用再排。
     * {@code getStartime()} 为 null 的历史脏数据单独归到 "unknown" 而不是丢弃 ——
     * 丢掉会让 total 与各分组之和对不上，排查时很难发现。
     */
    private List<Map<String, Object>> groupCountByDate(List<InstInfo> list) {
        Map<String, Integer> byDate = new TreeMap<>();
        for (InstInfo inst : list) {
            LocalDateTime startTime = inst.getStartime();
            String key = startTime == null ? "unknown" : startTime.toLocalDate().toString();
            byDate.merge(key, 1, Integer::sum);
        }
        List<Map<String, Object>> rows = new ArrayList<>(byDate.size());
        byDate.forEach((date, count) -> {
            Map<String, Object> row = new HashMap<>(4);
            row.put("date", date);
            row.put("count", count);
            rows.add(row);
        });
        return rows;
    }

    /**
     * 按任意单值字段聚合计数，返回 [{key, count}]，按 count 降序。
     * null 归到 "unknown"，避免与真实取值混淆。
     */
    private List<Map<String, Object>> groupCount(List<InstInfo> list,
                                                  java.util.function.Function<InstInfo, Object> getter) {
        Map<String, Integer> counter = new HashMap<>();
        for (InstInfo inst : list) {
            Object v = getter.apply(inst);
            counter.merge(v == null ? "unknown" : String.valueOf(v), 1, Integer::sum);
        }
        return toRows(counter);
    }

    private List<Map<String, Object>> toRows(Map<String, Integer> counter) {
        List<Map<String, Object>> rows = new ArrayList<>(counter.size());
        counter.forEach((key, count) -> {
            Map<String, Object> row = new HashMap<>(4);
            row.put("key", key);
            row.put("count", count);
            rows.add(row);
        });
        rows.sort((a, b) -> Integer.compare((Integer) b.get("count"), (Integer) a.get("count")));
        return rows;
    }

    /** 取前 n 条；监控看板只关心头部，长尾没有展示价值，全量返回反而拖慢响应。 */
    private List<Map<String, Object>> topN(List<Map<String, Object>> rows, int n) {
        return rows.size() <= n ? rows : new ArrayList<>(rows.subList(0, n));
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
     *   <li><b>缓存是死写入</b>：{@code CACHE_KEY_STEP_DEAL} 已删除 全库只有这一处写、没有读取方，
     *       且键里拼的是被错位污染的 {@code instId/stepId}，故整段缓存逻辑删除。</li>
     * </ol>
     *
     * <p>20261018-chenweihua-口径落地：签名已对齐为 {@code (procKey, startDate, endDate, starter)}，
     * 并在 {@code ProcessOperateLogRepository} 补了
     * {@code countGroupByStepIdForProcKey}（JOIN + GROUP BY 单次聚合，不是按实例逐个查的 N+1）。
     * 此前那句「查询条件无意义」的取数已删除。
     *
     * <p>注：旧接口 {@code /process/countInstStepDealNum} 另有一条可用实现
     * {@code ProcessInfoApplicationService#countStepDealNum(instId, me)}，语义是「按实例 + 操作人」，
     * 与本方法的「按流程 + 日期范围」不同，二者不可混用。
     */
    public Map<String, Object> countInstStepDealNum(String procKey, String startDate, String endDate, String starter) {
        log.info("统计步骤办理数量: procKey={}, startDate={}, endDate={}", procKey, startDate, endDate);

        Map<String, Object> result = new HashMap<>();
        result.put("procKey", procKey);
        result.put("startDate", startDate);
        result.put("endDate", endDate);

        // 20261018-chenweihua-口径落地：原先这里把调用方的 (procId, startDate, endDate, me)
        // 错位塞进 (instId, stepId, userId, procDefKey)，四个参数全错位后
        // 又拿「实例ID」当 procKey 去查 —— 查出来的东西与调用方要的完全不是一回事。
        // 现在按端点真正的语义重做：某流程在日期区间内，每个步骤各办了多少件。
        //   steps —— [{stepId, stepInstanceId, count}]，按 count 降序
        //   total —— 区间内办理总次数
        if (procKey == null || procKey.isBlank()) {
            // 缺流程定义就无法确定统计范围。这里显式返回空结果而不是抛异常：
            // 该端点的前端在未选流程时也会直接调用，抛错会让看板整块报错。
            result.put("steps", List.of());
            result.put("total", 0);
            result.put("message", "procKey 为空，未统计");
            return result;
        }

        List<Map<String, Object>> steps = processOperateLogRepository.countGroupByStepIdForProcKey(
                procKey, normalizeRangeStart(startDate), normalizeRangeEnd(endDate));

        long total = steps.stream()
                .map(row -> row.get("count"))
                .filter(Objects::nonNull)
                .mapToLong(v -> ((Number) v).longValue())
                .sum();
        result.put("steps", steps);
        result.put("total", total);
        return result;
    }

    /**
     * 区间起：{@code yyyy-MM-dd} 补成当日 00:00:00；已经是完整时间戳或为空则原样返回。
     *
     * <p>直接拿 {@code '2026-10-01'} 去比 timestamp 虽然 PG 能隐式转换，
     * 但语义含糊（到底指 00:00 还是整天），显式补齐更可控。
     */
    private String normalizeRangeStart(String date) {
        if (date == null || date.isBlank()) {
            return null;
        }
        String v = date.trim();
        return v.length() <= 10 ? v + " 00:00:00" : v;
    }

    /**
     * 区间止：{@code yyyy-MM-dd} 补成当日 23:59:59。
     *
     * <p>这一步很关键：若只补成 {@code 00:00:00}，查询会把结束当天的数据整段漏掉，
     * 表现为「选了 10-01~10-31 却查不到 10-31 的办理」这种很难自查的偏差。
     */
    private String normalizeRangeEnd(String date) {
        if (date == null || date.isBlank()) {
            return null;
        }
        String v = date.trim();
        return v.length() <= 10 ? v + " 23:59:59" : v;
    }

    /**
     * 获取实例类型办理列表
     *
     * <p>20261017-chenweihua-核实：本方法<b>没有参数错位 bug</b>。调用方传
     * {@code (procId, startDate, endDate, me)}，与方法体实际使用的
     * {@code (procDefKey, startTime, endTime)} 恰好一一对应，查询
     * {@code findByProcKeyAndStartimeOrderByStartimeDesc(procDefKey, startTime, endTime)} 口径正确。
     *
     * <p>已删除的形参：原第 4 个形参 {@code status} 在方法体内<b>从未被使用</b>，调用方传进来的 {@code me}
     * 会被丢弃，因此不构成越权。这个多余形参已删除（方法为项目内部调用，全仓 3 处调用点同步改），
     * 避免调用方继续误以为它在按用户过滤。
     */
    public List<Map<String, Object>> getInstTypeDealList(String procDefKey, String startTime, String endTime) {
        log.info("获取实例类型办理列表: procDefKey={}, startTime={}, endTime={}", 
                procDefKey, startTime, endTime);
        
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