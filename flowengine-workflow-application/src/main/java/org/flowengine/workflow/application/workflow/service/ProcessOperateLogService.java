package org.flowengine.workflow.application.workflow.service;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.application.workflow.dto.OperateLogQueryDTO;
import org.flowengine.workflow.application.workflow.dto.OperateLogVO;
import org.flowengine.workflow.infrastructure.workflow.mapper.ProcessOperateLogMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.ProcessOperateLogPO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * 流程操作日志服务 - 完善 addInstOperateLog 功能
 */
@Service
@RequiredArgsConstructor
public class ProcessOperateLogService {
    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(ProcessOperateLogService.class);

    private final ProcessOperateLogMapper processOperateLogMapper;

    /**
     * 添加操作日志
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    public void addOperateLog(String instId, String userId, String userName, String content) {
        ProcessOperateLogPO logPO = new ProcessOperateLogPO();
        // 20260729-修复：手动 setId，自定义 @Insert 不会自动填 id
        // 20260801-修复：使用 MyBatis-Plus 雪花 ID 生成器（IdWorker.getId()）替代 System.currentTimeMillis()。
        // 原方案用毫秒时间戳作主键存在并发碰撞风险：
        //   - 同一毫秒内多次调用（如外层事务回滚后重试、并发请求）会产生完全相同的 id
        //   - 长时间大表累计后毫秒值可能与历史已分配 id 相遇
        //   - 服务器时钟回拨也会产生重复
        // 错误示例：fe_wf_operate_log_pkey: Key (id)=(1785518828507) already exists.
        // 雪花 ID 包含时间戳 + 机器码 + 序列号，天然全局唯一，符合 fe_wf_operate_log.id (BIGINT) 列类型。
        // 注意：insertSafe 用的是自定义 @Insert SQL，不会触发 MyBatis-Plus 自动填充，
        // 必须由业务代码显式 setId(IdWorker.getId())。
        logPO.setId(IdWorker.getId());
        logPO.setLogId(UUID.randomUUID().toString().replace("-", ""));
        logPO.setProcessInstanceId(instId);
        // 20260721-防御：operator / action 是 DB NOT NULL 列，即使前端没传也要兜底
        logPO.setOperator(userId != null ? userId : "unknown");
        logPO.setOperatorName(userName);
        logPO.setOperateType("CUSTOM_LOG");
        logPO.setOperateContent(content);
        // 20260731-修复：comment 列存 content（DB 表实际存在），不能存到不存在的 operate_content 列
        logPO.setComment(content);
        logPO.setOperateTime(LocalDateTime.now());
        logPO.setDelFlag(0);
        // 20260721-修复：使用 insertSafe 替代 BaseMapper.insert。
        // 原因：BaseMapper.insert 只插入被 @TableField(exist=false) 排除后的字段，
        // 生成 SQL 只有 4 列（id, process_instance_id, step_instance_id, operate_time），
        // 但 fe_wf_operate_log 表的 operator 和 action 是 NOT NULL 列，导致插入失败：
        // "null value in column operator violates not-null constraint"。
        // insertSafe 使用自定义 SQL 并通过 COALESCE(NULLIF(x,''), 'unknown') 自动兜底空字符串。
        int rows = processOperateLogMapper.insertSafe(logPO);
        if (rows > 0) {
            log.info("[操作日志] ✅ addOperateLog 写入成功 rows={}, instId={}", rows, instId);
        } else {
            log.warn("[操作日志] ⚠ insertSafe 返回 0 行, instId={}", instId);
        }
    }

    /**
     * 添加实例操作日志（兼容oa-jees…系统签名）
     * 对应oa-jees…系统 ProcessOperateLogService.addInstOperateLog()
     *
     * @param instId        流程实例ID
     * @param stepId        步骤ID（可选）
     * @param taskId        任务ID（可选）
     * @param operateType   操作类型
     * @param userId        操作人ID
     * @param userName      操作人名称
     * @param content       操作内容
     * @param opinion       审批意见
     * @param approvalResult 审批结果
     * @param ipAddress     IP地址
     * @param extraData     操作变更详情（JSON 序列化，存表单/附件/人员变化）
     */
    // 20260729-修改：传播方式改为 REQUIRES_NEW_NEW，让操作日志独立提交，
    // 即使主业务回滚也会保留日志（"操作发生了但事务回滚"也是审计需要的事实）
    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    public void addInstOperateLog(String instId, String stepId, String taskId,
                                  String operateType, String userId, String userName,
                                  String content, String opinion, String approvalResult,
                                  String ipAddress, String extraData) {
        log.info("[操作日志] 添加实例日志: instId={}, stepId={}, taskId={}, operateType={}, userId={}",
                instId, stepId, taskId, operateType, userId);

        ProcessOperateLogPO logPO = new ProcessOperateLogPO();
        // 20260729-修复：必须手动 setId()！
        // MyBatis-Plus @TableId(ASSIGN_ID) 自动填充仅对 BaseMapper.insert() 生效，
        // 这里调的是自定义 @Insert SQL（insertSafe），不会自动填 id，否则插入 NULL 失败。
        // 20260801-修复：使用 MyBatis-Plus 雪花 ID 生成器（IdWorker.getId()）替代 System.currentTimeMillis()。
        // 原方案用毫秒时间戳作主键存在并发碰撞风险：
        //   - 同一毫秒内多次调用（如外层事务回滚后重试、并发请求）会产生完全相同的 id
        //   - 长时间大表累计后毫秒值可能与历史已分配 id 相遇
        //   - 服务器时钟回拨也会产生重复
        // 错误示例：fe_wf_operate_log_pkey: Key (id)=(1785518828507) already exists.
        // 雪花 ID 包含时间戳 + 机器码 + 序列号，天然全局唯一，符合 fe_wf_operate_log.id (BIGINT) 列类型。
        // 注意：insertSafe 用的是自定义 @Insert SQL，不会触发 MyBatis-Plus 自动填充，
        // 必须由业务代码显式 setId(IdWorker.getId())。
        logPO.setId(IdWorker.getId());
        logPO.setLogId(UUID.randomUUID().toString().replace("-", ""));
        logPO.setProcessInstanceId(instId);
        logPO.setStepInstanceId(stepId);
        logPO.setTaskId(taskId);
        // 20260721-防御：operator / action 是 DB NOT NULL 列，即使前端没传也要兜底
        logPO.setOperator(userId != null ? userId : "unknown");
        // 20260729-修复：operateType 也要写进 action 列（DB 表里没有 operate_type 列，只有 action）。
        // 否则 INSERT 时 action 为 null，被 insertSafe 的 COALESCE 默认成 'UNKNOWN'，
        // 导致前端日志面板看不到 SAVE_DRAFT/AUTO_SAVE 等真正的操作类型。
        String resolvedAction = operateType != null ? operateType : "CUSTOM_LOG";
        logPO.setAction(resolvedAction);
        logPO.setOperateType(resolvedAction);
        logPO.setOperatorName(userName);
        logPO.setOperateContent(content);
        // 20260731-修复：comment 列（DB 表实际存在的列）应存 content（操作内容），
        // opinion（审批意见）单独放到 extraData 里，避免 content 丢失导致日志面板空白。
        // 之前 setComment(opinion) 让 content 被存到不存在的 operate_content 列 → 取不回来。
        logPO.setComment(content);
        logPO.setApprovalResult(approvalResult);
        logPO.setIpAddress(ipAddress);
        logPO.setOperateTime(LocalDateTime.now());
        logPO.setDelFlag(0);
        // 20260731-改进：extraData 同时保存 opinion（如果有），保留完整信息
        if (extraData == null && opinion != null) {
            extraData = "{\"opinion\":\"" + opinion.replace("\"", "\\\"") + "\"}";
        }
        // 20260723-新增：extraData 存表单/附件/人员变化详情（JSON 序列化）
        logPO.setExtraData(extraData);

        int rows = processOperateLogMapper.insertSafe(logPO);
        if (rows > 0) {
            log.info("[操作日志] ✅ 实例日志写入成功 rows={}, instId={}, operateType={}, action={}", rows, instId, operateType, resolvedAction);
        } else {
            log.warn("[操作日志] ⚠ insertSafe 返回 0 行（写入失败）, instId={}, action={}", instId, resolvedAction);
        }
    }

    /**
     * 添加实例操作日志（不带 extraData 的重载版本，兼容旧调用）
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    public void addInstOperateLog(String instId, String stepId, String taskId,
                                  String operateType, String userId, String userName,
                                  String content, String opinion, String approvalResult,
                                  String ipAddress) {
        addInstOperateLog(instId, stepId, taskId, operateType, userId, userName,
                content, opinion, approvalResult, ipAddress, null);
    }

    /**
     * 添加实例操作日志（简化版本）
     *
     * @param instId      流程实例ID
     * @param operateType 操作类型
     * @param userId      操作人ID
     * @param userName    操作人名称
     * @param content     操作内容
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    public void addInstOperateLog(String instId, String operateType, String userId,
                                  String userName, String content) {
        addInstOperateLog(instId, null, null, operateType, userId, userName,
                content, null, null, null);
    }

    /**
     * 记录任务操作日志（自动调用）
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    public void logTaskAction(String instId, String taskId, String userId, String userName,
                              String action, String opinion, Integer result) {
        ProcessOperateLogPO logPO = new ProcessOperateLogPO();
        // 20260729-修复：手动 setId，自定义 @Insert 不会自动填 id
        // 20260801-修复：使用 MyBatis-Plus 雪花 ID 生成器（IdWorker.getId()）替代 System.currentTimeMillis()。
        // 原方案用毫秒时间戳作主键存在并发碰撞风险：
        //   - 同一毫秒内多次调用（如外层事务回滚后重试、并发请求）会产生完全相同的 id
        //   - 长时间大表累计后毫秒值可能与历史已分配 id 相遇
        //   - 服务器时钟回拨也会产生重复
        // 错误示例：fe_wf_operate_log_pkey: Key (id)=(1785518828507) already exists.
        // 雪花 ID 包含时间戳 + 机器码 + 序列号，天然全局唯一，符合 fe_wf_operate_log.id (BIGINT) 列类型。
        // 注意：insertSafe 用的是自定义 @Insert SQL，不会触发 MyBatis-Plus 自动填充，
        // 必须由业务代码显式 setId(IdWorker.getId())。
        logPO.setId(IdWorker.getId());
        logPO.setLogId(UUID.randomUUID().toString().replace("-", ""));
        logPO.setProcessInstanceId(instId);
        logPO.setTaskId(taskId);
        // 20260721-防御：operator / action 是 DB NOT NULL 列
        logPO.setOperator(userId != null ? userId : "unknown");
        logPO.setOperatorName(userName);
        // 20260729-修复：DB 表只有 action 列没有 operate_type，operateType 实际是 action。
        // 必须同时设 operateType 和 action，否则 INSERT 后 action 列会变成 UNKNOWN。
        String resolvedAction = action != null ? action : "UNKNOWN";
        logPO.setAction(resolvedAction);
        logPO.setOperateType(resolvedAction);
        logPO.setOperateContent(opinion);
        // 20260731-修复：comment 列存 content（DB 表实际存在），不能只存到不存在的 operate_content 列
        logPO.setComment(opinion);
        logPO.setApprovalResult(result != null ? String.valueOf(result) : null);
        logPO.setOperateTime(LocalDateTime.now());
        logPO.setDelFlag(0);
        int rows = processOperateLogMapper.insertSafe(logPO);
        if (rows > 0) {
            log.info("[操作日志] ✅ logTaskAction 写入成功 rows={}, instId={}, action={}", rows, instId, action);
        } else {
            log.warn("[操作日志] ⚠ insertSafe 返回 0 行, instId={}", instId);
        }
    }

    /**
     * 查询流程操作日志列表
     */
    public List<OperateLogVO> getOperateLogs(String instId) {
        return processOperateLogMapper.selectByProcessInstanceId(instId).stream()
                .map(this::convertToVO)
                .toList();
    }

    /**
     * 分页查询操作日志
     */
    public Page<ProcessOperateLogPO> queryPage(OperateLogQueryDTO query) {
        var wrapper = new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<ProcessOperateLogPO>();

        if (query.getInstId() != null && !query.getInstId().isBlank()) {
            wrapper.eq(ProcessOperateLogPO::getProcessInstanceId, query.getInstId());
        }
        if (query.getTaskId() != null && !query.getTaskId().isBlank()) {
            wrapper.eq(ProcessOperateLogPO::getTaskId, query.getTaskId());
        }
        if (query.getStepId() != null && !query.getStepId().isBlank()) {
            wrapper.eq(ProcessOperateLogPO::getStepInstanceId, query.getStepId());
        }
        if (query.getOperator() != null && !query.getOperator().isBlank()) {
            wrapper.eq(ProcessOperateLogPO::getOperator, query.getOperator());
        }
        // 20260718-修复：fe_wf_operate_log 表无 operate_type 列，操作类型与 action 字段同义
        if (query.getOperateType() != null && !query.getOperateType().isBlank()) {
            wrapper.eq(ProcessOperateLogPO::getAction, query.getOperateType());
        }
        if (query.getStartTime() != null) {
            wrapper.ge(ProcessOperateLogPO::getOperateTime, query.getStartTime());
        }
        if (query.getEndTime() != null) {
            wrapper.le(ProcessOperateLogPO::getOperateTime, query.getEndTime());
        }

        // 20260718-修复：表无 del_flag 列，移除过滤
        wrapper.orderByDesc(ProcessOperateLogPO::getOperateTime);

        Page<ProcessOperateLogPO> page = new Page<>(query.getPageNum(), query.getPageSize());
        return processOperateLogMapper.selectPage(page, wrapper);
    }

    /**
     * 查询操作日志列表（VO转换）
     */
    public List<OperateLogVO> queryList(OperateLogQueryDTO query) {
        Page<ProcessOperateLogPO> page = queryPage(query);
        return page.getRecords().stream()
                .map(this::convertToVO)
                .toList();
    }

    /**
     * 转换为VO
     */
    private OperateLogVO convertToVO(ProcessOperateLogPO po) {
        // 20260718-修复：fe_wf_operate_log 表无 operator_name/operate_content/approval_result 列
        // VO 字段全部映射到实际表字段，避免返回 null
        // 20260728-修复：不要用 @Builder —— 当前编译产物缺 Builder 内部类，改用 set 赋值
        OperateLogVO vo = new OperateLogVO();
        vo.setId(po.getId());
        vo.setLogId(po.getLogId());
        vo.setProcessInstanceId(po.getProcessInstanceId());
        vo.setStepInstanceId(po.getStepInstanceId());
        vo.setTaskId(po.getTaskId());
        vo.setOperator(po.getOperator());
        vo.setOperatorName(po.getOperator());
        vo.setOperateType(po.getAction());
        vo.setOperateContent(po.getComment());
        vo.setAction(po.getAction());
        vo.setComment(po.getComment());
        vo.setApprovalResult(po.getAfterStatus());
        vo.setBeforeStatus(po.getBeforeStatus());
        vo.setAfterStatus(po.getAfterStatus());
        vo.setOperateTime(po.getOperateTime());
        vo.setIpAddress(po.getIpAddress());
        vo.setUserAgent(po.getUserAgent());
        vo.setExtraData(po.getExtraData());
        return vo;
    }

    /**
     * 删除操作日志（软删除）
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteLog(Long logId) {
        ProcessOperateLogPO logPO = new ProcessOperateLogPO();
        logPO.setId(logId);
        logPO.setDelFlag(1);
        processOperateLogMapper.updateById(logPO);
    }
}
