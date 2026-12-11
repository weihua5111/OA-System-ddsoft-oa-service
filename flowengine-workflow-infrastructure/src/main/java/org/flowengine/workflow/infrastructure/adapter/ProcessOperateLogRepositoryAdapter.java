package org.flowengine.workflow.infrastructure.adapter;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.instance.ProcessOperateLog;
import org.flowengine.workflow.domain.repository.ProcessOperateLogRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.ProcessOperateLogMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.ProcessOperateLogPO;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 流程操作日志仓储适配器实现
 * <p>
 * 将操作日志领域模型与持久化模型逐字段互转，通过 {@link ProcessOperateLogMapper} 操作 fe_wf_operate_log 表。
 * Wrapper 构建逐条对应迁移前 ProcessOperateLogService 各调用点的条件，MP 类型引用只允许出现在本层。
 *
 */
@Component
@RequiredArgsConstructor
public class ProcessOperateLogRepositoryAdapter implements ProcessOperateLogRepository {

    private final ProcessOperateLogMapper processOperateLogMapper;

    @Override
    public int insert(ProcessOperateLog log) {
        return processOperateLogMapper.insert(toPO(log));
    }

    /**
     * {@inheritDoc}
     * <p>AD-002 第二批：原样转交 insertSafe 自定义 SQL（显式列集 + 空串兜底），
     * 与 {@link #insert}（BaseMapper.insert）列集不同，刻意分立，返回值不做加工。
     */
    @Override
    public int insertSafe(ProcessOperateLog log) {
        return processOperateLogMapper.insertSafe(toPO(log));
    }

    @Override
    public List<ProcessOperateLog> findFlowLogPage(String instId, String stepId, String operator, String comment,
                                                   String startDate, String endDate, int pageNo, int pageSize) {
        LambdaQueryWrapper<ProcessOperateLogPO> wrapper = buildFlowLogWrapper(instId, stepId, operator, comment,
                startDate, endDate);
        wrapper.orderByDesc(ProcessOperateLogPO::getCreateTime);
        Page<ProcessOperateLogPO> page = processOperateLogMapper.selectPage(new Page<>(pageNo, pageSize), wrapper);
        return toDomainList(page.getRecords());
    }

    @Override
    public long countFlowLog(String instId, String stepId, String operator, String comment,
                             String startDate, String endDate) {
        return processOperateLogMapper.selectCount(buildFlowLogWrapper(instId, stepId, operator, comment,
                startDate, endDate));
    }

    @Override
    public List<ProcessOperateLog> findByInstIdAndStepIdOrderByOperateTimeDesc(String instId, String stepId) {
        LambdaQueryWrapper<ProcessOperateLogPO> wrapper = new LambdaQueryWrapper<>();
        if (instId != null && !instId.isBlank()) {
            wrapper.eq(ProcessOperateLogPO::getProcessInstanceId, instId);
        }
        if (stepId != null && !stepId.isBlank()) {
            wrapper.eq(ProcessOperateLogPO::getStepInstanceId, stepId);
        }
        wrapper.orderByDesc(ProcessOperateLogPO::getOperateTime);
        return toDomainList(processOperateLogMapper.selectList(wrapper));
    }

    @Override
    public List<ProcessOperateLog> findFlowLogPageByOperateTime(String operator, String comment,
                                                                LocalDateTime start, LocalDateTime end,
                                                                int pageNo, int pageSize) {
        LambdaQueryWrapper<ProcessOperateLogPO> wrapper = buildFlowLogByOperateTimeWrapper(operator, comment, start, end);
        wrapper.orderByDesc(ProcessOperateLogPO::getOperateTime);
        Page<ProcessOperateLogPO> page = processOperateLogMapper.selectPage(new Page<>(pageNo, pageSize), wrapper);
        return toDomainList(page.getRecords());
    }

    @Override
    public long countFlowLogByOperateTime(String operator, String comment, LocalDateTime start, LocalDateTime end) {
        return processOperateLogMapper.selectCount(buildFlowLogByOperateTimeWrapper(operator, comment, start, end));
    }

    @Override
    public List<ProcessOperateLog> findByInstIdOrderByCreateTimeDesc(String instId) {
        LambdaQueryWrapper<ProcessOperateLogPO> wrapper = new LambdaQueryWrapper<>();
        if (instId != null && !instId.isBlank()) {
            wrapper.eq(ProcessOperateLogPO::getProcessInstanceId, instId);
        }
        wrapper.orderByDesc(ProcessOperateLogPO::getCreateTime);
        return toDomainList(processOperateLogMapper.selectList(wrapper));
    }

    @Override
    public List<ProcessOperateLog> queryPage(String instId, String stepId, String taskId, String operator, String action,
                                             LocalDateTime startTime, LocalDateTime endTime, int pageNum, int pageSize) {
        LambdaQueryWrapper<ProcessOperateLogPO> wrapper = buildQueryPageWrapper(instId, stepId, taskId, operator, action,
                startTime, endTime);
        wrapper.orderByDesc(ProcessOperateLogPO::getOperateTime);
        Page<ProcessOperateLogPO> page = processOperateLogMapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return toDomainList(page.getRecords());
    }

    @Override
    public long countQueryPage(String instId, String stepId, String taskId, String operator, String action,
                               LocalDateTime startTime, LocalDateTime endTime) {
        return processOperateLogMapper.selectCount(buildQueryPageWrapper(instId, stepId, taskId, operator, action,
                startTime, endTime));
    }

    /**
     * 按流程实例ID + 步骤实例ID + 操作人 查询（无排序）。
     * <p>
     * 2 第 6 批：原 ProcessMonitorApplicationService.getInstStepDealInfo 直连
     * {@code LambdaQueryWrapper + selectList}，三个条件均为「非空白才追加」，无排序、无 del_flag 过滤。
     */
    @Override
    public List<ProcessOperateLog> findByInstIdAndStepIdAndOperator(String instId, String stepId, String operator) {
        return toDomainList(processOperateLogMapper.selectList(
                buildInstIdStepIdOperatorWrapper(instId, stepId, operator)));
    }

    /**
     * 按流程实例ID + 步骤实例ID + 操作人 统计（条件同上，不含分页与排序）。
     * <p>
     * 2 第 6 批：原 ProcessMonitorApplicationService.countInstStepDealNum 直连
     * {@code LambdaQueryWrapper + selectCount}，条件逐条一致。
     */
    @Override
    public long countByInstIdAndStepIdAndOperator(String instId, String stepId, String operator) {
        return processOperateLogMapper.selectCount(
                buildInstIdStepIdOperatorWrapper(instId, stepId, operator));
    }

    /**
     * 按流程实例ID 统计操作日志条数。
     * <p>
     * 2 第 6 批：原 SubmitSnapshotService.captureSnapshot 取
     * {@code selectByProcessInstanceId(instId)} 后只用了 {@code .size()}，
     * 这里照旧转发同一条自定义 SQL 再取 size，保证条数口径（含 ORDER BY）完全不变。
     */
    @Override
    public long countByProcessInstanceId(String processInstanceId) {
        List<ProcessOperateLogPO> poList = processOperateLogMapper.selectByProcessInstanceId(processInstanceId);
        return poList == null ? 0L : poList.size();
    }

    /**
     * 新增：按「流程定义 + 操作时间区间」聚合各步骤办理次数。
     *
     * <p>口径与性能都已固化在 Mapper 的 SQL 里（JOIN + GROUP BY，单次查询），
     * 这里原样转发，不做二次加工，也不把结果转成领域对象 ——
     * 调用方要的本来就是聚合行而非操作日志实体。
     */
    @Override
    public List<Map<String, Object>> countGroupByStepIdForProcKey(String procKey, String timeFrom, String timeTo) {
        List<Map<String, Object>> rows =
                processOperateLogMapper.countGroupByStepIdForProcKey(procKey, timeFrom, timeTo);
        return rows == null ? List.of() : rows;
    }

    /**
     * 「流程实例 + 步骤实例 + 操作人」可选等值条件，逐条等价于迁移前两个调用点的 Wrapper。
     */
    private LambdaQueryWrapper<ProcessOperateLogPO> buildInstIdStepIdOperatorWrapper(String instId, String stepId,
                                                                                      String operator) {
        LambdaQueryWrapper<ProcessOperateLogPO> wrapper = new LambdaQueryWrapper<>();
        if (instId != null && !instId.isBlank()) {
            wrapper.eq(ProcessOperateLogPO::getProcessInstanceId, instId);
        }
        if (stepId != null && !stepId.isBlank()) {
            wrapper.eq(ProcessOperateLogPO::getStepInstanceId, stepId);
        }
        if (operator != null && !operator.isBlank()) {
            wrapper.eq(ProcessOperateLogPO::getOperator, operator);
        }
        return wrapper;
    }

    /**
     * 监控操作日志查询条件（不含排序），逐条等价于迁移前 getFlowLogList 的 Wrapper。
     */    private LambdaQueryWrapper<ProcessOperateLogPO> buildFlowLogWrapper(String instId, String stepId,
                                                                        String operator, String comment,
                                                                        String startDate, String endDate) {
        LambdaQueryWrapper<ProcessOperateLogPO> wrapper = new LambdaQueryWrapper<>();
        if (instId != null && !instId.isBlank()) {
            wrapper.eq(ProcessOperateLogPO::getProcessInstanceId, instId);
        }
        if (stepId != null && !stepId.isBlank()) {
            wrapper.eq(ProcessOperateLogPO::getStepInstanceId, stepId);
        }
        if (operator != null && !operator.isBlank()) {
            wrapper.like(ProcessOperateLogPO::getOperator, operator);
        }
        if (comment != null && !comment.isBlank()) {
            wrapper.like(ProcessOperateLogPO::getComment, comment);
        }
        if (startDate != null && !startDate.isBlank()) {
            wrapper.ge(ProcessOperateLogPO::getCreateTime, startDate + " 00:00:00");
        }
        if (endDate != null && !endDate.isBlank()) {
            wrapper.le(ProcessOperateLogPO::getCreateTime, endDate + " 23:59:59");
        }
        return wrapper;
    }

    /**
     * 流程日志查询条件（不含排序），逐条等价于迁移前 getFlowLogListPage 的 Wrapper。
     */
    private LambdaQueryWrapper<ProcessOperateLogPO> buildFlowLogByOperateTimeWrapper(String operator, String comment,
                                                                                     LocalDateTime start,
                                                                                     LocalDateTime end) {
        LambdaQueryWrapper<ProcessOperateLogPO> wrapper = new LambdaQueryWrapper<>();
        if (operator != null && !operator.isBlank()) {
            wrapper.like(ProcessOperateLogPO::getOperator, operator);
        }
        if (comment != null && !comment.isBlank()) {
            wrapper.like(ProcessOperateLogPO::getComment, comment);
        }
        if (start != null) {
            wrapper.ge(ProcessOperateLogPO::getOperateTime, start);
        }
        if (end != null) {
            wrapper.le(ProcessOperateLogPO::getOperateTime, end);
        }
        return wrapper;
    }

    /**
     * 分页查询条件（不含排序），逐条等价于迁移前 queryPage 的 Wrapper。
     */
    private LambdaQueryWrapper<ProcessOperateLogPO> buildQueryPageWrapper(String instId, String stepId, String taskId,
                                                                          String operator, String action,
                                                                          LocalDateTime startTime,
                                                                          LocalDateTime endTime) {
        LambdaQueryWrapper<ProcessOperateLogPO> wrapper = new LambdaQueryWrapper<>();
        if (instId != null && !instId.isBlank()) {
            wrapper.eq(ProcessOperateLogPO::getProcessInstanceId, instId);
        }
        if (stepId != null && !stepId.isBlank()) {
            wrapper.eq(ProcessOperateLogPO::getStepInstanceId, stepId);
        }
        if (taskId != null && !taskId.isBlank()) {
            wrapper.eq(ProcessOperateLogPO::getTaskId, taskId);
        }
        if (operator != null && !operator.isBlank()) {
            wrapper.like(ProcessOperateLogPO::getOperator, operator);
        }
        if (action != null && !action.isBlank()) {
            wrapper.eq(ProcessOperateLogPO::getAction, action);
        }
        if (startTime != null) {
            wrapper.ge(ProcessOperateLogPO::getOperateTime, startTime);
        }
        if (endTime != null) {
            wrapper.le(ProcessOperateLogPO::getOperateTime, endTime);
        }
        return wrapper;
    }

    /**
     * PO 列表转领域模型列表。
     */
    private List<ProcessOperateLog> toDomainList(List<ProcessOperateLogPO> poList) {
        if (poList == null) {
            return List.of();
        }
        return poList.stream()
                .map(this::toDomain)
                .collect(Collectors.toList());
    }

    /**
     * 持久化模型转领域模型（逐字段，禁反射/BeanUtils）。
     */
    private ProcessOperateLog toDomain(ProcessOperateLogPO po) {
        if (po == null) {
            return null;
        }
        return ProcessOperateLog.builder()
                .id(po.getId())
                .logId(po.getLogId())
                .processInstanceId(po.getProcessInstanceId())
                .stepInstanceId(po.getStepInstanceId())
                .taskId(po.getTaskId())
                .operator(po.getOperator())
                .operatorName(po.getOperatorName())
                .operateType(po.getOperateType())
                .operateContent(po.getOperateContent())
                .action(po.getAction())
                .comment(po.getComment())
                .approvalResult(po.getApprovalResult())
                .beforeStatus(po.getBeforeStatus())
                .afterStatus(po.getAfterStatus())
                .operateTime(po.getOperateTime())
                .createTime(po.getCreateTime())
                .ipAddress(po.getIpAddress())
                .userAgent(po.getUserAgent())
                .extraData(po.getExtraData())
                .createBy(po.getCreateBy())
                .delFlag(po.getDelFlag())
                .build();
    }

    /**
     * 领域模型转持久化模型（逐字段，禁反射/BeanUtils）。
     */
    private ProcessOperateLogPO toPO(ProcessOperateLog log) {
        if (log == null) {
            return null;
        }
        ProcessOperateLogPO po = new ProcessOperateLogPO();
        po.setId(log.getId());
        po.setLogId(log.getLogId());
        po.setProcessInstanceId(log.getProcessInstanceId());
        po.setStepInstanceId(log.getStepInstanceId());
        po.setTaskId(log.getTaskId());
        po.setOperator(log.getOperator());
        po.setOperatorName(log.getOperatorName());
        po.setOperateType(log.getOperateType());
        po.setOperateContent(log.getOperateContent());
        po.setAction(log.getAction());
        po.setComment(log.getComment());
        po.setApprovalResult(log.getApprovalResult());
        po.setBeforeStatus(log.getBeforeStatus());
        po.setAfterStatus(log.getAfterStatus());
        po.setOperateTime(log.getOperateTime());
        po.setCreateTime(log.getCreateTime());
        po.setIpAddress(log.getIpAddress());
        po.setUserAgent(log.getUserAgent());
        po.setExtraData(log.getExtraData());
        po.setCreateBy(log.getCreateBy());
        po.setDelFlag(log.getDelFlag());
        return po;
    }
    // ==================== AD-002 第八批新增（TaskNextStep/ProcessAdvanced/Model 注入端口化，薄委托） ====================

    /** {@inheritDoc} 自定义 SQL 原样转交，影响行数不做加工。 */
    @Override
    public int deleteByProcKey(String procKey) {
        return processOperateLogMapper.deleteByProcKey(procKey);
    }
}
