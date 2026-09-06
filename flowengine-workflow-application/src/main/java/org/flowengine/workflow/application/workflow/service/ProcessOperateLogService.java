package org.flowengine.workflow.application.workflow.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.application.workflow.annotation.CQRSQueryService;
import org.flowengine.workflow.application.workflow.dto.OperateLogQueryDTO;
import org.flowengine.workflow.infrastructure.workflow.mapper.ProcessOperateLogMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.ProcessOperateLogPO;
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

    private final ProcessOperateLogMapper processOperateLogMapper;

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

        com.baomidou.mybatisplus.extension.plugins.pagination.Page<ProcessOperateLogPO> page = 
            processOperateLogMapper.selectPage(new com.baomidou.mybatisplus.extension.plugins.pagination.Page<>(pageNo, pageSize), wrapper);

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
     * 添加操作日志
     */
    public void addOperateLog(ProcessOperateLogPO logPO) {
        log.info("添加操作日志: instId={}, action={}", logPO.getProcessInstanceId(), logPO.getAction());
        processOperateLogMapper.insert(logPO);
    }

    /**
     * 添加操作日志（兼容重载）
     */
    public void addInstOperateLog(String instId, String stepId, String taskId, String userId, 
                                   String action, String content, String opinion, 
                                   String approvalResult, String beforeStatus, String afterStatus) {
        log.info("添加操作日志(兼容): instId={}, action={}", instId, action);
        ProcessOperateLogPO logPO = new ProcessOperateLogPO();
        logPO.setProcessInstanceId(instId);
        logPO.setStepInstanceId(stepId);
        logPO.setTaskId(taskId);
        logPO.setOperator(userId);
        logPO.setAction(action);
        logPO.setComment(content != null ? content : opinion);
        logPO.setApprovalResult(approvalResult);
        logPO.setBeforeStatus(beforeStatus);
        logPO.setAfterStatus(afterStatus);
        logPO.setCreateBy(userId);
        logPO.setOperateTime(java.time.LocalDateTime.now());
        logPO.setCreateTime(java.time.LocalDateTime.now());
        processOperateLogMapper.insert(logPO);
    }

    /**
     * 添加操作日志（兼容重载-包含IP地址）
     */
    public void addInstOperateLog(String instId, String stepId, String taskId, String userId, 
                                   String action, String content, String opinion, 
                                   String approvalResult, String beforeStatus, String afterStatus, String ipAddress) {
        log.info("添加操作日志(兼容带IP): instId={}, action={}", instId, action);
        ProcessOperateLogPO logPO = new ProcessOperateLogPO();
        logPO.setProcessInstanceId(instId);
        logPO.setStepInstanceId(stepId);
        logPO.setTaskId(taskId);
        logPO.setOperator(userId);
        logPO.setAction(action);
        logPO.setComment(content != null ? content : opinion);
        logPO.setApprovalResult(approvalResult);
        logPO.setBeforeStatus(beforeStatus);
        logPO.setAfterStatus(afterStatus);
        logPO.setIpAddress(ipAddress);
        logPO.setCreateBy(userId);
        logPO.setOperateTime(java.time.LocalDateTime.now());
        logPO.setCreateTime(java.time.LocalDateTime.now());
        processOperateLogMapper.insert(logPO);
    }

    /**
     * 获取操作日志列表（返回Map格式）
     */
    public List<Map<String, Object>> getOperateLogListMap(String instId, String stepId) {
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
     * 获取流程日志列表（兼容旧接口，分页）
     */
    public Map<String, Object> getFlowLogListPage(String userName, String content, String startDate,
                                                   String endDate, int pageNo, int pageSize) {
        log.info("获取流程日志列表: userName={}, content={}, startDate={}, endDate={}, pageNo={}, pageSize={}",
                userName, content, startDate, endDate, pageNo, pageSize);

        Map<String, Object> result = new HashMap<>();

        try {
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
    public List<ProcessOperateLogPO> getOperateLogList(String instId) {
        log.info("获取操作日志列表: instId={}", instId);
        var wrapper = new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<ProcessOperateLogPO>();
        if (instId != null && !instId.isBlank()) {
            wrapper.eq(ProcessOperateLogPO::getProcessInstanceId, instId);
        }
        wrapper.orderByDesc(ProcessOperateLogPO::getCreateTime);
        return processOperateLogMapper.selectList(wrapper);
    }

    /**
     * 分页查询操作日志
     */
    public Map<String, Object> queryPage(OperateLogQueryDTO queryDTO) {
        log.info("分页查询操作日志: queryDTO={}", queryDTO);

        Map<String, Object> result = new HashMap<>();

        try {
            var wrapper = new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<ProcessOperateLogPO>();

            if (queryDTO.getInstId() != null && !queryDTO.getInstId().isBlank()) {
                wrapper.eq(ProcessOperateLogPO::getProcessInstanceId, queryDTO.getInstId());
            }
            if (queryDTO.getStepId() != null && !queryDTO.getStepId().isBlank()) {
                wrapper.eq(ProcessOperateLogPO::getStepInstanceId, queryDTO.getStepId());
            }
            if (queryDTO.getTaskId() != null && !queryDTO.getTaskId().isBlank()) {
                wrapper.eq(ProcessOperateLogPO::getTaskId, queryDTO.getTaskId());
            }
            if (queryDTO.getOperator() != null && !queryDTO.getOperator().isBlank()) {
                wrapper.like(ProcessOperateLogPO::getOperator, queryDTO.getOperator());
            }
            if (queryDTO.getOperateType() != null && !queryDTO.getOperateType().isBlank()) {
                wrapper.eq(ProcessOperateLogPO::getAction, queryDTO.getOperateType());
            }
            if (queryDTO.getStartTime() != null) {
                wrapper.ge(ProcessOperateLogPO::getOperateTime, queryDTO.getStartTime());
            }
            if (queryDTO.getEndTime() != null) {
                wrapper.le(ProcessOperateLogPO::getOperateTime, queryDTO.getEndTime());
            }

            wrapper.orderByDesc(ProcessOperateLogPO::getOperateTime);

            Page<ProcessOperateLogPO> page = new Page<>(queryDTO.getPageNum(), queryDTO.getPageSize());
            Page<ProcessOperateLogPO> resultPage = processOperateLogMapper.selectPage(page, wrapper);

            List<Map<String, Object>> records = resultPage.getRecords().stream()
                    .map(log -> {
                        Map<String, Object> record = new HashMap<>();
                        record.put("id", log.getId());
                        record.put("logId", log.getLogId());
                        record.put("processInstanceId", log.getProcessInstanceId());
                        record.put("stepInstanceId", log.getStepInstanceId());
                        record.put("taskId", log.getTaskId());
                        record.put("operator", log.getOperator());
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
            result.put("pageNo", queryDTO.getPageNum());
            result.put("pageNum", queryDTO.getPageNum());
            result.put("pageSize", queryDTO.getPageSize());

            log.info("分页查询操作日志完成: 共{}条", records.size());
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