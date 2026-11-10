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
     *
     * <p>20261110-chenweihua：第 11 个参数在签名里叫 ipAddress，但历史调用方（附件上传/删除、
     * 抄送、相关数据、意见评分、紧急程度、工作名称等十余处）实际传的是「变更明细 JSON」。
     * 短 JSON 侥幸塞进 ip_address(varchar(64))，长一点就 value too long，整条日志写不进去，
     * 调用方又只用 warn 吞掉异常，于是表现为「操作成功但日志缺失」或页面直接报错。</p>
     *
     * <p>在不改动十余处调用点的前提下，这里统一按内容分流：以 { 或 [ 开头的一律视为 JSON
     * 变更明细，写入 extra_data(text)；其余当作真实 IP，取 X-Forwarded-For 首段并截断 64 位。</p>
     */
    public void addInstOperateLog(String instId, String stepId, String taskId, String userId, 
                                   String action, String content, String opinion, 
                                   String approvalResult, String beforeStatus, String afterStatus, String ipAddress) {
        log.info("添加操作日志(兼容带IP): instId={}, action={}", instId, action);
        // 分流：JSON 明细 → extra_data；真实 IP → ip_address
        String detailJson = null;
        String clientIp = ipAddress;
        if (ipAddress != null) {
            String trimmed = ipAddress.trim();
            if (trimmed.startsWith("{") || trimmed.startsWith("[")) {
                detailJson = trimmed;
                clientIp = null;
            }
        }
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
                .ipAddress(normalizeIp(clientIp))
                .extraData(detailJson)
                .createBy(userId)
                .operateTime(java.time.LocalDateTime.now())
                .createTime(java.time.LocalDateTime.now())
                .build();
        processOperateLogRepository.insert(logPO);
    }

    /**
     * 20261110-chenweihua：写入带操作人姓名与变更明细的操作日志。
     *
     * <p><b>为什么单独起方法名而不是再加重载</b>：调用方传入的顺序是
     * {@code (instId, stepId, taskId, action, userId, userName, content, opinion,
     * approvalResult, ipAddress, extraData)}，而上面两个「兼容重载」是
     * {@code (…, userId, action, content, opinion, approvalResult, beforeStatus,
     * afterStatus, ipAddress)}。两组都是 11 个 String，编译期完全合法，运行期整体错位一位：
     * 变更明细 JSON 被写进 ip_address(varchar(64)) 直接抛 value too long，
     * operator 记成动作类型、comment 记成姓名，日志内容全部串位。
     * 靠参数类型无法区分这对重载，只能用独立方法名把语义钉死。</p>
     *
     * @param instId        流程实例 ID
     * @param stepId        步骤实例 ID
     * @param taskId        任务 ID
     * @param action        动作类型
     * @param operator      操作人（用户标识）
     * @param operatorName  操作人姓名（内存字段，表里无对应列）
     * @param content       操作内容
     * @param opinion       办理意见
     * @param approvalResult 审批结果
     * @param ipAddress     客户端 IP
     * @param extraData     变更明细 JSON
     */
    public void addInstOperateLogWithDetail(String instId, String stepId, String taskId,
                                            String action, String operator, String operatorName,
                                            String content, String opinion, String approvalResult,
                                            String ipAddress, String extraData) {
        log.info("添加操作日志: instId={}, action={}, operator={}", instId, action, operator);
        ProcessOperateLog logPO = ProcessOperateLog.builder()
                .processInstanceId(instId)
                .stepInstanceId(stepId)
                .taskId(taskId)
                .operator(operator)
                .operatorName(operatorName)
                .action(action)
                .comment(content != null ? content : opinion)
                .approvalResult(approvalResult)
                .ipAddress(normalizeIp(ipAddress))
                .extraData(extraData)
                .createBy(operator)
                .operateTime(java.time.LocalDateTime.now())
                .createTime(java.time.LocalDateTime.now())
                .build();
        processOperateLogRepository.insert(logPO);
    }

    /**
     * 规整 IP：ip_address 列为 varchar(64)，多级代理的 X-Forwarded-For 是一串地址，
     * 取首个真实客户端地址并做长度兜底，避免日志写入因超长整体失败。
     *
     * @param ipAddress 原始 IP 串
     * @return 可入库的 IP
     */
    private String normalizeIp(String ipAddress) {
        if (ipAddress == null || ipAddress.isBlank()) {
            return ipAddress;
        }
        String first = ipAddress.split(",")[0].trim();
        return first.length() <= 64 ? first : first.substring(0, 64);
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
                        // 20261110-chenweihua：补上变更明细。日志面板的"字段变更/附件增删/意见变化"
                        // 全部来自这一列，漏掉它前端只能看到一句摘要，等于把详情丢了。
                        record.put("extraData", logRow.getExtraData());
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
                        // 20261110-chenweihua：补上变更明细。日志面板的"字段变更/附件增删/意见变化"
                        // 全部来自这一列，漏掉它前端只能看到一句摘要，等于把详情丢了。
                        record.put("extraData", logRow.getExtraData());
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
