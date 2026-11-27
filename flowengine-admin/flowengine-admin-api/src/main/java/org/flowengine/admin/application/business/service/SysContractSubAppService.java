package org.flowengine.admin.application.business.service;

import org.flowengine.admin.domain.model.business.entity.SysContractChange;
import org.flowengine.admin.domain.model.business.entity.SysContractChangeDiff;
import org.flowengine.admin.domain.model.business.entity.SysContractInfo;
import org.flowengine.admin.domain.model.business.entity.SysContractInvoice;
import org.flowengine.admin.domain.model.business.entity.SysContractPaymentRecord;
import org.flowengine.admin.domain.model.business.entity.SysContractSettlement;
import org.flowengine.admin.domain.model.business.entity.SysContractTask;
import org.flowengine.admin.domain.model.business.entity.SysContractTaskComment;
import org.flowengine.admin.domain.model.business.entity.SysContractWorkOrder;
import org.flowengine.admin.domain.model.business.entity.SysContractWorkOrderReply;
import org.flowengine.admin.domain.model.business.repository.SysContractRepository;
import org.flowengine.admin.domain.model.business.repository.SysContractSubRepository;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * 合同子资源应用服务（发票 / 任务 / 工单 / 变更 / 结算 / 收付款记录）
 *
 * <p>20261104-chenweihua 与 {@link SysContractAppService} 分开：主表服务管的是「合同生命周期」
 * （状态机、审批、提醒、统计），这里管的是「挂在合同上的明细行」，两者的变更原因完全不同，
 * 合并成一个千余行的文件后谁也找不到谁。</p>
 *
 * <p>三件事在本类做，不下沉到仓储、不上浮到 Controller：</p>
 * <ul>
 *   <li><b>码值翻译</b>：typeName/statusName/priorityName 由字典现算。字典与前端 types.ts 的
 *       WORK_ORDER_TYPE_MAP / TASK_STATUS_MAP 等是同一份，在这里算好是为了让前端列表少一层映射；
 *       加一个码值只改一行常量。</li>
 *   <li><b>归属校验</b>：每条明细必须挂在一个真实存在的合同上。不校验的话，前端带上一个
 *       已删合同的 id 就能写进孤儿行：列表按 contract_id 过滤看不见它，合同却删不干净。</li>
 *   <li><b>派生值</b>：completedDate / completeTime、slaOverdue、变更与结算单号、结算统计。</li>
 * </ul>
 *
 * <p>事务只加在需要多条写操作的公开方法上（saveChange 写主行 + 差异子行、removeTask 删任务 + 删评论），
 * 单条 INSERT/UPDATE 自带原子性，加声明式事务只是多一次代理开销。</p>
 */
@Service
public class SysContractSubAppService {

    /** 单号日期段格式：BG20261104001 */
    private static final DateTimeFormatter NO_DATE = DateTimeFormatter.BASIC_ISO_DATE;

    /** 变更单号前缀 */
    private static final String CHANGE_NO_PREFIX = "BG";

    /** 结算单号前缀 */
    private static final String SETTLEMENT_NO_PREFIX = "JS";

    /** 已结算的判定口径：通过或已完成才算落袋，草稿/待审只进「待结算」 */
    private static final Set<String> SETTLED_STATUSES = Set.of(
        SysContractSettlement.STATUS_APPROVED, SysContractSettlement.STATUS_COMPLETED);

    /** 结算处于「还没定」的状态，计入待结算 */
    private static final Set<String> PENDING_SETTLE_STATUSES = Set.of(
        SysContractSettlement.STATUS_DRAFT, SysContractSettlement.STATUS_PENDING);

    /** 工单视为已结束、不再算超时的状态 */
    private static final Set<String> WORK_ORDER_FINISHED = Set.of(
        SysContractWorkOrder.STATUS_COMPLETED, SysContractWorkOrder.STATUS_CLOSED,
        SysContractWorkOrder.STATUS_CANCELLED);

    private static final Set<String> TASK_STATUSES = Set.of(
        SysContractTask.STATUS_PENDING, SysContractTask.STATUS_PROCESSING,
        SysContractTask.STATUS_COMPLETED, SysContractTask.STATUS_CANCELLED);

    private static final Set<String> WORK_ORDER_STATUSES = Set.of(
        SysContractWorkOrder.STATUS_CREATED, SysContractWorkOrder.STATUS_ASSIGNED,
        SysContractWorkOrder.STATUS_PROCESSING, SysContractWorkOrder.STATUS_COMPLETED,
        SysContractWorkOrder.STATUS_CLOSED, SysContractWorkOrder.STATUS_CANCELLED);

    private static final Map<String, String> WORK_ORDER_TYPE_NAMES = Map.of(
        "consult", "咨询", "issue", "问题处理", "change", "变更请求",
        "complaint", "投诉", "other", "其他");

    private static final Map<String, String> WORK_ORDER_STATUS_NAMES = Map.of(
        "created", "已创建", "assigned", "已分配", "processing", "处理中",
        "completed", "已完成", "closed", "已关闭", "cancelled", "已取消");

    private static final Map<String, String> PRIORITY_NAMES = Map.of(
        "low", "低", "medium", "中", "high", "高", "urgent", "紧急");

    private static final Map<String, String> CHANGE_TYPE_NAMES = Map.of(
        "amount", "金额变更", "period", "工期变更", "term", "条款变更",
        "party", "主体变更", "other", "其他变更");

    private static final Map<String, String> CHANGE_STATUS_NAMES = Map.of(
        "draft", "草稿", "pending", "待审批", "approved", "已通过", "rejected", "已驳回");

    private static final Map<String, String> SETTLEMENT_STATUS_NAMES = Map.of(
        "draft", "草稿", "pending", "待审批", "approved", "已审批",
        "rejected", "已驳回", "completed", "已完成", "cancelled", "已取消");

    private final SysContractSubRepository subRepository;

    /** 只为校验合同是否存在、取合同金额，不借用主表做任何明细读写 */
    private final SysContractRepository contractRepository;

    public SysContractSubAppService(SysContractSubRepository subRepository,
                                    SysContractRepository contractRepository) {
        this.subRepository = subRepository;
        this.contractRepository = contractRepository;
    }

    /** 结算统计（前端 ContractSettlementStats） */
    public record SettlementStats(BigDecimal totalAmount, BigDecimal settledAmount,
                                  BigDecimal pendingAmount, BigDecimal unsettledAmount) {
    }

    // ==================================================================
    // 发票
    // ==================================================================

    public List<SysContractInvoice> listInvoices(Long contractId) {
        return subRepository.findInvoices(contractId);
    }

    /**
     * 保存发票：无 id 新增，有 id 整行覆盖。
     * certifyStatus / status / redFlushed 补默认值——前端新增表单没有这三项，
     * 落成 null 会撞上 NOT NULL 约束，报错信息还是数据库的约束名，用户看不懂。
     */
    public void saveInvoice(SysContractInvoice invoice) {
        requireContract(invoice.getContractId());
        if (isBlank(invoice.getCertifyStatus())) {
            invoice.setCertifyStatus("pending");
        }
        if (isBlank(invoice.getStatus())) {
            invoice.setStatus(SysContractInvoice.STATUS_PENDING);
        }
        if (invoice.getRedFlushed() == null) {
            invoice.setRedFlushed(Boolean.FALSE);
        }
        saveOrUpdate(invoice.getId(), invoice, subRepository::insertInvoice, subRepository::updateInvoice);
    }

    public void removeInvoice(Long id) {
        subRepository.deleteInvoiceById(id);
    }

    // ==================================================================
    // 任务
    // ==================================================================

    /**
     * 任务列表（带评论数）。
     *
     * <p>commentCount 走一次「只选 task_id + IN 本批任务」的查询后在内存累加，
     * 不是逐任务 count(*)——十个任务就是十条 count，切一次 Tab 变成十次往返。</p>
     */
    public List<SysContractTask> listTasks(Long contractId) {
        List<SysContractTask> tasks = subRepository.findTasks(contractId);
        if (tasks.isEmpty()) {
            return tasks;
        }
        Map<Long, Integer> counts = subRepository.countTaskComments(
            tasks.stream().map(SysContractTask::getId).toList());
        tasks.forEach(t -> t.setCommentCount(counts.getOrDefault(t.getId(), 0)));
        return tasks;
    }

    public void saveTask(SysContractTask task) {
        requireContract(task.getContractId());
        if (isBlank(task.getStatus())) {
            task.setStatus(SysContractTask.STATUS_PENDING);
        } else if (!TASK_STATUSES.contains(task.getStatus())) {
            throw new ServiceException("任务状态不合法：" + task.getStatus());
        }
        if (isBlank(task.getPriority())) {
            task.setPriority("medium");
        }
        if (task.getProgress() == null) {
            task.setProgress(0);
        }
        // 整行保存把状态改成已完成也要补完成日期，与 changeTaskStatus 同一个口径，
        // 否则同一张卡从两个入口完成，一个有日期一个没有。
        if (SysContractTask.STATUS_COMPLETED.equals(task.getStatus()) && task.getCompletedDate() == null) {
            task.setCompletedDate(LocalDate.now());
        }
        saveOrUpdate(task.getId(), task, subRepository::insertTask, subRepository::updateTask);
    }

    /**
     * 单独改状态：前端需求说明上的「完成 / 取消」按钮走这条。
     * 不复用 saveTask 的整行覆盖——那样点一次「完成」会把没填进请求体的描述、负责人清成空。
     */
    public void changeTaskStatus(Long id, String status) {
        if (!in(TASK_STATUSES, status)) {
            throw new ServiceException("任务状态不合法：" + status);
        }
        SysContractTask task = subRepository.findTaskById(id);
        if (task == null) {
            throw new ServiceException("任务不存在");
        }
        LocalDate completed = SysContractTask.STATUS_COMPLETED.equals(status)
            ? (task.getCompletedDate() != null ? task.getCompletedDate() : LocalDate.now())
            : null;
        subRepository.updateTaskStatus(id, status, completed);
    }

    /** 删任务连带删评论：留下孤儿行，评论数统计与合同级联清理都会对不上 */
    @Transactional(rollbackFor = Exception.class)
    public void removeTask(Long id) {
        subRepository.deleteTaskCommentsByTaskId(id);
        subRepository.deleteTaskById(id);
    }

    public List<SysContractTaskComment> listTaskComments(Long taskId) {
        return subRepository.findTaskComments(taskId);
    }

    /**
     * 追加评论。评论人取登录态，不采信前端传的 userId——
     * 否则任何人都能以他人名义在任务下留痕。
     */
    public Long addTaskComment(Long taskId, String content) {
        if (isBlank(content)) {
            throw new ServiceException("评论内容不能为空");
        }
        SysContractTask task = subRepository.findTaskById(taskId);
        if (task == null) {
            throw new ServiceException("任务不存在");
        }
        SysContractTaskComment comment = new SysContractTaskComment()
            .setTaskId(taskId)
            .setContractId(task.getContractId())
            .setContent(content.trim())
            .setUserId(LoginHelper.getUserId())
            .setUserName(LoginHelper.getNickName());
        subRepository.insertTaskComment(comment);
        return comment.getId();
    }

    // ==================================================================
    // 工单
    // ==================================================================

    public List<SysContractWorkOrder> listWorkOrders(Long contractId) {
        List<SysContractWorkOrder> list = subRepository.findWorkOrders(contractId);
        LocalDateTime now = LocalDateTime.now();
        list.forEach(w -> decorateWorkOrder(w, now));
        return list;
    }

    public void saveWorkOrder(SysContractWorkOrder w) {
        requireContract(w.getContractId());
        if (isBlank(w.getStatus())) {
            w.setStatus(SysContractWorkOrder.STATUS_CREATED);
        } else if (!WORK_ORDER_STATUSES.contains(w.getStatus())) {
            throw new ServiceException("工单状态不合法：" + w.getStatus());
        }
        if (isBlank(w.getPriority())) {
            w.setPriority("medium");
        }
        if (isBlank(w.getType())) {
            w.setType("consult");
        }
        // 进入完成态补完成时间，已有值一律保留：否则每改一次工单，完成时间就被刷成最新，
        // 满意度与时效统计全部失真。
        if (SysContractWorkOrder.STATUS_COMPLETED.equals(w.getStatus())) {
            SysContractWorkOrder old = w.getId() == null ? null : subRepository.findWorkOrderById(w.getId());
            w.setCompleteTime(old != null && old.getCompleteTime() != null
                ? old.getCompleteTime() : LocalDateTime.now());
        }
        if (w.getRequesterId() == null) {
            w.setRequesterId(LoginHelper.getUserId());
            w.setRequesterName(LoginHelper.getNickName());
        }
        saveOrUpdate(w.getId(), w, subRepository::insertWorkOrder, subRepository::updateWorkOrder);
    }

    /** 满意度评价：只补两列，不动工单状态与处理进度 */
    public void evaluateWorkOrder(Long id, Integer score, String comment) {
        if (score == null || score < 1 || score > 5) {
            throw new ServiceException("满意度评分需在 1-5 之间");
        }
        if (subRepository.findWorkOrderById(id) == null) {
            throw new ServiceException("工单不存在");
        }
        subRepository.updateWorkOrderEvaluation(id, score, trimToNull(comment));
    }

    /**
     * 删除工单。
     *
     * <p>20261105-chenweihua 起要先清它的回复，否则工单没了、时间轴却留在库里：
     * 回复只能按 work_order_id 查，工单一删就再也定位不到那批行（口径同 {@link #removeTask}）。</p>
     */
    @Transactional(rollbackFor = Exception.class)
    public void removeWorkOrder(Long id) {
        subRepository.deleteWorkOrderRepliesByWorkOrderId(id);
        subRepository.deleteWorkOrderById(id);
    }

    /**
     * 工单展示字段装配：三个中文名 + 是否超 SLA。
     *
     * <p>now 由调用方传同一个进来：一次列表里几十行各行取一次时间，翻页时前后两页的超时判定
     * 口径会飘；批量用同一时刻判定既省调用，结果也自洽。</p>
     */
    private void decorateWorkOrder(SysContractWorkOrder w, LocalDateTime now) {
        w.setTypeName(dictName(WORK_ORDER_TYPE_NAMES, w.getType()));
        w.setStatusName(dictName(WORK_ORDER_STATUS_NAMES, w.getStatus()));
        w.setPriorityName(dictName(PRIORITY_NAMES, w.getPriority()));
        w.setSlaOverdue(w.getExpectTime() != null
            && w.getExpectTime().isBefore(now)
            && !in(WORK_ORDER_FINISHED, w.getStatus()));
    }

    // ==================================================================
    // 工单回复（处理进展时间轴）
    // ==================================================================

    /** 某工单的全部回复，按时间正序（最早的在最上面），排序口径见适配器 */
    public List<SysContractWorkOrderReply> listWorkOrderReplies(Long workOrderId) {
        return subRepository.findWorkOrderReplies(workOrderId);
    }

    /**
     * 追加一条回复。
     *
     * <p>20261105-chenweihua 需求「任何人都可以一直回复」：这里不校验合同可见性、不校验
     * 是不是处理人、也不限条数与频次，所以调用方的 Controller 挂的是 {@code @SaCheckLogin}
     * 而不是 {@code oa:contract:*} 权限码——挂权限码的话，销售、外包这类没有合同编辑权的
     * 账号在工单下点提交只会拿到 403，需求当场就废了。剩下的校验只有两条硬约束：
     * 正文不能空、工单得存在（否则回复挂在一个查不到的 id 上，永远不可见）。</p>
     *
     * <p>只由 {@code content} 一个入参驱动：id 交给雪花、contractId 从工单反查、
     * userId/userName 取登录态。本模块的 POST 是整行覆盖语义，前端哪怕把整行 payload
     * 原样提交，这些字段也不会被采信，因此既伪造不了作者，也挂不到别人的工单下。</p>
     */
    public void addWorkOrderReply(Long workOrderId, String content) {
        if (isBlank(content)) {
            throw new ServiceException("回复内容不能为空");
        }
        SysContractWorkOrder order = subRepository.findWorkOrderById(workOrderId);
        if (order == null) {
            throw new ServiceException("工单不存在");
        }
        SysContractWorkOrderReply reply = new SysContractWorkOrderReply()
            .setWorkOrderId(workOrderId)
            // contractId 从工单反查而不取前端：这个冗余列的唯一用途是删合同时按它级联清理，
            // 采信前端就可能把回复挂到别的合同下，那行数据从此谁也清不掉。
            .setContractId(order.getContractId())
            .setContent(content.trim())
            .setUserId(LoginHelper.getUserId())
            .setUserName(LoginHelper.getNickName());
        subRepository.insertWorkOrderReply(reply);
    }

    // ==================================================================
    // 变更
    // ==================================================================

    public List<SysContractChange> listChanges(Long contractId) {
        List<SysContractChange> list = subRepository.findChanges(contractId);
        list.forEach(this::decorateChange);
        return list;
    }

    /** 变更详情：主行 + 差异明细。固定两次查询，不随差异行数增长 */
    public SysContractChange getChangeDetail(Long id) {
        SysContractChange change = requireChange(id);
        decorateChange(change);
        change.setDiffList(subRepository.findChangeDiffs(id));
        return change;
    }

    /**
     * 保存变更申请（含差异明细）。
     *
     * <p>差异行按「整表覆盖」先删后插：变更单只在草稿态可编辑，一次提交就是完整的一组差异，
     * 逐行 diff 出增删改三类操作要额外维护一份 id 对照，而行数才十几行，不值得。</p>
     *
     * <p>{@code diffs == null} 表示本次请求没带差异（只改了标题/原因），保留原有差异行；
     * 空列表才是「清空差异」，与主表 saveContract 的子表约定一致。</p>
     */
    @Transactional(rollbackFor = Exception.class)
    public Long saveChange(SysContractChange change, List<SysContractChangeDiff> diffs) {
        if (isBlank(change.getStatus())) {
            change.setStatus(SysContractChange.STATUS_DRAFT);
        } else if (!CHANGE_STATUS_NAMES.containsKey(change.getStatus())) {
            throw new ServiceException("变更状态不合法：" + change.getStatus());
        }
        if (isBlank(change.getChangeType())) {
            change.setChangeType("other");
        }

        requireContract(change.getContractId());
        if (change.getId() == null) {
            if (isBlank(change.getChangeNo())) {
                change.setChangeNo(nextChangeNo());
            }
            // 申请人以登录态为准：变更单一经通过就要动合同金额，前端传的申请人可以被伪造
            change.setApplicantId(LoginHelper.getUserId());
            change.setApplicantName(LoginHelper.getNickName());
            subRepository.insertChange(change);
        } else {
            if (isBlank(change.getChangeNo())) {
                // 编辑时没带单号就沿用原号：一张变更单从头到尾只能有一个号
                change.setChangeNo(requireChange(change.getId()).getChangeNo());
            }
            if (!subRepository.updateChange(change)) {
                throw new ServiceException("数据不存在或已被他人删除");
            }
        }
        Long id = change.getId();
        Long contractId = change.getContractId();

        if (diffs != null) {
            subRepository.deleteChangeDiffsByChangeId(id);
            List<SysContractChangeDiff> rows = diffs.stream()
                .filter(d -> !isBlank(d.getField()))
                .toList();
            for (SysContractChangeDiff d : rows) {
                d.setId(null).setChangeId(id).setContractId(contractId);
            }
            subRepository.insertChangeDiffs(rows);
        }
        return id;
    }

    @Transactional(rollbackFor = Exception.class)
    public void removeChange(Long id) {
        subRepository.deleteChangeById(id);
        subRepository.deleteChangeDiffsByChangeId(id);
    }

    /** 提交审批：只有草稿可以提交。重复点击不该把已通过的单子打回待审 */
    public void submitChange(Long id) {
        SysContractChange change = requireChange(id);
        if (!SysContractChange.STATUS_DRAFT.equals(change.getStatus())) {
            throw new ServiceException("只有草稿状态的变更可以提交");
        }
        subRepository.updateChangeStatus(id, SysContractChange.STATUS_PENDING, null, null, null);
    }

    /**
     * 审批变更。
     *
     * <p>只改变更单自身的状态，不动合同主表的金额：合同金额须以变更单为凭据另行编辑，
     * 在这里顺手改主表就成了「审批页看不到合同也被改了」，出问题时也无从回滚。</p>
     */
    public void approveChange(Long id, boolean approved, String comment) {
        SysContractChange change = requireChange(id);
        if (!SysContractChange.STATUS_PENDING.equals(change.getStatus())) {
            throw new ServiceException("只有待审批的变更可以审批");
        }
        subRepository.updateChangeStatus(id,
            approved ? SysContractChange.STATUS_APPROVED : SysContractChange.STATUS_REJECTED,
            LoginHelper.getUserId(), LoginHelper.getNickName(), trimToNull(comment));
    }

    private SysContractChange requireChange(Long id) {
        SysContractChange change = subRepository.findChangeById(id);
        if (change == null) {
            throw new ServiceException("变更申请不存在");
        }
        return change;
    }

    private void decorateChange(SysContractChange c) {
        c.setChangeTypeName(dictName(CHANGE_TYPE_NAMES, c.getChangeType()));
        c.setStatusName(dictName(CHANGE_STATUS_NAMES, c.getStatus()));
    }

    /**
     * 变更单号：BG + yyyyMMdd + 3 位流水。
     *
     * <p>流水取「当天已有条数 + 1」，与合同编号一样没加锁，并发下可能撞号。这里允许撞：
     * 单号上没有唯一约束，它只是给人看的单据编号；真要做幂等键就该用数据库序列，
     * 而不是在应用里补一轮重试。</p>
     */
    private String nextChangeNo() {
        return CHANGE_NO_PREFIX + LocalDate.now().format(NO_DATE)
            + String.format("%03d", subRepository.countChangeOfDay(LocalDate.now()) + 1);
    }

    // ==================================================================
    // 结算
    // ==================================================================

    public List<SysContractSettlement> listSettlements(Long contractId) {
        List<SysContractSettlement> list = subRepository.findSettlements(contractId);
        list.forEach(s -> s.setStatusName(dictName(SETTLEMENT_STATUS_NAMES, s.getStatus())));
        return list;
    }

    /**
     * 结算统计。
     *
     * <p>四个数在已取回的结算行上累加得出，不再发四条 SUM SQL：本方法已经拿到该合同的全部结算行，
     * 聚合查询反而是两次往返换一次。合同金额取自主表 contractMoney。</p>
     */
    public SettlementStats settlementStats(Long contractId) {
        SysContractInfo contract = contractRepository.findById(contractId);
        BigDecimal total = contract == null || contract.getContractMoney() == null
            ? BigDecimal.ZERO : contract.getContractMoney();
        BigDecimal settled = BigDecimal.ZERO;
        BigDecimal pending = BigDecimal.ZERO;
        for (SysContractSettlement s : subRepository.findSettlements(contractId)) {
            if (s.getAmount() == null) {
                continue;
            }
            if (in(SETTLED_STATUSES, s.getStatus())) {
                settled = settled.add(s.getAmount());
            } else if (in(PENDING_SETTLE_STATUSES, s.getStatus())) {
                pending = pending.add(s.getAmount());
            }
        }
        // 结算可以超合同金额（追加结算），未结算为负时按 0 显示，剩下的差额在列表里对账
        BigDecimal unsettled = total.subtract(settled);
        return new SettlementStats(total, settled, pending, unsettled.max(BigDecimal.ZERO));
    }

    public void saveSettlement(SysContractSettlement s) {
        requireContract(s.getContractId());
        if (isBlank(s.getStatus())) {
            s.setStatus(SysContractSettlement.STATUS_DRAFT);
        }
        if (isBlank(s.getSettlementType())) {
            s.setSettlementType(SysContractSettlement.TYPE_FINAL);
        }
        if (isBlank(s.getSettlementNo())) {
            s.setSettlementNo(nextSettlementNo());
        }
        saveOrUpdate(s.getId(), s, subRepository::insertSettlement, subRepository::updateSettlement);
    }

    /** 提交结算：草稿 -> 待审，同时记下提交人 */
    public void submitSettlement(Long id) {
        SysContractSettlement s = subRepository.findSettlementById(id);
        if (s == null) {
            throw new ServiceException("结算单不存在");
        }
        if (!SysContractSettlement.STATUS_DRAFT.equals(s.getStatus())) {
            throw new ServiceException("只有草稿状态的结算可以提交");
        }
        subRepository.updateSettlementStatus(id, SysContractSettlement.STATUS_PENDING,
            LoginHelper.getUserId(), LoginHelper.getNickName());
    }

    public void removeSettlement(Long id) {
        subRepository.deleteSettlementById(id);
    }

    private String nextSettlementNo() {
        return SETTLEMENT_NO_PREFIX + LocalDate.now().format(NO_DATE)
            + String.format("%03d", subRepository.countSettlementOfDay(LocalDate.now()) + 1);
    }

    // ==================================================================
    // 收付款记录
    // ==================================================================

    public List<SysContractPaymentRecord> listPaymentRecords(Long contractId) {
        return subRepository.findPaymentRecords(contractId);
    }

    /**
     * 保存收付流水。
     *
     * <p>不动主表的 gathering / payment 汇总：那两个字段由合同编辑页维护，
     * 这里再加一层「流水累加到主表」就有两处能改同一个数、且互相覆盖。
     * 需要按流水核对时，页面对的是本表与付款计划表，不是主表汇总。</p>
     */
    public void savePaymentRecord(SysContractPaymentRecord record) {
        requireContract(record.getContractId());
        if (record.getPaymentTime() == null) {
            record.setPaymentTime(LocalDateTime.now());
        }
        saveOrUpdate(record.getId(), record,
            subRepository::insertPaymentRecord, subRepository::updatePaymentRecord);
    }

    public void removePaymentRecord(Long id) {
        subRepository.deletePaymentRecordById(id);
    }

    // ==================================================================
    // 通用
    // ==================================================================

    /**
     * 新增或整行覆盖。
     *
     * <p>更新失败必须报错而不是静默成功：明细行的 id 来自前端上一次列表，用户开着页面时
     * 同事已经把该行删掉，静默返回会让页面以为保存好了，界面上那行却再也不出现。</p>
     */
    private <T> void saveOrUpdate(Long id, T entity,
                                  Consumer<T> inserter,
                                  Predicate<T> updater) {
        if (id == null) {
            inserter.accept(entity);
            return;
        }
        if (!updater.test(entity)) {
            throw new ServiceException("数据不存在或已被他人删除");
        }
    }

    /**
     * 校验明细挂靠的合同存在。
     *
     * <p>contractId 为空也要挡：明细行没有合同归属就是永久孤儿行，
     * 任何合同的列表都查不到它，也没有入口能删。</p>
     */
    private void requireContract(Long contractId) {
        if (contractId == null) {
            throw new ServiceException("缺少合同ID");
        }
        if (contractRepository.findById(contractId) == null) {
            throw new ServiceException("合同不存在或已删除");
        }
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }

    /**
     * 字典翻译。
     *
     * <p>先挡 null：{@code Map.of} 造出的不可变 Map 内部用键的 hashCode 定位，传 null 直接 NPE。
     * 库里 type/status/priority 这些列虽有默认值，但历史脏数据或前端漏传仍可能落空，
     * 一个空码值不该让整张列表 500。</p>
     */
    private static String dictName(Map<String, String> dict, String code) {
        return code == null ? null : dict.getOrDefault(code, code);
    }

    /** 同上：{@code Set.of(...).contains(null)} 同样抛 NPE，状态列可能为空时统一走这里 */
    private static boolean in(Set<String> codes, String code) {
        return code != null && codes.contains(code);
    }

    private static String trimToNull(String s) {
        if (s == null) {
            return null;
        }
        String t = s.trim();
        return t.isEmpty() ? null : t;
    }
}
