package org.flowengine.admin.domain.model.business.repository;

import org.flowengine.admin.domain.model.business.entity.SysContractChange;
import org.flowengine.admin.domain.model.business.entity.SysContractChangeDiff;
import org.flowengine.admin.domain.model.business.entity.SysContractInvoice;
import org.flowengine.admin.domain.model.business.entity.SysContractPaymentRecord;
import org.flowengine.admin.domain.model.business.entity.SysContractSettlement;
import org.flowengine.admin.domain.model.business.entity.SysContractTask;
import org.flowengine.admin.domain.model.business.entity.SysContractTaskComment;
import org.flowengine.admin.domain.model.business.entity.SysContractWorkOrder;
import org.flowengine.admin.domain.model.business.entity.SysContractWorkOrderReply;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * 合同子资源仓储（发票 / 任务 / 工单 / 变更 / 结算 / 收付款记录）
 *
 * <p>20261104-chenweihua 为什么单开一个端口而不塞进 {@link SysContractRepository}：</p>
 * <ul>
 *   <li>主表端口已有 30 多个方法，再把六组 28 个接口需要的读写并进去就是 70 个方法的巨型接口，
 *       改一处要通读全文件；按「主表 + 明细」和「子资源」分开，两边各自一眼看完。</li>
 *   <li>主表端口的统计聚合（record、XML SQL）与这里的纯 CRUD 没有任何共享逻辑，合并只是把
 *       两个不相关的变更原因耦合进同一个文件。</li>
 * </ul>
 *
 * <p>命名沿用本仓既有约定：findX / findXById / insertX / updateX / deleteXById。
 * 六组的读方法一律是「按合同ID取全量列表」——前端 28 个接口无一页分页，
 * 单个合同的子资源量级是几十行，分页只会在前端多一套无限滚动逻辑。</p>
 *
 * <p>性能红线同主表端口：不允许在循环里逐条读写。评论数是唯一的聚合需求，
 * 用 {@link #countTaskComments} 一次 GROUP BY 出全部任务的条数，禁止逐任务 count。</p>
 *
 * <p>写方法中的 updateX 全部是「显式 set 每一列」而不是 MP 的 updateById，
 * 原因见 {@code SysContractSubRepositoryAdapter#updateInvoice}：MP 默认忽略 null 字段，
 * 而这些表的可选项（备注、认证日期、处理人…）用户确实会删空再保存，
 * 用 updateById 会静默保留旧值，表现为「改了个寂寞」。</p>
 */
public interface SysContractSubRepository {

    // ==================== 发票 ====================

    /** 某合同的全部发票，按开票日期倒序 */
    List<SysContractInvoice> findInvoices(Long contractId);

    SysContractInvoice findInvoiceById(Long id);

    void insertInvoice(SysContractInvoice invoice);

    /** 全列覆盖更新（含 null），主键取自入参 */
    boolean updateInvoice(SysContractInvoice invoice);

    int deleteInvoiceById(Long id);

    // ==================== 任务 ====================

    /** 某合同的全部任务，按截止日期升序（无截止日期的 PG ASC 默认排最后） */
    List<SysContractTask> findTasks(Long contractId);

    SysContractTask findTaskById(Long id);

    void insertTask(SysContractTask task);

    boolean updateTask(SysContractTask task);

    /** 只改状态与完成日期，不动其它列：状态流转不能顺带把描述清空 */
    boolean updateTaskStatus(Long id, String status, LocalDate completedDate);

    int deleteTaskById(Long id);

    // ==================== 任务评论 ====================

    /** 某任务的全部评论，按时间正序 */
    List<SysContractTaskComment> findTaskComments(Long taskId);

    void insertTaskComment(SysContractTaskComment comment);

    /** 删任务时连带清掉评论，否则留下按 task_id 永远查不到的孤儿行 */
    int deleteTaskCommentsByTaskId(Long taskId);

    /**
     * 一次 GROUP BY 出这批任务各自的评论数。
     *
     * @return taskId -&gt; 评论条数；没有评论的任务不在 Map 里，调用方按缺省 0 处理
     */
    Map<Long, Integer> countTaskComments(Collection<Long> taskIds);

    // ==================== 工单 ====================

    /** 某合同的全部工单，按创建时间倒序 */
    List<SysContractWorkOrder> findWorkOrders(Long contractId);

    SysContractWorkOrder findWorkOrderById(Long id);

    void insertWorkOrder(SysContractWorkOrder workOrder);

    boolean updateWorkOrder(SysContractWorkOrder workOrder);

    /** 只写满意度两列：评价是补录动作，不能覆盖工单的处理进度 */
    boolean updateWorkOrderEvaluation(Long id, Integer score, String comment);

    int deleteWorkOrderById(Long id);

    // ==================== 工单回复 ====================

    /**
     * 某工单的全部回复，按时间正序（最早的在最上面）。
     *
     * <p>排序口径与任务评论相反：评论是「谁最后说了什么」的流水，回复时间轴是工单的处理进展，
     * 读的人要顺着「受理 → 处理 → 完成」的因果往下看，倒序会把结论摆在过程前面。</p>
     */
    List<SysContractWorkOrderReply> findWorkOrderReplies(Long workOrderId);

    void insertWorkOrderReply(SysContractWorkOrderReply reply);

    /** 删工单时连带清掉回复，否则留下按 work_order_id 永远查不到的孤儿行 */
    int deleteWorkOrderRepliesByWorkOrderId(Long workOrderId);

    // ==================== 合同变更 ====================

    /** 某合同的全部变更单，按创建时间倒序 */
    List<SysContractChange> findChanges(Long contractId);

    SysContractChange findChangeById(Long id);

    void insertChange(SysContractChange change);

    boolean updateChange(SysContractChange change);

    /**
     * 变更单状态流转。
     *
     * @param approverId 审批人，提交（draft-&gt;pending）时传 null 表示不记审批人
     */
    boolean updateChangeStatus(Long id, String status, Long approverId, String approverName, String approveComment);

    int deleteChangeById(Long id);

    // ==================== 变更差异明细 ====================

    /** 某变更单的全部差异行，按主键升序保证展示顺序稳定 */
    List<SysContractChangeDiff> findChangeDiffs(Long changeId);

    void insertChangeDiffs(List<SysContractChangeDiff> diffs);

    int deleteChangeDiffsByChangeId(Long changeId);

    /** 当天已有的变更单数，用于 BG+yyyyMMdd+3位 流水续号 */
    long countChangeOfDay(LocalDate day);

    // ==================== 合同结算 ====================

    /** 某合同的全部结算单，按结算日期倒序 */
    List<SysContractSettlement> findSettlements(Long contractId);

    SysContractSettlement findSettlementById(Long id);

    void insertSettlement(SysContractSettlement settlement);

    boolean updateSettlement(SysContractSettlement settlement);

    boolean updateSettlementStatus(Long id, String status, Long applicantId, String applicantName);

    int deleteSettlementById(Long id);

    /** 当天已有的结算单数，用于 JS+yyyyMMdd+3位 流水续号 */
    long countSettlementOfDay(LocalDate day);

    // ==================== 收付款记录 ====================

    /** 某合同的全部收付流水，按收付时间倒序 */
    List<SysContractPaymentRecord> findPaymentRecords(Long contractId);

    SysContractPaymentRecord findPaymentRecordById(Long id);

    void insertPaymentRecord(SysContractPaymentRecord record);

    boolean updatePaymentRecord(SysContractPaymentRecord record);

    int deletePaymentRecordById(Long id);

    // ==================== 级联清理 ====================

    /**
     * 删除合同时一并逻辑删除十三张子表。
     *
     * <p>20261104-chenweihua 必须带 task_comment 与 change_diff：这两张没有 contract_id 的话
     * 就得先查任务ID/变更ID 再 IN 删除，合同多时会踩 IN 长度上限，也会留下孤儿行。</p>
     */
    void deleteAllByContractIds(Collection<Long> contractIds);
}
