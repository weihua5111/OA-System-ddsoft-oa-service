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
import org.flowengine.workflow.infrastructure.workflow.mapper.MonitorStatMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstInfoMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstStepMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstTimingSubmitMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstCCMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.ProcInfoMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.ProcessOperateLogMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.MonitorStatPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstInfoPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstStepPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstTimingSubmitPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.ProcInfoPO;
import org.flowengine.workflow.infrastructure.workflow.mapper.FormDesignMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.FormDesignPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.ProcessOperateLogPO;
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
 * 流程监控应用服务
 * 
 * 开发时间：2026-09-05
 * 作者：chenweihua
 * 说明：此服务使用 CQRS 模式，包含大量跨表统计查询（9个Mapper），
 *       标记 @CQRSQueryService 注解以在架构测试中获得豁免
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Service
@RequiredArgsConstructor
@CQRSQueryService(reason = "包含大量跨表统计查询（9个Mapper），用于流程监控和数据分析，不适合简单的Repository端口抽象")
public class ProcessMonitorApplicationService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(ProcessMonitorApplicationService.class);

    private final MonitorStatMapper monitorStatMapper;
    private final InstInfoMapper instInfoMapper;
    private final InstStepMapper instStepMapper;
    private final InstTimingSubmitMapper instTimingSubmitMapper;
    private final InstCCMapper instCCMapper;
    private final ProcInfoMapper procInfoMapper;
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
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    /**
     * 分页查询监控统计
     */
    public List<MonitorStatVO> queryPage(ProcessMonitorQueryDTO query) {
        long startTime = System.currentTimeMillis();
        traceContext.newSpan("monitor:stat:query_page");

        try {
            log.info("查询监控统计: procDefKey={}, statDate={}", query.getProcDefKey(), query.getStatDate());

            var wrapper = new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<MonitorStatPO>();

            if (query.getProcDefKey() != null && !query.getProcDefKey().isBlank()) {
                wrapper.eq(MonitorStatPO::getProcDefKey, query.getProcDefKey());
            }
            if (query.getStatDate() != null && !query.getStatDate().isBlank()) {
                wrapper.eq(MonitorStatPO::getStatDate, query.getStatDate());
            }
            if (query.getStartDate() != null && !query.getStartDate().isBlank()) {
                wrapper.ge(MonitorStatPO::getStatDate, query.getStartDate());
            }
            if (query.getEndDate() != null && !query.getEndDate().isBlank()) {
                wrapper.le(MonitorStatPO::getStatDate, query.getEndDate());
            }

            wrapper.orderByDesc(MonitorStatPO::getStatDate);

            int offset = (query.getPageNum() - 1) * query.getPageSize();
            List<MonitorStatPO> poList = monitorStatMapper.selectPage(
                    new com.baomidou.mybatisplus.extension.plugins.pagination.Page<>(offset / query.getPageSize() + 1, query.getPageSize()),
                    wrapper
            ).getRecords();
            return WorkflowPOConverter.INSTANCE.toMonitorStatVOList(poList);
        } finally {
            long duration = System.currentTimeMillis() - startTime;
            flowMetrics.recordQueryDuration("monitor_stat_query_page", duration);
            log.debug("查询监控统计完成: duration={}ms", duration);
        }
    }

    /**
     * 分页查询监控统计（返回总数）
     */
    public Map<String, Object> queryPageResult(ProcessMonitorQueryDTO query) {
        var wrapper = new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<MonitorStatPO>();

        if (query.getProcDefKey() != null && !query.getProcDefKey().isBlank()) {
            wrapper.eq(MonitorStatPO::getProcDefKey, query.getProcDefKey());
        }
        if (query.getStatDate() != null && !query.getStatDate().isBlank()) {
            wrapper.eq(MonitorStatPO::getStatDate, query.getStatDate());
        }
        if (query.getStartDate() != null && !query.getStartDate().isBlank()) {
            wrapper.ge(MonitorStatPO::getStatDate, query.getStartDate());
        }
        if (query.getEndDate() != null && !query.getEndDate().isBlank()) {
            wrapper.le(MonitorStatPO::getStatDate, query.getEndDate());
        }
        wrapper.orderByDesc(MonitorStatPO::getStatDate);

        Page<MonitorStatPO> page = monitorStatMapper.selectPage(new Page<>(query.getPageNum(), query.getPageSize()), wrapper);
        List<MonitorStatVO> list = WorkflowPOConverter.INSTANCE.toMonitorStatVOList(page.getRecords());

        Map<String, Object> result = new HashMap<>();
        result.put("data", list);
        result.put("list", list);
        result.put("totalCount", page.getTotal());
        result.put("total", page.getTotal());
        result.put("pageNo", query.getPageNum());
        result.put("pageNum", query.getPageNum());
        result.put("pageSize", query.getPageSize());
        return result;
    }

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
        // 20260718-修复：fe_wf_operate_log 表无 del_flag/operator_name/operate_content 列
        // 1) 不再过滤 del_flag（操作日志表无该字段）
        // 2) 操作人模糊查询改用 operator 字段（账号），展示用姓名通过关联 sys_user 实现
        // 3) 内容模糊查询改用 comment 字段
        var wrapper = new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<ProcessOperateLogPO>();
        if (instId != null && !instId.isBlank()) {
            wrapper.eq(ProcessOperateLogPO::getProcessInstanceId, instId);
        }
        if (stepId != null && !stepId.isBlank()) {
            wrapper.eq(ProcessOperateLogPO::getStepInstanceId, stepId);
        }
        if (userName != null && !userName.isBlank()) {
            wrapper.like(ProcessOperateLogPO::getOperator, userName);
        }
        if (content != null && !content.isBlank()) {
            wrapper.like(ProcessOperateLogPO::getComment, content);
        }
        if (startDate != null && !startDate.isBlank()) {
            wrapper.ge(ProcessOperateLogPO::getCreateTime, startDate + " 00:00:00");
        }
        if (endDate != null && !endDate.isBlank()) {
            wrapper.le(ProcessOperateLogPO::getCreateTime, endDate + " 23:59:59");
        }

        wrapper.orderByDesc(ProcessOperateLogPO::getCreateTime);

        Page<ProcessOperateLogPO> page = processOperateLogMapper.selectPage(new Page<>(pageNo, pageSize), wrapper);

        List<Map<String, Object>> rows = page.getRecords().stream().map(po -> {
            // 20260718-修复：返回字段映射对齐 fe_wf_operate_log 真实列
            // - userName 映射 operator（账号；展示姓名需另通过 sys_user 关联，本接口先保留账号）
            // - content 映射 comment（操作内容/意见）
            // - operateType 映射 action（动作类型）
            // - operateTime 来自 operate_time
            Map<String, Object> row = new HashMap<>();
            row.put("id", po.getId());
            row.put("logId", po.getLogId());
            row.put("instId", po.getProcessInstanceId());
            row.put("stepId", po.getStepInstanceId());
            row.put("taskId", po.getTaskId());
            row.put("userName", po.getOperator());
            row.put("operator", po.getOperator());
            row.put("content", po.getComment());
            row.put("action", po.getAction());
            row.put("operateType", po.getAction());
            row.put("comment", po.getComment());
            row.put("approvalResult", po.getApprovalResult());
            row.put("beforeStatus", po.getBeforeStatus());
            row.put("afterStatus", po.getAfterStatus());
            row.put("ipAddress", po.getIpAddress());
            row.put("userAgent", po.getUserAgent());
            row.put("createDate", po.getCreateTime());
            row.put("operateTime", po.getOperateTime());
            row.put("createBy", po.getCreateBy());
            return row;
        }).toList();

        Map<String, Object> result = new HashMap<>();
        result.put("data", rows);
        result.put("list", rows);
        result.put("totalCount", page.getTotal());
        result.put("total", page.getTotal());
        result.put("pageNo", pageNo);
        result.put("pageNum", pageNo);
        result.put("pageSize", pageSize);
        return result;
    }

    /**
     * 根据统计日期查询
     */
    public List<MonitorStatVO> getByDate(String statDate) {
        log.info("根据日期查询统计: statDate={}", statDate);
        List<MonitorStatPO> poList = monitorStatMapper.selectByStatDate(statDate);
        return WorkflowPOConverter.INSTANCE.toMonitorStatVOList(poList);
    }

    /**
     * 根据流程定义Key查询
     */
    public List<MonitorStatVO> getByProcDefKey(String procDefKey) {
        log.info("根据流程Key查询统计: procDefKey={}", procDefKey);
        List<MonitorStatPO> poList = monitorStatMapper.selectByProcDefKey(procDefKey);
        return WorkflowPOConverter.INSTANCE.toMonitorStatVOList(poList);
    }

    /**
     * 根据日期范围查询
     */
    public List<MonitorStatVO> getByDateRange(String startDate, String endDate) {
        log.info("根据日期范围查询统计: startDate={}, endDate={}", startDate, endDate);
        List<MonitorStatPO> poList = monitorStatMapper.selectByDateRange(startDate, endDate);
        return WorkflowPOConverter.INSTANCE.toMonitorStatVOList(poList);
    }

    // ==================== 旧接口兼容方法 ====================

    /**
     * 获取待办已办数量
     */
    public Map<String, Object> countDoAndDeal(String userId, String procId) {
        log.info("获取待办已办数量: userId={}, procId={}", userId, procId);

        Map<String, Object> counts = new HashMap<>();

        try {
            long doNum;
            long dealNum;

            // 对齐旧端“用户维度待办/已办”口径：优先按步骤表统计当前用户实际待办/已办，
            // 避免用实例发起人(starter)统计导致数字偏离。
            if (userId != null && !userId.isBlank()) {
                doNum = instStepMapper.countTodoByDealUser(userId);
                dealNum = instStepMapper.countDoneByDealUser(userId);
            } else {
                doNum = instStepMapper.countByStatus(0);
                dealNum = instStepMapper.countByStatus(1);
            }

            // 若带流程定义过滤条件，则回落到实例范围统计并按状态过滤。
            if (procId != null && !procId.isBlank()) {
                var pendingWrapper = new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<InstInfoPO>();
                pendingWrapper.eq(InstInfoPO::getDeleteStatus, 0);
                pendingWrapper.eq(InstInfoPO::getProcId, procId);
                pendingWrapper.in(InstInfoPO::getStatus, 1, 2);
                if (userId != null && !userId.isBlank()) {
                    pendingWrapper.eq(InstInfoPO::getStarter, userId);
                }
                doNum = instInfoMapper.selectCount(pendingWrapper);

                var doneWrapper = new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<InstInfoPO>();
                doneWrapper.eq(InstInfoPO::getDeleteStatus, 0);
                doneWrapper.eq(InstInfoPO::getProcId, procId);
                doneWrapper.eq(InstInfoPO::getStatus, 3);
                if (userId != null && !userId.isBlank()) {
                    doneWrapper.eq(InstInfoPO::getStarter, userId);
                }
                dealNum = instInfoMapper.selectCount(doneWrapper);
            }

            // 说明：抄送数量改为真实统计，避免“固定0”导致已标100%模块出现口径漂移。
            long ccMyNum = userId != null && !userId.isBlank() ? instCCMapper.countCcToUserActive(userId) : 0;
            long myCcNum = userId != null && !userId.isBlank() ? instCCMapper.countCcFromUserActive(userId) : 0;

            counts.put("doNum", doNum);
            counts.put("dealNum", dealNum);
            counts.put("ccMyNum", ccMyNum);
            counts.put("myCcNum", myCcNum);

            log.info("获取待办已办数量完成: doNum={}, dealNum={}, ccMyNum={}", doNum, dealNum, ccMyNum);
        } catch (Exception e) {
            log.error("获取待办已办数量异常", e);
            counts.put("doNum", 0);
            counts.put("dealNum", 0);
            counts.put("ccMyNum", 0);
            counts.put("myCcNum", 0);
        }

        return counts;
    }

    public Map<String, Object> normalizeCountDoAndDeal(Map<String, Object> source) {
        Map<String, Object> result = new LinkedHashMap<>();
        long doNum = toLong(source.get("doNum"));
        long dealNum = toLong(source.get("dealNum"));
        long ccMyNum = toLong(source.get("ccMyNum"));
        long myCcNum = toLong(source.get("myCcNum"));
        result.put("doNum", doNum);
        result.put("dealNum", dealNum);
        result.put("ccMyNum", ccMyNum);
        result.put("myCcNum", myCcNum);
        result.put("todo", doNum);
        result.put("done", dealNum);
        result.put("copyToMe", ccMyNum);
        result.put("myCopy", myCcNum);
        result.put("total", doNum + dealNum + ccMyNum + myCcNum);
        return result;
    }

    private long toLong(Object value) {
        if (value instanceof Number number) {
            return number.longValue();
        }
        if (value == null) {
            return 0;
        }
        try {
            return Long.parseLong(value.toString());
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /**
     * 获取实例列表统计
     */
    public Map<String, Object> getInstListCounts(Map<String, Object> data, String userId) {
        log.info("获取实例列表统计: userId={}, data={}", userId, data);

        Map<String, Object> counts = new HashMap<>();

        try {
            String procId = data != null ? (String) data.get("procId") : null;
            Integer status = data != null ? (Integer) data.get("status") : null;

            // 总数
            var totalWrapper = new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<InstInfoPO>();
            totalWrapper.eq(InstInfoPO::getDeleteStatus, 0);
            if (userId != null && !userId.isBlank()) {
                totalWrapper.eq(InstInfoPO::getStarter, userId);
            }
            if (procId != null && !procId.isBlank()) {
                totalWrapper.eq(InstInfoPO::getProcId, procId);
            }
            long total = instInfoMapper.selectCount(totalWrapper);

            // 待处理数量
            var pendingWrapper = new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<InstInfoPO>();
            pendingWrapper.eq(InstInfoPO::getDeleteStatus, 0);
            pendingWrapper.in(InstInfoPO::getStatus, 1, 2);
            if (userId != null && !userId.isBlank()) {
                pendingWrapper.eq(InstInfoPO::getStarter, userId);
            }
            if (procId != null && !procId.isBlank()) {
                pendingWrapper.eq(InstInfoPO::getProcId, procId);
            }
            long pending = instInfoMapper.selectCount(pendingWrapper);

            // 已完成数量
            var completedWrapper = new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<InstInfoPO>();
            completedWrapper.eq(InstInfoPO::getDeleteStatus, 0);
            completedWrapper.eq(InstInfoPO::getStatus, 3);
            if (userId != null && !userId.isBlank()) {
                completedWrapper.eq(InstInfoPO::getStarter, userId);
            }
            if (procId != null && !procId.isBlank()) {
                completedWrapper.eq(InstInfoPO::getProcId, procId);
            }
            long completed = instInfoMapper.selectCount(completedWrapper);

            counts.put("total", total);
            counts.put("pending", pending);
            counts.put("completed", completed);

            log.info("获取实例列表统计完成: total={}, pending={}, completed={}", total, pending, completed);
        } catch (Exception e) {
            log.error("获取实例列表统计异常", e);
            counts.put("total", 0);
            counts.put("pending", 0);
            counts.put("completed", 0);
        }

        return counts;
    }

    // ==================== 统计图表方法：2.11 流程分类与统计）====================

    /**
     * 获取柱状图数据-各流程定义使用次数（旧接口兼容）
     */
    public List<Map<String, Object>> getHistogramData(String me) {
        log.info("获取柱状图数据（旧接口）: me={}", me);
        List<HistogramDataVO> voList = getHistogramData(null, null, me);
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
     * 获取饼图数据 - 各状态流程实例占比（旧接口兼容）
     */
    public List<Map<String, Object>> getPieChartData(String me) {
        log.info("获取饼图数据（旧接口）: me={}", me);
        List<PieChartDataVO> voList = getPieChartData(null, null, me);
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
     * 获取时间线
     */
    public List<Map<String, Object>> getTimeline(String instId) {
        log.info("获取时间线: instId={}", instId);

        if (instId == null || instId.isBlank()) {
            return Collections.emptyList();
        }

        var wrapper = new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<InstStepPO>()
                .eq(InstStepPO::getInstId, instId)
                .eq(InstStepPO::getDelFlag, 0)
                .orderByAsc(InstStepPO::getSortNo)
                .orderByAsc(InstStepPO::getReceiveTime);

        List<InstStepPO> steps = instStepMapper.selectList(wrapper);
        List<Map<String, Object>> timeline = new ArrayList<>();

        for (InstStepPO step : steps) {
            Map<String, Object> node = new HashMap<>();
            node.put("instId", step.getInstId());
            node.put("stepId", step.getStepId());
            node.put("stepName", step.getStepName());
            node.put("receiveTime", step.getReceiveTime());
            node.put("dealTime", step.getDealTime());
            node.put("dealUser", step.getDealUser());

            // 迁移兼容：旧端时间线依赖状态字段区分“待处理/已处理”，这里按 dealTime 是否为空统一收口。
            node.put("status", step.getDealTime() == null ? "PENDING" : "DONE");
            timeline.add(node);
        }

        return timeline;
    }

    /**
     * 获取流程日志列表
     * 对应系统：/process/getFlowLogList
     *
     * @param userName  操作人名称（可选）
     * @param content   操作内容关键字（可选）
     * @param startDate 开始日期（可选）
     * @param endDate   结束日期（可选）
     * @param pageNo    页码
     * @param pageSize  每页数量
     * @return 流程日志分页列表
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
                        record.put("operateTime", log.getOperateTime());
                        record.put("createTime", log.getCreateTime());
                        record.put("ipAddress", log.getIpAddress());
                        record.put("userAgent", log.getUserAgent());
                        record.put("extraData", log.getExtraData());
                        record.put("createBy", log.getCreateBy());
                        return record;
                    })
                    .toList();

            result.put("records", records);
            result.put("total", resultPage.getTotal());
            result.put("pageNum", resultPage.getCurrent());
            result.put("pageSize", resultPage.getSize());
            result.put("pages", resultPage.getPages());
            result.put("success", true);

            log.info("获取流程日志列表完成: total={}", resultPage.getTotal());
        } catch (Exception e) {
            log.error("获取流程日志列表异常", e);
            result.put("records", List.of());
            result.put("total", 0);
            result.put("success", false);
            result.put("error", e.getMessage());
        }

        return result;
    }

    /**
     * 添加操作日志
     * 对应系统：/process/addOperateLog
     *
     * 注意：方法自身不抛事务异常，日志写入失败不影响主业务。
     *
     * @param data   操作日志数据
     * @param userId 操作人ID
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
     * 对应系统：/process/getOperateLogList
     *
     * @param instId 流程实例ID
     * @param stepId 步骤ID（可选）
     * @return 操作日志列表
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

            // 转换为前端需要的格式
            for (ProcessOperateLogPO log : logList) {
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
                record.put("action", log.getAction());
                record.put("comment", log.getComment());
                record.put("approvalResult", log.getApprovalResult());
                record.put("beforeStatus", log.getBeforeStatus());
                record.put("afterStatus", log.getAfterStatus());
                record.put("operateTime", log.getOperateTime());
                record.put("createTime", log.getCreateTime());
                record.put("ipAddress", log.getIpAddress());
                record.put("userAgent", log.getUserAgent());
                record.put("extraData", log.getExtraData());
                record.put("createBy", log.getCreateBy());
                result.add(record);
            }

            log.info("获取操作日志列表完成: instId={}, count={}", instId, result.size());
        } catch (Exception e) {
            log.error("获取操作日志列表异常", e);
        }

        return result;
    }

    /**
     * 获取报表值
     */
    public Map<String, Object> getReportValue(Map<String, Object> data) {
        log.info("获取报表值: {}", data);
        return new HashMap<>();
    }

    /**
     * 导出流程数据
     */
    public byte[] exportFlowData(Map<String, Object> data) {
        log.info("导出流程数据: {}", data);
        return new byte[0];
    }

    // ==================== 新增统计方法 ====================

    /**
     * 监控启动流程 - 统计流程启动情况
     */
    @Cacheable(value = "monitor:start", key = "#procId + ':' + #startDate + ':' + #endDate", unless = "#result == null")
    public Map<String, Object> monitorStartProcess(String procId, String startDate, String endDate, String me) {
        log.info("监控启动流程: procId={}, startDate={}, endDate={}, me={}", procId, startDate, endDate, me);

        Map<String, Object> result = new HashMap<>();

        try {
            // 构建查询条件
            var wrapper = new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<InstInfoPO>();
            wrapper.eq(InstInfoPO::getDeleteStatus, 0);

            if (procId != null && !procId.isBlank()) {
                wrapper.eq(InstInfoPO::getProcId, procId);
            }

            // 时间范围过滤
            if (startDate != null && !startDate.isBlank()) {
                LocalDateTime startDateTime = LocalDateTime.parse(startDate + " 00:00:00",
                        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
                wrapper.ge(InstInfoPO::getStartime, startDateTime);
            }
            if (endDate != null && !endDate.isBlank()) {
                LocalDateTime endDateTime = LocalDateTime.parse(endDate + " 23:59:59",
                        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
                wrapper.le(InstInfoPO::getStartime, endDateTime);
            }

            // 查询总数
            long totalCount = instInfoMapper.selectCount(wrapper);

            // 按日期分组统计
            List<InstInfoPO> instList = instInfoMapper.selectList(wrapper);
            Map<String, Long> dailyCount = instList.stream()
                    .filter(inst -> inst.getStartime() != null)
                    .collect(Collectors.groupingBy(
                            inst -> inst.getStartime().toLocalDate().toString(),
                            Collectors.counting()
                    ));

            // 统计趋势（最近7天）
            Map<String, Long> trend = new LinkedHashMap<>();
            LocalDate today = LocalDate.now();
            for (int i = 6; i >= 0; i--) {
                String dateStr = today.minusDays(i).toString();
                trend.put(dateStr, dailyCount.getOrDefault(dateStr, 0L));
            }

            result.put("totalCount", totalCount);
            result.put("dailyCount", dailyCount);
            result.put("trend", trend);
            result.put("avgPerDay", totalCount > 0 ? (double) totalCount / 7 : 0);
            result.put("success", true);

            log.info("监控启动流程完成: totalCount={}", totalCount);
        } catch (Exception e) {
            log.error("监控启动流程异常", e);
            result.put("totalCount", 0);
            result.put("dailyCount", new HashMap<>());
            result.put("trend", new LinkedHashMap<>());
            result.put("success", false);
            result.put("error", e.getMessage());
        }

        return result;
    }

    /**
     * 统计自己实例百分比
     */
    public Map<String, Object> countOneselfInstPercentage(String me) {
        log.info("统计自己实例百分比: me={}", me);

        Map<String, Object> result = new HashMap<>();

        try {
            // 获取总实例数
            var totalWrapper = new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<InstInfoPO>();
            totalWrapper.eq(InstInfoPO::getDeleteStatus, 0);
            long totalCount = instInfoMapper.selectCount(totalWrapper);

            // 获取自己实例数
            long selfCount = 0;
            if (me != null && !me.isBlank()) {
                var selfWrapper = new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<InstInfoPO>();
                selfWrapper.eq(InstInfoPO::getDeleteStatus, 0);
                selfWrapper.eq(InstInfoPO::getStarter, me);
                selfCount = instInfoMapper.selectCount(selfWrapper);
            }

            double percentage = totalCount > 0 ? (double) selfCount / totalCount * 100 : 0;

            result.put("total", totalCount);
            result.put("self", selfCount);
            result.put("percentage", Math.round(percentage * 100.0) / 100.0);
            result.put("success", true);

            log.info("统计自己实例百分比完成: total={}, self={}, percentage={}%", totalCount, selfCount, percentage);
        } catch (Exception e) {
            log.error("统计自己实例百分比异常", e);
            result.put("total", 0);
            result.put("self", 0);
            result.put("percentage", 0);
            result.put("success", false);
        }

        return result;
    }

    /**
     * 统计申请办理数量
     */
    public Map<String, Object> countApplicationDoInstNum(String me, String procId) {
        log.info("统计申请办理数量: me={}, procId={}", me, procId);

        Map<String, Object> result = new HashMap<>();

        try {
            // 统计申请数量
            var applyWrapper = new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<InstInfoPO>();
            applyWrapper.eq(InstInfoPO::getDeleteStatus, 0);
            applyWrapper.eq(InstInfoPO::getStatus, 1); // 申请状态
            if (me != null && !me.isBlank()) {
                applyWrapper.eq(InstInfoPO::getStarter, me);
            }
            if (procId != null && !procId.isBlank()) {
                applyWrapper.eq(InstInfoPO::getProcId, procId);
            }
            long applicationNum = instInfoMapper.selectCount(applyWrapper);

            // 统计已办理数量
            var doneWrapper = new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<InstInfoPO>();
            doneWrapper.eq(InstInfoPO::getDeleteStatus, 0);
            doneWrapper.eq(InstInfoPO::getStatus, 3); // 已办结状态
            if (me != null && !me.isBlank()) {
                doneWrapper.eq(InstInfoPO::getStarter, me);
            }
            if (procId != null && !procId.isBlank()) {
                doneWrapper.eq(InstInfoPO::getProcId, procId);
            }
            long doneNum = instInfoMapper.selectCount(doneWrapper);

            result.put("applicationNum", applicationNum);
            result.put("doneNum", doneNum);
            result.put("total", applicationNum + doneNum);
            result.put("success", true);

            log.info("统计申请办理数量完成: applicationNum={}, doneNum={}", applicationNum, doneNum);
        } catch (Exception e) {
            log.error("统计申请办理数量异常", e);
            result.put("applicationNum", 0);
            result.put("doneNum", 0);
            result.put("total", 0);
            result.put("success", false);
        }

        return result;
    }

    // ==================== 分类树方法 ====================

    /**
     * 获取流程分类树
     */
    public List<Map<String, Object>> getCategoryTree() {
        log.info("获取流程分类树");
        List<ProcInfoPO> procList = procInfoMapper.selectAllActive();
        return buildCategoryTree(procList, false);
    }

    /**
     * 获取监控分类树
     */
    public List<Map<String, Object>> getMonitorCategoryTree() {
        log.info("获取监控分类树");
        List<ProcInfoPO> procList = procInfoMapper.selectAllActive();
        return buildCategoryTree(procList, true);
    }

    /**
     * 获取分类实例树
     */
    public List<Map<String, Object>> getCategoryInstTree(String categoryId) {
        log.info("获取分类实例树: categoryId={}", categoryId);
        List<ProcInfoPO> procList = filterByCategory(procInfoMapper.selectAllActive(), categoryId);
        return buildInstTree(procList);
    }

    /**
     * 获取分类申请树
     */
    public List<Map<String, Object>> getCategoryApplyTree(String categoryId) {
        log.info("获取分类申请树: categoryId={}", categoryId);
        List<ProcInfoPO> procList = filterByCategory(procInfoMapper.selectAllActive(), categoryId);
        return buildInstTree(procList);
    }

    /**
     * 获取分类部署树
     */
    public List<Map<String, Object>> getCategoryDeployTree(String categoryId) {
        log.info("获取分类部署树: categoryId={}", categoryId);
        List<ProcInfoPO> procList = filterByCategory(procInfoMapper.selectAllActive(), categoryId);
        return buildCategoryTree(procList, false);
    }

    /**
     * 获取所有流程分类树
     */
    public List<Map<String, Object>> getCategoryAllFlowTree() {
        log.info("获取所有流程分类树");
        return buildCategoryTree(procInfoMapper.selectAllActive(), false);
    }

    /**
     * 删除分类
     */
    public void deleteCategory(Long id) {
        log.info("删除分类: id={}", id);
        throw new org.flowengine.workflow.domain.service.WorkflowBusinessException("流程分类删除需通过分类管理模块执行");
    }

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
     * 获取月度工作数据
     */
    public Map<String, Object> getMonthlyWorkData(Integer year, Integer month) {
        log.info("获取月度工作数据: year={}, month={}", year, month);
        Map<String, Object> result = new HashMap<>();

        try {
            // 默认当前年月
            LocalDate now = LocalDate.now();
            if (year == null) year = now.getYear();
            if (month == null) month = now.getMonthValue();

            // 构建月份时间范围
            LocalDate startDate = LocalDate.of(year, month, 1);
            LocalDate endDate = startDate.plusMonths(1).minusDays(1);

            var wrapper = new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<InstInfoPO>();
            wrapper.eq(InstInfoPO::getDeleteStatus, 0);
            wrapper.ge(InstInfoPO::getStartime, startDate.atStartOfDay());
            wrapper.le(InstInfoPO::getStartime, endDate.atTime(23, 59, 59));

            List<InstInfoPO> instList = instInfoMapper.selectList(wrapper);

            // 按日统计
            Map<Integer, Long> dailyCount = instList.stream()
                    .filter(inst -> inst.getStartime() != null)
                    .collect(Collectors.groupingBy(
                            inst -> inst.getStartime().getDayOfMonth(),
                            Collectors.counting()
                    ));

            // 生成完整日期数据
            List<Map<String, Object>> dailyData = new ArrayList<>();
            for (int day = 1; day <= endDate.getDayOfMonth(); day++) {
                Map<String, Object> dayData = new HashMap<>();
                dayData.put("date", String.format("%04d-%02d-%02d", year, month, day));
                dayData.put("count", dailyCount.getOrDefault(day, 0L));
                dailyData.add(dayData);
            }

            result.put("year", year);
            result.put("month", month);
            result.put("totalCount", instList.size());
            result.put("dailyData", dailyData);
            result.put("avgPerDay", instList.size() / (double) endDate.getDayOfMonth());
        } catch (Exception e) {
            log.error("获取月度工作数据异常", e);
            result.put("year", year);
            result.put("month", month);
            result.put("totalCount", 0);
            result.put("dailyData", List.of());
            result.put("avgPerDay", 0.0);
        }

        return result;
    }

    // ==================== 2.11 流程分类与统计实现 ====================

    /**
     * 获取柱状图统计数据-各流程定义使用次数
     *
     * @param startDate 开始日期
     * @param endDate   结束日期
     * @param me        当前用户ID
     * @return 柱状图数据列表
     */
    @Cacheable(value = "monitor:histogram", key = "#startDate + ':' + #endDate", unless = "#result == null || #result.isEmpty()")
    public List<HistogramDataVO> getHistogramData(String startDate, String endDate, String me) {
        log.info("获取柱状图数据: startDate={}, endDate={}, me={}", startDate, endDate, me);

        List<HistogramDataVO> result = new ArrayList<>();

        try {
            LocalDateTime start = parseDate(startDate);
            LocalDateTime end = parseDateEnd(endDate);

            List<Map<String, Object>> rawData = instInfoMapper.countGroupByProcDefForHistogram(start, end, 20);

            for (Map<String, Object> row : rawData) {
                String procDefId = row.get("procdefid") != null ? row.get("procdefid").toString() : "";
                String procDefName = row.get("procdefname") != null ? row.get("procdefname").toString() : "未知流程";
                Long count = row.get("count") != null ? ((Number) row.get("count")).longValue() : 0L;

                result.add(new HistogramDataVO(procDefId, procDefName, count));
            }

            log.info("获取柱状图数据完成: 共{}条", result.size());
        } catch (Exception e) {
            log.error("获取柱状图数据异常", e);
        }

        return result;
    }

    /**
     * 获取饼图统计数据 - 各状态流程实例占比
     *
     * @param startDate 开始日期
     * @param endDate   结束日期
     * @param me        当前用户ID
     * @return 饼图数据列表
     */
    @Cacheable(value = "monitor:piechart", key = "#startDate + ':' + #endDate", unless = "#result == null || #result.isEmpty()")
    public List<PieChartDataVO> getPieChartData(String startDate, String endDate, String me) {
        log.info("获取饼图数据: startDate={}, endDate={}, me={}", startDate, endDate, me);

        List<PieChartDataVO> result = new ArrayList<>();

        try {
            LocalDateTime start = parseDate(startDate);
            LocalDateTime end = parseDateEnd(endDate);

            List<Map<String, Object>> rawData = instInfoMapper.countGroupByStatusForPieChart(start, end);

            // 状态映射
            Map<Integer, String> statusNames = Map.of(
                    1, "申请",
                    2, "执行中",
                    3, "已办结",
                    4, "已驳回",
                    5, "已撤回"
            );

            for (Map<String, Object> row : rawData) {
                Integer status = row.get("status") != null ? ((Number) row.get("status")).intValue() : 0;
                String statusName = statusNames.getOrDefault(status, "未知");
                Long count = row.get("count") != null ? ((Number) row.get("count")).longValue() : 0L;
                Double percentage = row.get("percentage") != null ? ((Number) row.get("percentage")).doubleValue() : 0.0;

                result.add(new PieChartDataVO(status, statusName, count, percentage));
            }

            log.info("获取饼图数据完成: 共{}条", result.size());
        } catch (Exception e) {
            log.error("获取饼图数据异常", e);
        }

        return result;
    }

    /**
     * 获取月度工作统计数据 - 每个月的工作量统计
     *
     * @param startDate 开始日期
     * @param endDate   结束日期
     * @return 月度统计数据列表
     */
    @Cacheable(value = "monitor:monthly", key = "#startDate + ':' + #endDate", unless = "#result == null || #result.isEmpty()")
    public List<MonthlyWorkDataVO> getMonthlyWorkData(String startDate, String endDate) {
        log.info("获取月度工作数据: startDate={}, endDate={}", startDate, endDate);

        List<MonthlyWorkDataVO> result = new ArrayList<>();

        try {
            LocalDateTime start = parseDate(startDate);
            LocalDateTime end = parseDateEnd(endDate);

            // 查询发起数和已办结数
            List<Map<String, Object>> rawData = instInfoMapper.countMonthlyWorkData(start, end);

            // 查询已办理数
            List<Map<String, Object>> handledData = instInfoMapper.countMonthlyHandledData(start, end);
            Map<String, Long> handledMap = handledData.stream()
                    .collect(Collectors.toMap(
                            row -> row.get("month") != null ? row.get("month").toString() : "",
                            row -> row.get("handled") != null ? ((Number) row.get("handled")).longValue() : 0L,
                            (v1, v2) -> v1
                    ));

            for (Map<String, Object> row : rawData) {
                String month = row.get("month") != null ? row.get("month").toString() : "";
                Long started = row.get("started") != null ? ((Number) row.get("started")).longValue() : 0L;
                Long completed = row.get("completed") != null ? ((Number) row.get("completed")).longValue() : 0L;
                Long handled = handledMap.getOrDefault(month, 0L);

                result.add(new MonthlyWorkDataVO(month, started, handled, completed));
            }

            log.info("获取月度工作数据完成: 共{}条", result.size());
        } catch (Exception e) {
            log.error("获取月度工作数据异常", e);
        }

        return result;
    }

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

    // ==================== BI监控统计新增方法 ====================

    /**
     * 统计步骤办理数量
     * 按步骤统计办理数量
     *
     * @param procId 流程定义ID（可选）
     * @param startDate 开始日期（可选）
     * @param endDate 结束日期（可选）
     * @param me 当前用户ID（可选）
     * @return 步骤办理统计数据
     */
    public Map<String, Object> countInstStepDealNum(String procId, String startDate, String endDate, String me) {
        log.info("统计步骤办理数量: procId={}, startDate={}, endDate={}, me={}", procId, startDate, endDate, me);

        Map<String, Object> result = new HashMap<>();

        try {
            LocalDateTime start = parseDate(startDate);
            LocalDateTime end = parseDateEnd(endDate);

            var wrapper = new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<InstStepPO>();
            wrapper.eq(InstStepPO::getDelFlag, 0);
            wrapper.ge(InstStepPO::getReceiveTime, start);
            wrapper.le(InstStepPO::getReceiveTime, end);

            if (procId != null && !procId.isBlank()) {
                wrapper.eq(InstStepPO::getProcId, procId);
            }

            List<InstStepPO> stepList = instStepMapper.selectList(wrapper);

            // 按步骤分组统计
            Map<String, Long> stepDealCount = stepList.stream()
                    .filter(step -> step.getStepName() != null)
                    .collect(Collectors.groupingBy(
                            InstStepPO::getStepName,
                            Collectors.counting()
                    ));

            // 统计总办理数
            long totalDealNum = stepList.size();

            // 统计已处理数
            long processedNum = stepList.stream()
                    .filter(step -> step.getDealTime() != null)
                    .count();

            // 计算平均处理时间
            double avgProcessTime = 0;
            List<Long> processTimes = stepList.stream()
                    .filter(step -> step.getReceiveTime() != null && step.getDealTime() != null)
                    .map(step -> java.time.Duration.between(step.getReceiveTime(), step.getDealTime()).toMinutes())
                    .toList();

            if (!processTimes.isEmpty()) {
                avgProcessTime = processTimes.stream()
                        .mapToLong(Long::longValue)
                        .average()
                        .orElse(0);
            }

            result.put("totalDealNum", totalDealNum);
            result.put("processedNum", processedNum);
            result.put("pendingNum", totalDealNum - processedNum);
            result.put("avgProcessTimeMinutes", Math.round(avgProcessTime * 100.0) / 100.0);
            result.put("stepDealCount", stepDealCount);
            result.put("success", true);

            log.info("统计步骤办理数量完成: totalDealNum={}, processedNum={}", totalDealNum, processedNum);
        } catch (Exception e) {
            log.error("统计步骤办理数量异常", e);
            result.put("totalDealNum", 0);
            result.put("processedNum", 0);
            result.put("pendingNum", 0);
            result.put("avgProcessTimeMinutes", 0);
            result.put("stepDealCount", new HashMap<>());
            result.put("success", false);
            result.put("error", e.getMessage());
        }

        return result;
    }

    /**
     * 获取类型办理列表
     * 按流程类型统计办理情况
     *
     * @param procId 流程定义ID（可选）
     * @param startDate 开始日期（可选）
     * @param endDate 结束日期（可选）
     * @param me 当前用户ID（可选）
     * @return 类型办理列表
     */
    public List<Map<String, Object>> getInstTypeDealList(String procId, String startDate, String endDate, String me) {
        log.info("获取类型办理列表: procId={}, startDate={}, endDate={}, me={}", procId, startDate, endDate, me);

        List<Map<String, Object>> result = new ArrayList<>();

        try {
            LocalDateTime start = parseDate(startDate);
            LocalDateTime end = parseDateEnd(endDate);

            var wrapper = new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<InstInfoPO>();
            wrapper.eq(InstInfoPO::getDeleteStatus, 0);
            wrapper.ge(InstInfoPO::getStartime, start);
            wrapper.le(InstInfoPO::getStartime, end);

            if (procId != null && !procId.isBlank()) {
                wrapper.eq(InstInfoPO::getProcId, procId);
            }

            List<InstInfoPO> instList = instInfoMapper.selectList(wrapper);

            // 按流程分组统计
            Map<String, List<InstInfoPO>> groupByProc = instList.stream()
                    .filter(inst -> inst.getProcId() != null)
                    .collect(Collectors.groupingBy(InstInfoPO::getProcId));

            for (Map.Entry<String, List<InstInfoPO>> entry : groupByProc.entrySet()) {
                String procIdKey = entry.getKey();
                List<InstInfoPO> insts = entry.getValue();

                Map<String, Object> typeData = new HashMap<>();
                typeData.put("procId", procIdKey);
                typeData.put("procName", insts.get(0).getProcessName());
                typeData.put("totalCount", insts.size());

                // 统计各状态数量
                long applyingCount = insts.stream().filter(i -> i.getStatus() != null && i.getStatus() == 1).count();
                long runningCount = insts.stream().filter(i -> i.getStatus() != null && i.getStatus() == 2).count();
                long completedCount = insts.stream().filter(i -> i.getStatus() != null && i.getStatus() == 3).count();
                long rejectedCount = insts.stream().filter(i -> i.getStatus() != null && i.getStatus() == 4).count();
                long withdrawnCount = insts.stream().filter(i -> i.getStatus() != null && i.getStatus() == 5).count();

                typeData.put("applyingCount", applyingCount);
                typeData.put("runningCount", runningCount);
                typeData.put("completedCount", completedCount);
                typeData.put("rejectedCount", rejectedCount);
                typeData.put("withdrawnCount", withdrawnCount);

                result.add(typeData);
            }

            // 按总数降序排序
            result.sort((a, b) -> Long.compare(
                    (Long) b.getOrDefault("totalCount", 0L),
                    (Long) a.getOrDefault("totalCount", 0L)
            ));

            log.info("获取类型办理列表完成: 共{}种流程类型", result.size());
        } catch (Exception e) {
            log.error("获取类型办理列表异常", e);
        }

        return result;
    }

    /**
     * 获取步骤办理信息
     * 获取指定步骤的办理统计信息
     *
     * @param procId 流程定义ID
     * @param stepId 步骤ID（可选）
     * @param startDate 开始日期（可选）
     * @param endDate 结束日期（可选）
     * @return 步骤办理信息
     */
    public Map<String, Object> getInstStepDealInfo(String procId, String stepId, String startDate, String endDate) {
        log.info("获取步骤办理信息: procId={}, stepId={}, startDate={}, endDate={}", procId, stepId, startDate, endDate);

        Map<String, Object> result = new HashMap<>();

        try {
            LocalDateTime start = parseDate(startDate);
            LocalDateTime end = parseDateEnd(endDate);

            var wrapper = new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<InstStepPO>();
            wrapper.eq(InstStepPO::getDelFlag, 0);
            wrapper.ge(InstStepPO::getReceiveTime, start);
            wrapper.le(InstStepPO::getReceiveTime, end);

            if (procId != null && !procId.isBlank()) {
                wrapper.eq(InstStepPO::getProcId, procId);
            }
            if (stepId != null && !stepId.isBlank()) {
                wrapper.eq(InstStepPO::getStepId, stepId);
            }

            List<InstStepPO> stepList = instStepMapper.selectList(wrapper);

            // 统计基本信息
            long totalCount = stepList.size();
            long handledCount = stepList.stream().filter(s -> s.getDealTime() != null).count();
            long pendingCount = totalCount - handledCount;

            // 统计各办理人处理数量
            Map<String, Long> dealUserCount = stepList.stream()
                    .filter(s -> s.getDealUser() != null)
                    .collect(Collectors.groupingBy(
                            InstStepPO::getDealUser,
                            Collectors.counting()
                    ));

            // 计算处理时间统计
            List<Long> processMinutes = stepList.stream()
                    .filter(s -> s.getReceiveTime() != null && s.getDealTime() != null)
                    .map(s -> java.time.Duration.between(s.getReceiveTime(), s.getDealTime()).toMinutes())
                    .toList();

            Map<String, Object> processTimeStats = new HashMap<>();
            if (!processMinutes.isEmpty()) {
                processTimeStats.put("min", processMinutes.stream().mapToLong(Long::longValue).min().orElse(0));
                processTimeStats.put("max", processMinutes.stream().mapToLong(Long::longValue).max().orElse(0));
                processTimeStats.put("avg", processMinutes.stream().mapToLong(Long::longValue).average().orElse(0));
                processTimeStats.put("total", processMinutes.stream().mapToLong(Long::longValue).sum());
            } else {
                processTimeStats.put("min", 0);
                processTimeStats.put("max", 0);
                processTimeStats.put("avg", 0);
                processTimeStats.put("total", 0);
            }

            result.put("procId", procId);
            result.put("stepId", stepId);
            result.put("totalCount", totalCount);
            result.put("handledCount", handledCount);
            result.put("pendingCount", pendingCount);
            result.put("dealUserCount", dealUserCount);
            result.put("processTimeStats", processTimeStats);
            result.put("success", true);

            log.info("获取步骤办理信息完成: procId={}, totalCount={}, handledCount={}", procId, totalCount, handledCount);
        } catch (Exception e) {
            log.error("获取步骤办理信息异常", e);
            result.put("procId", procId);
            result.put("stepId", stepId);
            result.put("totalCount", 0);
            result.put("handledCount", 0);
            result.put("pendingCount", 0);
            result.put("dealUserCount", new HashMap<>());
            result.put("processTimeStats", new HashMap<>());
            result.put("success", false);
            result.put("error", e.getMessage());
        }

        return result;
    }

    // ==================== 定时提交管理方法 ====================

    private static final String TIMING_SUBMIT_KEY = "flowengine:timing:submit:";

    /**
     * 删除定时提交
     * 兼容旧接口：/process/deleteInstTimingSubmit
     *
     * @param instId 流程实例ID
     * @param me 当前用户ID（可选，用于权限验证）
     * @return 是否删除成功
     */
    @org.springframework.transaction.annotation.Transactional(rollbackFor = Exception.class)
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

        // 兼容旧端删除语义：缓存或数据库任一层删除/取消成功即视为成功，双0时按“记录不存在”失败处理。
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
     * 兼容旧接口
     *
     * @param instId 流程实例ID
     * @return 定时提交记录列表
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
     * 用于定时任务扫描执行
     *
     * @return 待执行记录列表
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

    // ==================== 表单设计统计图表方法 ====================

    /**
     * 获取表单设计统计数据
     * 兼容旧接口：/procate/formFormdesignChart
     *
     * @param startDate 开始日期（可选）
     * @param endDate 结束日期（可选）
     * @return 表单设计统计数据，包括图表所需数据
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
     * 统计表单在各流程中的使用情况
     *
     * @param formId 表单ID（可选）
     * @return 表单使用统计数据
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

    private List<ProcInfoPO> filterByCategory(List<ProcInfoPO> procList, String categoryId) {
        if (categoryId == null || categoryId.isBlank()) {
            return procList;
        }
        return procList.stream()
                .filter(proc -> proc.getCateid() != null && categoryId.equals(String.valueOf(proc.getCateid())))
                .toList();
    }

    private List<Map<String, Object>> buildCategoryTree(List<ProcInfoPO> procList, boolean includeCount) {
        Map<Long, List<ProcInfoPO>> grouped = procList.stream()
                .collect(Collectors.groupingBy(proc -> proc.getCateid() == null ? 0L : proc.getCateid()));

        List<Map<String, Object>> tree = new ArrayList<>();
        for (Map.Entry<Long, List<ProcInfoPO>> entry : grouped.entrySet()) {
            Map<String, Object> node = new HashMap<>();
            Long cateId = entry.getKey();
            String cateName = cateId == 0L ? "未分类" : "分类" + cateId;

            node.put("id", String.valueOf(cateId));
            node.put("cateId", cateId);
            node.put("name", cateName);
            node.put("label", cateName);
            if (includeCount) {
                node.put("count", entry.getValue().size());
            }

            List<Map<String, Object>> children = entry.getValue().stream().map(proc -> {
                Map<String, Object> child = new HashMap<>();
                child.put("id", proc.getProcId());
                child.put("procId", proc.getProcId());
                child.put("procKey", proc.getProcKey());
                child.put("name", proc.getName());
                child.put("label", proc.getName());
                child.put("version", proc.getVersion());
                return child;
            }).toList();
            node.put("children", children);
            tree.add(node);
        }

        tree.sort(Comparator.comparing(o -> String.valueOf(o.get("cateId"))));
        return tree;
    }

    private List<Map<String, Object>> buildInstTree(List<ProcInfoPO> procList) {
        List<Map<String, Object>> tree = new ArrayList<>();
        for (ProcInfoPO proc : procList) {
            Map<String, Object> procNode = new HashMap<>();
            procNode.put("id", proc.getProcId());
            procNode.put("procId", proc.getProcId());
            procNode.put("name", proc.getName());
            procNode.put("label", proc.getName());

            var wrapper = new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<InstInfoPO>()
                    .eq(InstInfoPO::getDeleteStatus, 0)
                    .eq(InstInfoPO::getProcId, proc.getProcId())
                    .orderByDesc(InstInfoPO::getStartime)
                    .last("LIMIT 20");
            List<InstInfoPO> instList = instInfoMapper.selectList(wrapper);

            // 迁移兼容：旧端分类树通常只展示最近一批实例，限制20条避免树形接口被大实例量拖慢。
            List<Map<String, Object>> children = instList.stream().map(inst -> {
                Map<String, Object> child = new HashMap<>();
                child.put("id", inst.getInstId());
                child.put("instId", inst.getInstId());
                child.put("name", inst.getName());
                child.put("label", inst.getName());
                child.put("starter", inst.getStarter());
                child.put("status", inst.getStatus());
                child.put("startime", inst.getStartime());
                return child;
            }).toList();

            procNode.put("children", children);
            tree.add(procNode);
        }
        return tree;
    }

    private long countFormFields(FormDesignPO form) {
        String json = form.getJson();
        if (json == null || json.isBlank()) {
            return 0L;
        }
        try {
            JsonNode root = OBJECT_MAPPER.readTree(json);
            JsonNode components = root.get("components");
            if (components != null && components.isArray()) {
                return components.size();
            }
            JsonNode fields = root.get("fields");
            if (fields != null && fields.isArray()) {
                return fields.size();
            }
        } catch (Exception ex) {
            log.debug("解析表单字段数量失败: formId={}", form.getId(), ex);
        }
        return 0L;
    }
}
