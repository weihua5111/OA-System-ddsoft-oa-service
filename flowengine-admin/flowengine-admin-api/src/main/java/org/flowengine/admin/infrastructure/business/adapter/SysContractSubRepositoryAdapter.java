package org.flowengine.admin.infrastructure.business.adapter;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import org.flowengine.admin.domain.model.business.entity.SysContractCaseProgress;
import org.flowengine.admin.domain.model.business.entity.SysContractChange;
import org.flowengine.admin.domain.model.business.entity.SysContractChangeDiff;
import org.flowengine.admin.domain.model.business.entity.SysContractDispute;
import org.flowengine.admin.domain.model.business.entity.SysContractEvidence;
import org.flowengine.admin.domain.model.business.entity.SysContractInvoice;
import org.flowengine.admin.domain.model.business.entity.SysContractPaymentRecord;
import org.flowengine.admin.domain.model.business.entity.SysContractRisk;
import org.flowengine.admin.domain.model.business.entity.SysContractSettlement;
import org.flowengine.admin.domain.model.business.entity.SysContractTask;
import org.flowengine.admin.domain.model.business.entity.SysContractTaskComment;
import org.flowengine.admin.domain.model.business.entity.SysContractWorkOrder;
import org.flowengine.admin.domain.model.business.entity.SysContractWorkOrderReply;
import org.flowengine.admin.domain.model.business.repository.SysContractSubRepository;
import org.flowengine.admin.infrastructure.business.mapper.SysContractCaseProgressMapper;
import org.flowengine.admin.infrastructure.business.mapper.SysContractChangeDiffMapper;
import org.flowengine.admin.infrastructure.business.mapper.SysContractChangeMapper;
import org.flowengine.admin.infrastructure.business.mapper.SysContractDisputeMapper;
import org.flowengine.admin.infrastructure.business.mapper.SysContractEvidenceMapper;
import org.flowengine.admin.infrastructure.business.mapper.SysContractInvoiceMapper;
import org.flowengine.admin.infrastructure.business.mapper.SysContractPaymentRecordMapper;
import org.flowengine.admin.infrastructure.business.mapper.SysContractRiskMapper;
import org.flowengine.admin.infrastructure.business.mapper.SysContractSettlementMapper;
import org.flowengine.admin.infrastructure.business.mapper.SysContractTaskCommentMapper;
import org.flowengine.admin.infrastructure.business.mapper.SysContractTaskMapper;
import org.flowengine.admin.infrastructure.business.mapper.SysContractWorkOrderMapper;
import org.flowengine.admin.infrastructure.business.mapper.SysContractWorkOrderReplyMapper;
import org.springframework.stereotype.Repository;
import org.springframework.util.CollectionUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 合同子资源仓储适配器
 *
 * <p>20261104-chenweihua 三条贯穿全类的实现约定：</p>
 * <ol>
 *   <li><b>读</b>：六组都是「按合同ID取全量」，一条 {@code WHERE contract_id = ? AND del_flag = '0'}
 *       命中建在 (contract_id, del_flag) 上的复合索引，不需要 XML，也不需要分页。</li>
 *   <li><b>全列覆盖更新用显式 set</b>：MP 的 {@code updateById} 默认忽略 null 字段，
 *       而这些表里备注、认证日期、处理人这类可选项用户真的会清空再保存；
 *       走 updateById 就是「改了个寂寞」。逐列 set 看起来啰嗦，但哪一列会被覆盖一目了然，
 *       比给字段挂 {@code updateStrategy = IGNORED} 安全——后者会把只改状态的部分更新
 *       （{@code PUT /task/{id}/status}）变成整行清空。</li>
 *   <li><b>部分更新另开方法</b>：状态流转、满意度评价用 {@code lambdaUpdate().set(需要的列)}，
 *       只碰自己那几列，避免「评价工单顺带重置了进度」。</li>
 * </ol>
 *
 * <p>评论计数是唯一聚合需求，实现方式是「只 SELECT task_id 一列 + Java 分组计数」，
 * 而不是 {@code selectMaps + GROUP BY}：一列 int8 的行数就是评论数，量级最多几十行，
 * 换来的是类型确定的 key（selectMaps 的 Map 键是否按 mapUnderscoreToCamelCase 转换
 * 取决于 MyBatis 版本，这里不值得赌）。</p>
 */
@Repository
public class SysContractSubRepositoryAdapter implements SysContractSubRepository {

    private final SysContractInvoiceMapper invoiceMapper;
    private final SysContractTaskMapper taskMapper;
    private final SysContractTaskCommentMapper taskCommentMapper;
    private final SysContractWorkOrderMapper workOrderMapper;
    private final SysContractWorkOrderReplyMapper workOrderReplyMapper;
    private final SysContractChangeMapper changeMapper;
    private final SysContractChangeDiffMapper changeDiffMapper;
    private final SysContractSettlementMapper settlementMapper;
    private final SysContractPaymentRecordMapper paymentRecordMapper;
    /** 风险域：sys_contract_risk（Tab9） */
    private final SysContractRiskMapper riskMapper;
    /** 纠纷域：sys_contract_dispute / sys_contract_evidence / sys_contract_case_progress（Tab23） */
    private final SysContractDisputeMapper disputeMapper;
    private final SysContractEvidenceMapper evidenceMapper;
    private final SysContractCaseProgressMapper caseProgressMapper;

    public SysContractSubRepositoryAdapter(SysContractInvoiceMapper invoiceMapper,
                                           SysContractTaskMapper taskMapper,
                                           SysContractTaskCommentMapper taskCommentMapper,
                                           SysContractWorkOrderMapper workOrderMapper,
                                           SysContractWorkOrderReplyMapper workOrderReplyMapper,
                                           SysContractChangeMapper changeMapper,
                                           SysContractChangeDiffMapper changeDiffMapper,
                                           SysContractSettlementMapper settlementMapper,
                                           SysContractPaymentRecordMapper paymentRecordMapper,
                                           SysContractRiskMapper riskMapper,
                                           SysContractDisputeMapper disputeMapper,
                                           SysContractEvidenceMapper evidenceMapper,
                                           SysContractCaseProgressMapper caseProgressMapper) {
        this.invoiceMapper = invoiceMapper;
        this.taskMapper = taskMapper;
        this.taskCommentMapper = taskCommentMapper;
        this.workOrderMapper = workOrderMapper;
        this.workOrderReplyMapper = workOrderReplyMapper;
        this.changeMapper = changeMapper;
        this.changeDiffMapper = changeDiffMapper;
        this.settlementMapper = settlementMapper;
        this.paymentRecordMapper = paymentRecordMapper;
        this.riskMapper = riskMapper;
        this.disputeMapper = disputeMapper;
        this.evidenceMapper = evidenceMapper;
        this.caseProgressMapper = caseProgressMapper;
    }

    // ==================== 发票 ====================

    @Override
    public List<SysContractInvoice> findInvoices(Long contractId) {
        return invoiceMapper.selectList(Wrappers.<SysContractInvoice>lambdaQuery()
            .eq(SysContractInvoice::getContractId, contractId)
            .orderByDesc(SysContractInvoice::getInvoiceDate)
            .orderByDesc(SysContractInvoice::getId));
    }

    @Override
    public SysContractInvoice findInvoiceById(Long id) {
        return invoiceMapper.selectById(id);
    }

    @Override
    public void insertInvoice(SysContractInvoice invoice) {
        invoiceMapper.insert(invoice);
    }

    @Override
    public boolean updateInvoice(SysContractInvoice s) {
        return invoiceMapper.update(null, Wrappers.<SysContractInvoice>lambdaUpdate()
            .eq(SysContractInvoice::getId, s.getId())
            .set(SysContractInvoice::getContractId, s.getContractId())
            .set(SysContractInvoice::getType, s.getType())
            .set(SysContractInvoice::getInvoiceType, s.getInvoiceType())
            .set(SysContractInvoice::getTitle, s.getTitle())
            .set(SysContractInvoice::getTaxRate, s.getTaxRate())
            .set(SysContractInvoice::getAmount, s.getAmount())
            .set(SysContractInvoice::getTaxAmount, s.getTaxAmount())
            .set(SysContractInvoice::getInvoiceNo, s.getInvoiceNo())
            .set(SysContractInvoice::getInvoiceDate, s.getInvoiceDate())
            .set(SysContractInvoice::getCertifyStatus, s.getCertifyStatus())
            .set(SysContractInvoice::getCertifyDate, s.getCertifyDate())
            .set(SysContractInvoice::getRedFlushed, s.getRedFlushed())
            .set(SysContractInvoice::getRedFlushDate, s.getRedFlushDate())
            .set(SysContractInvoice::getStatus, s.getStatus())
            .set(SysContractInvoice::getRemark, s.getRemark())) > 0;
    }

    @Override
    public int deleteInvoiceById(Long id) {
        return invoiceMapper.deleteById(id);
    }

    // ==================== 任务 ====================

    @Override
    public List<SysContractTask> findTasks(Long contractId) {
        return taskMapper.selectList(Wrappers.<SysContractTask>lambdaQuery()
            .eq(SysContractTask::getContractId, contractId)
            // 无截止日期的行 PG 的 ASC 默认排在最后，不用额外写 NULLS LAST
            .orderByAsc(SysContractTask::getDueDate)
            .orderByAsc(SysContractTask::getId));
    }

    @Override
    public SysContractTask findTaskById(Long id) {
        return taskMapper.selectById(id);
    }

    @Override
    public void insertTask(SysContractTask task) {
        taskMapper.insert(task);
    }

    @Override
    public boolean updateTask(SysContractTask t) {
        return taskMapper.update(null, Wrappers.<SysContractTask>lambdaUpdate()
            .eq(SysContractTask::getId, t.getId())
            .set(SysContractTask::getContractId, t.getContractId())
            .set(SysContractTask::getTitle, t.getTitle())
            .set(SysContractTask::getDescription, t.getDescription())
            .set(SysContractTask::getStatus, t.getStatus())
            .set(SysContractTask::getPriority, t.getPriority())
            .set(SysContractTask::getAssigneeId, t.getAssigneeId())
            .set(SysContractTask::getAssigneeName, t.getAssigneeName())
            .set(SysContractTask::getAssigneeAvatar, t.getAssigneeAvatar())
            .set(SysContractTask::getDueDate, t.getDueDate())
            .set(SysContractTask::getStartDate, t.getStartDate())
            .set(SysContractTask::getCompletedDate, t.getCompletedDate())
            .set(SysContractTask::getProgress, t.getProgress())) > 0;
    }

    @Override
    public boolean updateTaskStatus(Long id, String status, LocalDate completedDate) {
        var wrapper = Wrappers.<SysContractTask>lambdaUpdate()
            .eq(SysContractTask::getId, id)
            .set(SysContractTask::getStatus, status)
            .set(SysContractTask::getCompletedDate, completedDate);
        // 只有「完成」才把进度钉到 100；回退成待办/取消不该顺手把已填的进度清零，
        // 也不该在这一句里无脑 set null——那是把「不改」写成「改成空」。
        if (SysContractTask.STATUS_COMPLETED.equals(status)) {
            wrapper.set(SysContractTask::getProgress, 100);
        }
        return taskMapper.update(null, wrapper) > 0;
    }

    @Override
    public int deleteTaskById(Long id) {
        return taskMapper.deleteById(id);
    }

    // ==================== 任务评论 ====================

    @Override
    public List<SysContractTaskComment> findTaskComments(Long taskId) {
        return taskCommentMapper.selectList(Wrappers.<SysContractTaskComment>lambdaQuery()
            .eq(SysContractTaskComment::getTaskId, taskId)
            .orderByAsc(SysContractTaskComment::getId));
    }

    @Override
    public void insertTaskComment(SysContractTaskComment comment) {
        taskCommentMapper.insert(comment);
    }

    @Override
    public int deleteTaskCommentsByTaskId(Long taskId) {
        return taskCommentMapper.delete(Wrappers.<SysContractTaskComment>lambdaQuery()
            .eq(SysContractTaskComment::getTaskId, taskId));
    }

    @Override
    public Map<Long, Integer> countTaskComments(Collection<Long> taskIds) {
        if (CollectionUtils.isEmpty(taskIds)) {
            return Collections.emptyMap();
        }
        // 只取 task_id 一列，行数即评论数；Java 侧累加计数，一次查询出全部任务的条数。
        // 不用 selectMaps + GROUP BY：Map 的键是否被 mapUnderscoreToCamelCase 转换取决于 MyBatis 版本，
        // 这里不值得为此赌一次，代价只是几十行 int8 的内存累加。
        List<SysContractTaskComment> rows = taskCommentMapper.selectList(
            Wrappers.<SysContractTaskComment>lambdaQuery()
                .select(SysContractTaskComment::getTaskId)
                .in(SysContractTaskComment::getTaskId, taskIds));
        Map<Long, Integer> counts = new HashMap<>();
        for (SysContractTaskComment row : rows) {
            counts.merge(row.getTaskId(), 1, Integer::sum);
        }
        return counts;
    }

    // ==================== 工单 ====================

    @Override
    public List<SysContractWorkOrder> findWorkOrders(Long contractId) {
        return workOrderMapper.selectList(Wrappers.<SysContractWorkOrder>lambdaQuery()
            .eq(SysContractWorkOrder::getContractId, contractId)
            .orderByDesc(SysContractWorkOrder::getCreateTime)
            .orderByDesc(SysContractWorkOrder::getId));
    }

    @Override
    public SysContractWorkOrder findWorkOrderById(Long id) {
        return workOrderMapper.selectById(id);
    }

    @Override
    public void insertWorkOrder(SysContractWorkOrder workOrder) {
        workOrderMapper.insert(workOrder);
    }

    @Override
    public boolean updateWorkOrder(SysContractWorkOrder w) {
        return workOrderMapper.update(null, Wrappers.<SysContractWorkOrder>lambdaUpdate()
            .eq(SysContractWorkOrder::getId, w.getId())
            .set(SysContractWorkOrder::getContractId, w.getContractId())
            .set(SysContractWorkOrder::getTitle, w.getTitle())
            .set(SysContractWorkOrder::getType, w.getType())
            .set(SysContractWorkOrder::getDescription, w.getDescription())
            .set(SysContractWorkOrder::getStatus, w.getStatus())
            .set(SysContractWorkOrder::getPriority, w.getPriority())
            .set(SysContractWorkOrder::getRequesterId, w.getRequesterId())
            .set(SysContractWorkOrder::getRequesterName, w.getRequesterName())
            .set(SysContractWorkOrder::getHandlerId, w.getHandlerId())
            .set(SysContractWorkOrder::getHandlerName, w.getHandlerName())
            .set(SysContractWorkOrder::getHandlerAvatar, w.getHandlerAvatar())
            .set(SysContractWorkOrder::getExpectTime, w.getExpectTime())
            .set(SysContractWorkOrder::getCompleteTime, w.getCompleteTime())
            .set(SysContractWorkOrder::getSatisfactionScore, w.getSatisfactionScore())
            .set(SysContractWorkOrder::getSatisfactionComment, w.getSatisfactionComment())) > 0;
    }

    @Override
    public boolean updateWorkOrderEvaluation(Long id, Integer score, String comment) {
        return workOrderMapper.update(null, Wrappers.<SysContractWorkOrder>lambdaUpdate()
            .eq(SysContractWorkOrder::getId, id)
            .set(SysContractWorkOrder::getSatisfactionScore, score)
            .set(SysContractWorkOrder::getSatisfactionComment, comment)) > 0;
    }

    @Override
    public int deleteWorkOrderById(Long id) {
        return workOrderMapper.deleteById(id);
    }

    // ==================== 工单回复 ====================

    @Override
    public List<SysContractWorkOrderReply> findWorkOrderReplies(Long workOrderId) {
        return workOrderReplyMapper.selectList(Wrappers.<SysContractWorkOrderReply>lambdaQuery()
            .eq(SysContractWorkOrderReply::getWorkOrderId, workOrderId)
            // 正序：时间轴要「最早的处理进展在最上面」。createTime 是 MP 自动填充的，
            // 同一毫秒内的多条靠雪花 id 兜底（id 本身随时间单调），保证翻页/刷新顺序稳定。
            .orderByAsc(SysContractWorkOrderReply::getCreateTime)
            .orderByAsc(SysContractWorkOrderReply::getId));
    }

    @Override
    public void insertWorkOrderReply(SysContractWorkOrderReply reply) {
        workOrderReplyMapper.insert(reply);
    }

    @Override
    public int deleteWorkOrderRepliesByWorkOrderId(Long workOrderId) {
        return workOrderReplyMapper.delete(Wrappers.<SysContractWorkOrderReply>lambdaQuery()
            .eq(SysContractWorkOrderReply::getWorkOrderId, workOrderId));
    }

    // ==================== 合同变更 ====================

    @Override
    public List<SysContractChange> findChanges(Long contractId) {
        return changeMapper.selectList(Wrappers.<SysContractChange>lambdaQuery()
            .eq(SysContractChange::getContractId, contractId)
            .orderByDesc(SysContractChange::getCreateTime)
            .orderByDesc(SysContractChange::getId));
    }

    @Override
    public SysContractChange findChangeById(Long id) {
        return changeMapper.selectById(id);
    }

    @Override
    public void insertChange(SysContractChange change) {
        changeMapper.insert(change);
    }

    @Override
    public boolean updateChange(SysContractChange c) {
        return changeMapper.update(null, Wrappers.<SysContractChange>lambdaUpdate()
            .eq(SysContractChange::getId, c.getId())
            .set(SysContractChange::getContractId, c.getContractId())
            .set(SysContractChange::getChangeNo, c.getChangeNo())
            .set(SysContractChange::getChangeType, c.getChangeType())
            .set(SysContractChange::getTitle, c.getTitle())
            .set(SysContractChange::getContent, c.getContent())
            .set(SysContractChange::getReason, c.getReason())
            .set(SysContractChange::getOriginalValue, c.getOriginalValue())
            .set(SysContractChange::getNewValue, c.getNewValue())
            .set(SysContractChange::getAmountChange, c.getAmountChange())
            .set(SysContractChange::getStatus, c.getStatus())
            .set(SysContractChange::getApplicantId, c.getApplicantId())
            .set(SysContractChange::getApplicantName, c.getApplicantName())
            .set(SysContractChange::getApplyTime, c.getApplyTime())) > 0;
    }

    @Override
    public boolean updateChangeStatus(Long id, String status, Long approverId, String approverName, String approveComment) {
        // 审批三列只在有审批人时才 set：提交（draft->pending）不该把上一轮的审批意见抹掉
        var wrapper = Wrappers.<SysContractChange>lambdaUpdate()
            .eq(SysContractChange::getId, id)
            .set(SysContractChange::getStatus, status);
        // 20261105-chenweihua 补 applyTime：变更单的「申请时间」原本没人写 —— saveChange 只填
        // applicantId/Name，本方法以前只在 approverId != null 时写 approveTime，于是 draft→pending
        // 之后 apply_time 仍是 NULL，前端列表「申请时间」列恒为「-」。口径与结算单一致
        // （见 updateSettlementStatus）：进入待审即视为正式申请，取当前时间。
        // 只在切到 pending 时写，审批（approved/rejected）不得覆盖首次申请时间，否则审批页
        // 看到的申请时间会被最后一次审批动作改写，与单据留痕的初衷相反。
        if (SysContractChange.STATUS_PENDING.equals(status)) {
            wrapper.set(SysContractChange::getApplyTime, LocalDateTime.now());
        }
        if (approverId != null) {
            wrapper.set(SysContractChange::getApproverId, approverId)
                .set(SysContractChange::getApproverName, approverName)
                .set(SysContractChange::getApproveTime, LocalDateTime.now())
                .set(SysContractChange::getApproveComment, approveComment);
        }
        return changeMapper.update(null, wrapper) > 0;
    }

    @Override
    public int deleteChangeById(Long id) {
        return changeMapper.deleteById(id);
    }

    // ==================== 变更差异明细 ====================

    @Override
    public List<SysContractChangeDiff> findChangeDiffs(Long changeId) {
        return changeDiffMapper.selectList(Wrappers.<SysContractChangeDiff>lambdaQuery()
            .eq(SysContractChangeDiff::getChangeId, changeId)
            .orderByAsc(SysContractChangeDiff::getId));
    }

    @Override
    public void insertChangeDiffs(List<SysContractChangeDiff> diffs) {
        if (CollectionUtils.isEmpty(diffs)) {
            return;
        }
        // insertBatch 内部按批 multi-values，一行一个 INSERT 会变成 N 次往返
        changeDiffMapper.insertBatch(diffs);
    }

    @Override
    public int deleteChangeDiffsByChangeId(Long changeId) {
        return changeDiffMapper.delete(Wrappers.<SysContractChangeDiff>lambdaQuery()
            .eq(SysContractChangeDiff::getChangeId, changeId));
    }

    @Override
    public long countChangeOfDay(LocalDate day) {
        return changeMapper.selectCount(Wrappers.<SysContractChange>lambdaQuery()
            .between(SysContractChange::getCreateTime, day.atStartOfDay(), day.plusDays(1).atStartOfDay()));
    }

    // ==================== 合同结算 ====================

    @Override
    public List<SysContractSettlement> findSettlements(Long contractId) {
        return settlementMapper.selectList(Wrappers.<SysContractSettlement>lambdaQuery()
            .eq(SysContractSettlement::getContractId, contractId)
            .orderByDesc(SysContractSettlement::getSettlementDate)
            .orderByDesc(SysContractSettlement::getId));
    }

    @Override
    public SysContractSettlement findSettlementById(Long id) {
        return settlementMapper.selectById(id);
    }

    @Override
    public void insertSettlement(SysContractSettlement settlement) {
        settlementMapper.insert(settlement);
    }

    @Override
    public boolean updateSettlement(SysContractSettlement s) {
        return settlementMapper.update(null, Wrappers.<SysContractSettlement>lambdaUpdate()
            .eq(SysContractSettlement::getId, s.getId())
            .set(SysContractSettlement::getContractId, s.getContractId())
            .set(SysContractSettlement::getSettlementNo, s.getSettlementNo())
            .set(SysContractSettlement::getSettlementType, s.getSettlementType())
            .set(SysContractSettlement::getAmount, s.getAmount())
            .set(SysContractSettlement::getTaxAmount, s.getTaxAmount())
            .set(SysContractSettlement::getTaxRate, s.getTaxRate())
            .set(SysContractSettlement::getSettlementDate, s.getSettlementDate())
            .set(SysContractSettlement::getSettlementMethod, s.getSettlementMethod())
            .set(SysContractSettlement::getBasis, s.getBasis())
            .set(SysContractSettlement::getStatus, s.getStatus())
            .set(SysContractSettlement::getApplicantId, s.getApplicantId())
            .set(SysContractSettlement::getApplicantName, s.getApplicantName())
            .set(SysContractSettlement::getApplyTime, s.getApplyTime())) > 0;
    }

    @Override
    public boolean updateSettlementStatus(Long id, String status, Long applicantId, String applicantName) {
        var wrapper = Wrappers.<SysContractSettlement>lambdaUpdate()
            .eq(SysContractSettlement::getId, id)
            .set(SysContractSettlement::getStatus, status);
        // 提交人才算「申请」，草稿阶段不覆盖已有申请人
        if (applicantId != null) {
            wrapper.set(SysContractSettlement::getApplicantId, applicantId)
                .set(SysContractSettlement::getApplicantName, applicantName)
                .set(SysContractSettlement::getApplyTime, LocalDateTime.now());
        }
        return settlementMapper.update(null, wrapper) > 0;
    }

    @Override
    public int deleteSettlementById(Long id) {
        return settlementMapper.deleteById(id);
    }

    @Override
    public long countSettlementOfDay(LocalDate day) {
        return settlementMapper.selectCount(Wrappers.<SysContractSettlement>lambdaQuery()
            .between(SysContractSettlement::getCreateTime, day.atStartOfDay(), day.plusDays(1).atStartOfDay()));
    }

    // ==================== 收付款记录 ====================

    @Override
    public List<SysContractPaymentRecord> findPaymentRecords(Long contractId) {
        return paymentRecordMapper.selectList(Wrappers.<SysContractPaymentRecord>lambdaQuery()
            .eq(SysContractPaymentRecord::getContractId, contractId)
            .orderByDesc(SysContractPaymentRecord::getPaymentTime)
            .orderByDesc(SysContractPaymentRecord::getId));
    }

    @Override
    public SysContractPaymentRecord findPaymentRecordById(Long id) {
        return paymentRecordMapper.selectById(id);
    }

    @Override
    public void insertPaymentRecord(SysContractPaymentRecord record) {
        paymentRecordMapper.insert(record);
    }

    @Override
    public boolean updatePaymentRecord(SysContractPaymentRecord r) {
        return paymentRecordMapper.update(null, Wrappers.<SysContractPaymentRecord>lambdaUpdate()
            .eq(SysContractPaymentRecord::getId, r.getId())
            .set(SysContractPaymentRecord::getContractId, r.getContractId())
            .set(SysContractPaymentRecord::getPlanId, r.getPlanId())
            .set(SysContractPaymentRecord::getAmount, r.getAmount())
            .set(SysContractPaymentRecord::getPaymentTime, r.getPaymentTime())
            .set(SysContractPaymentRecord::getPaymentMethod, r.getPaymentMethod())
            .set(SysContractPaymentRecord::getPayer, r.getPayer())
            .set(SysContractPaymentRecord::getPayee, r.getPayee())
            .set(SysContractPaymentRecord::getRemarks, r.getRemarks())) > 0;
    }

    @Override
    public int deletePaymentRecordById(Long id) {
        return paymentRecordMapper.deleteById(id);
    }

    // ==================== 级联清理 ====================

    @Override
    public void deleteAllByContractIds(Collection<Long> contractIds) {
        if (CollectionUtils.isEmpty(contractIds)) {
            return;
        }
        invoiceMapper.delete(Wrappers.<SysContractInvoice>lambdaQuery()
            .in(SysContractInvoice::getContractId, contractIds));
        taskCommentMapper.delete(Wrappers.<SysContractTaskComment>lambdaQuery()
            .in(SysContractTaskComment::getContractId, contractIds));
        taskMapper.delete(Wrappers.<SysContractTask>lambdaQuery()
            .in(SysContractTask::getContractId, contractIds));
        // 回复排在工单之前清：工单一旦被逻辑删，它的 id 就再也不会出现在任何查询里，
        // 这批行只能靠冗余的 contract_id 一条 UPDATE 带走。
        workOrderReplyMapper.delete(Wrappers.<SysContractWorkOrderReply>lambdaQuery()
            .in(SysContractWorkOrderReply::getContractId, contractIds));
        workOrderMapper.delete(Wrappers.<SysContractWorkOrder>lambdaQuery()
            .in(SysContractWorkOrder::getContractId, contractIds));
        changeDiffMapper.delete(Wrappers.<SysContractChangeDiff>lambdaQuery()
            .in(SysContractChangeDiff::getContractId, contractIds));
        changeMapper.delete(Wrappers.<SysContractChange>lambdaQuery()
            .in(SysContractChange::getContractId, contractIds));
        settlementMapper.delete(Wrappers.<SysContractSettlement>lambdaQuery()
            .in(SysContractSettlement::getContractId, contractIds));
        paymentRecordMapper.delete(Wrappers.<SysContractPaymentRecord>lambdaQuery()
            .in(SysContractPaymentRecord::getContractId, contractIds));
        // Tab9 风险：按合同ID直接清
        riskMapper.delete(Wrappers.<SysContractRisk>lambdaQuery()
            .in(SysContractRisk::getContractId, contractIds));
        // Tab23 纠纷：证据/进度都冗余了 contract_id，一并带走
        disputeMapper.delete(Wrappers.<SysContractDispute>lambdaQuery()
            .in(SysContractDispute::getContractId, contractIds));
        evidenceMapper.delete(Wrappers.<SysContractEvidence>lambdaQuery()
            .in(SysContractEvidence::getContractId, contractIds));
        caseProgressMapper.delete(Wrappers.<SysContractCaseProgress>lambdaQuery()
            .in(SysContractCaseProgress::getContractId, contractIds));
    }
}
