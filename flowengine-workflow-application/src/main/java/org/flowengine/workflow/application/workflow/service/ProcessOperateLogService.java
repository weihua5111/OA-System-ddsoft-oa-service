package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.application.workflow.annotation.CQRSQueryService;
import org.flowengine.workflow.application.workflow.dto.OperateLogQueryDTO;
import org.flowengine.workflow.domain.model.instance.ProcessOperateLog;
import org.flowengine.workflow.domain.repository.ProcessOperateLogRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 流程操作日志服务
 * 职责：流程操作日志的记录和查询
 * 开发时间：2026-09-05
 * 作者：chenweihua
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Service
@RequiredArgsConstructor
@CQRSQueryService(reason = "包含操作日志查询，用于流程操作记录，不适合简单的Repository端口抽象")
public class ProcessOperateLogService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(ProcessOperateLogService.class);

    private final ProcessOperateLogRepository processOperateLogRepository;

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
        List<ProcessOperateLog> records = processOperateLogRepository.findFlowLogPage(
                instId, stepId, userName, content, startDate, endDate, pageNo, pageSize);
        long total = processOperateLogRepository.countFlowLog(
                instId, stepId, userName, content, startDate, endDate);

        List<Map<String, Object>> rows = records.stream().map(po -> {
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
        result.put("totalCount", total);
        result.put("total", total);
        result.put("pageNo", pageNo);
        result.put("pageNum", pageNo);
        result.put("pageSize", pageSize);
        return result;
    }

    /**
     * 添加操作日志
     */
    public void addOperateLog(ProcessOperateLog logPO) {
        log.info("添加操作日志: instId={}, action={}", logPO.getProcessInstanceId(), logPO.getAction());
        processOperateLogRepository.insert(logPO);
    }

    /**
     * 添加操作日志（兼容重载）
     */
    public void addInstOperateLog(String instId, String stepId, String taskId, String userId, 
                                   String action, String content, String opinion, 
                                   String approvalResult, String beforeStatus, String afterStatus) {
        log.info("添加操作日志(兼容): instId={}, action={}", instId, action);
        ProcessOperateLog logPO = ProcessOperateLog.builder()
                .processInstanceId(instId)
                .stepInstanceId(stepId)
                .taskId(taskId)
                .operator(userId)
                .action(action)
                .comment(content != null ? content : opinion)
                .approvalResult(approvalResult)
                .beforeStatus(beforeStatus)
                .afterStatus(afterStatus)
                .createBy(userId)
                .operateTime(java.time.LocalDateTime.now())
                .createTime(java.time.LocalDateTime.now())
                .build();
        processOperateLogRepository.insert(logPO);
    }

    /**
     * 添加操作日志（兼容重载-包含IP地址）
     */
    public void addInstOperateLog(String instId, String stepId, String taskId, String userId, 
                                   String action, String content, String opinion, 
                                   String approvalResult, String beforeStatus, String afterStatus, String ipAddress) {
        log.info("添加操作日志(兼容带IP): instId={}, action={}", instId, action);
        ProcessOperateLog logPO = ProcessOperateLog.builder()
                .processInstanceId(instId)
                .stepInstanceId(stepId)
                .taskId(taskId)
                .operator(userId)
                .action(action)
                .comment(content != null ? content : opinion)
                .approvalResult(approvalResult)
                .beforeStatus(beforeStatus)
                .afterStatus(afterStatus)
                .ipAddress(ipAddress)
                .createBy(userId)
                .operateTime(java.time.LocalDateTime.now())
                .createTime(java.time.LocalDateTime.now())
                .build();
        processOperateLogRepository.insert(logPO);
    }

    /**
     * 获取操作日志列表（返回Map格式）
     */
    public List<Map<String, Object>> getOperateLogListMap(String instId, String stepId) {
        log.info("获取操作日志列表: instId={}, stepId={}", instId, stepId);

        List<Map<String, Object>> result = new ArrayList<>();

        try {
            // 流程实例ID必须
            if (instId == null || instId.isBlank()) {
                log.warn("流程实例ID不能为空");
                return result;
            }

            List<ProcessOperateLog> logList =
                    processOperateLogRepository.findByInstIdAndStepIdOrderByOperateTimeDesc(instId, stepId);

            for (ProcessOperateLog logRow : logList) {
                Map<String, Object> logMap = new HashMap<>();
                logMap.put("id", logRow.getId());
                logMap.put("logId", logRow.getLogId());
                logMap.put("processInstanceId", logRow.getProcessInstanceId());
                logMap.put("stepInstanceId", logRow.getStepInstanceId());
                logMap.put("taskId", logRow.getTaskId());
                logMap.put("operator", logRow.getOperator());
                logMap.put("operateType", logRow.getAction());
                logMap.put("operateContent", logRow.getComment());
                logMap.put("comment", logRow.getComment());
                logMap.put("action", logRow.getAction());
                logMap.put("approvalResult", logRow.getApprovalResult());
                logMap.put("beforeStatus", logRow.getBeforeStatus());
                logMap.put("afterStatus", logRow.getAfterStatus());
                logMap.put("ipAddress", logRow.getIpAddress());
                logMap.put("userAgent", logRow.getUserAgent());
                logMap.put("operateTime", logRow.getOperateTime());
                logMap.put("createTime", logRow.getCreateTime());
                logMap.put("createBy", logRow.getCreateBy());
                result.add(logMap);
            }

            log.info("获取操作日志列表完成: 共{}条", result.size());
        } catch (Exception e) {
            log.error("获取操作日志列表异常", e);
        }

        return result;
    }

    /**
     * 获取流程日志列表（兼容旧接口，分页）
     */
    public Map<String, Object> getFlowLogListPage(String userName, String content, String startDate,
                                                   String endDate, int pageNo, int pageSize) {
        log.info("获取流程日志列表: userName={}, content={}, startDate={}, endDate={}, pageNo={}, pageSize={}",
                userName, content, startDate, endDate, pageNo, pageSize);

        Map<String, Object> result = new HashMap<>();

        try {
            LocalDateTime startDateTime = (startDate != null && !startDate.isBlank()) ? parseDate(startDate) : null;
            LocalDateTime endDateTime = (endDate != null && !endDate.isBlank()) ? parseDateEnd(endDate) : null;

            List<ProcessOperateLog> records = processOperateLogRepository.findFlowLogPageByOperateTime(
                    userName, content, startDateTime, endDateTime, pageNo, pageSize);
            long total = processOperateLogRepository.countFlowLogByOperateTime(
                    userName, content, startDateTime, endDateTime);

            List<Map<String, Object>> recordRows = records.stream()
                    .map(logRow -> {
                        Map<String, Object> record = new HashMap<>();
                        record.put("id", logRow.getId());
                        record.put("logId", logRow.getLogId());
                        record.put("processInstanceId", logRow.getProcessInstanceId());
                        record.put("stepInstanceId", logRow.getStepInstanceId());
                        record.put("taskId", logRow.getTaskId());
                        record.put("operator", logRow.getOperator());
                        record.put("operatorName", logRow.getOperator());
                        record.put("operateType", logRow.getAction());
                        record.put("operateContent", logRow.getComment());
                        record.put("comment", logRow.getComment());
                        record.put("action", logRow.getAction());
                        record.put("approvalResult", logRow.getApprovalResult());
                        record.put("beforeStatus", logRow.getBeforeStatus());
                        record.put("afterStatus", logRow.getAfterStatus());
                        record.put("ipAddress", logRow.getIpAddress());
                        record.put("userAgent", logRow.getUserAgent());
                        record.put("operateTime", logRow.getOperateTime());
                        record.put("createTime", logRow.getCreateTime());
                        record.put("createBy", logRow.getCreateBy());
                        return record;
                    })
                    .toList();

            result.put("data", recordRows);
            result.put("list", recordRows);
            result.put("totalCount", total);
            result.put("total", total);
            result.put("pageNo", pageNo);
            result.put("pageNum", pageNo);
            result.put("pageSize", pageSize);

            log.info("获取流程日志列表完成: 共{}条", recordRows.size());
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

    /**
     * 获取操作日志列表
     */
    public List<ProcessOperateLog> getOperateLogList(String instId) {
        log.info("获取操作日志列表: instId={}", instId);
        return processOperateLogRepository.findByInstIdOrderByCreateTimeDesc(instId);
    }

    /**
     * 分页查询操作日志
     */
    public Map<String, Object> queryPage(OperateLogQueryDTO queryDTO) {
        log.info("分页查询操作日志: queryDTO={}", queryDTO);

        Map<String, Object> result = new HashMap<>();

        try {
            List<ProcessOperateLog> records = processOperateLogRepository.queryPage(
                    queryDTO.getInstId(), queryDTO.getStepId(), queryDTO.getTaskId(),
                    queryDTO.getOperator(), queryDTO.getOperateType(),
                    queryDTO.getStartTime(), queryDTO.getEndTime(),
                    queryDTO.getPageNum(), queryDTO.getPageSize());
            long total = processOperateLogRepository.countQueryPage(
                    queryDTO.getInstId(), queryDTO.getStepId(), queryDTO.getTaskId(),
                    queryDTO.getOperator(), queryDTO.getOperateType(),
                    queryDTO.getStartTime(), queryDTO.getEndTime());

            List<Map<String, Object>> recordRows = records.stream()
                    .map(logRow -> {
                        Map<String, Object> record = new HashMap<>();
                        record.put("id", logRow.getId());
                        record.put("logId", logRow.getLogId());
                        record.put("processInstanceId", logRow.getProcessInstanceId());
                        record.put("stepInstanceId", logRow.getStepInstanceId());
                        record.put("taskId", logRow.getTaskId());
                        record.put("operator", logRow.getOperator());
                        record.put("operateType", logRow.getAction());
                        record.put("operateContent", logRow.getComment());
                        record.put("comment", logRow.getComment());
                        record.put("action", logRow.getAction());
                        record.put("approvalResult", logRow.getApprovalResult());
                        record.put("beforeStatus", logRow.getBeforeStatus());
                        record.put("afterStatus", logRow.getAfterStatus());
                        record.put("ipAddress", logRow.getIpAddress());
                        record.put("userAgent", logRow.getUserAgent());
                        record.put("operateTime", logRow.getOperateTime());
                        record.put("createTime", logRow.getCreateTime());
                        record.put("createBy", logRow.getCreateBy());
                        return record;
                    })
                    .toList();

            result.put("data", recordRows);
            result.put("list", recordRows);
            result.put("totalCount", total);
            result.put("total", total);
            result.put("pageNo", queryDTO.getPageNum());
            result.put("pageNum", queryDTO.getPageNum());
            result.put("pageSize", queryDTO.getPageSize());

            log.info("分页查询操作日志完成: 共{}条", recordRows.size());
        } catch (Exception e) {
            log.error("分页查询操作日志异常", e);
            result.put("data", List.of());
            result.put("list", List.of());
            result.put("totalCount", 0);
            result.put("total", 0);
            result.put("pageNo", queryDTO.getPageNum());
            result.put("pageNum", queryDTO.getPageNum());
            result.put("pageSize", queryDTO.getPageSize());
        }

        return result;
    }
}
