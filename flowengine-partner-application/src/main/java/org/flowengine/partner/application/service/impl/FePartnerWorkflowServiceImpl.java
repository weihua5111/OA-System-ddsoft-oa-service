package org.flowengine.partner.application.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.application.cmd.PartnerWorkflowHandleCmd;
import org.flowengine.partner.application.service.FePartnerWorkflowService;
import org.flowengine.partner.application.support.PartnerAudit;
import org.flowengine.partner.application.support.PartnerWorkflowSla;
import org.flowengine.partner.application.support.PortalTradeCalc;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerApprovalTask;
import org.flowengine.partner.domain.entity.FePartnerApprovalTrail;
import org.flowengine.partner.domain.enums.PartnerApprovalStatusEnum;
import org.flowengine.partner.domain.query.FePartnerApprovalTaskQuery;
import org.flowengine.partner.domain.repository.FePartnerApprovalTaskRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

/**
 * 统一审批待办应用服务实现（契约 05 卷 §5.9 专项族 workflow / 附录 A.100.20，真源 demo/workflow.ts）。
 *
 * <p>20261116-chenweihua：只注入 Repository 端口（00 卷分层铁律）。SLA 后端派生 slaResult（transient，无库列）；
 * 列表按 SLA 权重内存排序+分页（已处理 3 → 超时 0 → 临期 1 → 常规 2，同级剩余天数升序；跨 source 派生计算零裸 SQL，
 * 故仓储 selectList 无分页 order id asc，本层排序后 subList 分页）。keyword 过滤 title/bizNo/submitter（demo 含 partnerName，省略，§5.13）。</p>
 *
 * <p>handle 统一四动作 approve/reject/delegate/withdraw，守卫逐条拦截（非 join，文案逐字复刻 demo）：
 * approve/reject 查 isOpen + 审批人（reject 不查审批人≠提交人）+ 意见；delegate 查 isOpen + 转办人 + 转办对象（意见空回落「转办处理」）；
 * withdraw 查 isOpen + 仅提交人（blank actor 亦落此条）+ 撤回原因。轨迹只追加（readTrail/appendTrail，JSON 数组）。
 * 无 version，update 不做乐观锁（update==0 仅防并发删除）。</p>
 */
@Slf4j
@Service("partnerWorkflowService")
@RequiredArgsConstructor
public class FePartnerWorkflowServiceImpl implements FePartnerWorkflowService {

    private final FePartnerApprovalTaskRepository approvalTaskRepository;

    private static final int MAX_PAGE_SIZE = 500;
    private static final int DEFAULT_PAGE_SIZE = 10;
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";

    /** JSON 文本列解析器：trail 对象数组统一经它解析，解析失败按空数组兜底（自有实例，单测可用） */
    private static final ObjectMapper JSON = new ObjectMapper();

    @Override
    public PageResult<FePartnerApprovalTask> pageTask(int pageNum, int pageSize, FePartnerApprovalTaskQuery query) {
        int pn = normalizePageNum(pageNum);
        int ps = normalizePageSize(pageSize);
        FePartnerApprovalTaskQuery q = query == null ? new FePartnerApprovalTaskQuery() : query;
        java.time.LocalDate today = PortalTradeCalc.today();
        List<FePartnerApprovalTask> all = new ArrayList<>(approvalTaskRepository.selectList(q));
        for (FePartnerApprovalTask t : all) {
            t.setSlaResult(PartnerWorkflowSla.slaResultOf(t.getSource(), t.getSubmittedAt(), today));
        }
        all.sort(Comparator
                .comparingInt((FePartnerApprovalTask t) -> PartnerWorkflowSla.weightOf(t.getSlaResult(), isOpen(t.getStatus())))
                .thenComparingLong(t -> PartnerWorkflowSla.remainDaysOf(t.getSource(), t.getSubmittedAt(), today)));
        int total = all.size();
        int from = Math.min((pn - 1) * ps, total);
        int to = Math.min(from + ps, total);
        List<FePartnerApprovalTask> rows = new ArrayList<>(all.subList(from, to));
        return PageResult.of(rows, total, pn, ps);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String handle(Long id, PartnerWorkflowHandleCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("审批处理信息不能为空");
        }
        String action = cmd.getAction();
        if (!isValidAction(action)) {
            throw new ServiceException("审批动作非法");
        }
        FePartnerApprovalTask task = id == null ? null : approvalTaskRepository.selectById(id);
        if (task == null) {
            throw new ServiceException("审批单不存在");
        }
        return switch (action) {
            case "approve" -> approve(task, cmd);
            case "reject" -> reject(task, cmd);
            case "delegate" -> delegate(task, cmd);
            case "withdraw" -> withdraw(task, cmd);
            default -> throw new ServiceException("审批动作非法");
        };
    }

    // ==================== 四动作（守卫逐条拦截，文案逐字复刻 demo） ====================

    private String approve(FePartnerApprovalTask task, PartnerWorkflowHandleCmd cmd) {
        if (!isOpen(task.getStatus())) {
            throw new ServiceException("该单据已处理，无法重复审批");
        }
        if (StringUtils.isBlank(cmd.getActor())) {
            throw new ServiceException("请填写审批人");
        }
        if (cmd.getActor().trim().equals(task.getSubmitter())) {
            throw new ServiceException("审批人不能与提交人相同（不相容职务分离）");
        }
        if (StringUtils.isBlank(cmd.getOpinion())) {
            throw new ServiceException("请填写审批意见");
        }
        task.setStatus(PartnerApprovalStatusEnum.APPROVED.getCode());
        appendTrail(task, cmd.getActor().trim(), "审批通过", cmd.getOpinion().trim(), task.getCurrentNode());
        stampUpdate(task);
        if (approvalTaskRepository.update(task) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
        return "审批通过：" + task.getTitle();
    }

    private String reject(FePartnerApprovalTask task, PartnerWorkflowHandleCmd cmd) {
        if (!isOpen(task.getStatus())) {
            throw new ServiceException("该单据已处理，无法重复审批");
        }
        if (StringUtils.isBlank(cmd.getActor())) {
            throw new ServiceException("请填写审批人");
        }
        if (StringUtils.isBlank(cmd.getOpinion())) {
            throw new ServiceException("请填写驳回原因");
        }
        task.setStatus(PartnerApprovalStatusEnum.REJECTED.getCode());
        appendTrail(task, cmd.getActor().trim(), "审批驳回", cmd.getOpinion().trim(), task.getCurrentNode());
        stampUpdate(task);
        if (approvalTaskRepository.update(task) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
        return "已驳回：" + task.getTitle();
    }

    private String delegate(FePartnerApprovalTask task, PartnerWorkflowHandleCmd cmd) {
        if (!isOpen(task.getStatus())) {
            throw new ServiceException("该单据已处理，无法转办");
        }
        if (StringUtils.isBlank(cmd.getActor())) {
            throw new ServiceException("请填写转办人");
        }
        if (StringUtils.isBlank(cmd.getDelegateTo())) {
            throw new ServiceException("请选择转办对象");
        }
        String delegateTo = cmd.getDelegateTo().trim();
        String opinion = StringUtils.isBlank(cmd.getOpinion()) ? "转办处理" : cmd.getOpinion().trim();
        task.setStatus(PartnerApprovalStatusEnum.DELEGATED.getCode());
        task.setDelegateTo(delegateTo);
        appendTrail(task, cmd.getActor().trim(), "转办给 " + delegateTo, opinion, task.getCurrentNode());
        stampUpdate(task);
        if (approvalTaskRepository.update(task) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
        return "已转办给 " + delegateTo;
    }

    private String withdraw(FePartnerApprovalTask task, PartnerWorkflowHandleCmd cmd) {
        if (!isOpen(task.getStatus())) {
            throw new ServiceException("该单据已处理，无法撤回");
        }
        String actor = cmd.getActor() == null ? "" : cmd.getActor().trim();
        if (!actor.equals(task.getSubmitter())) {
            throw new ServiceException("仅提交人可撤回该单据");
        }
        if (StringUtils.isBlank(cmd.getReason())) {
            throw new ServiceException("请填写撤回原因");
        }
        task.setStatus(PartnerApprovalStatusEnum.WITHDRAWN.getCode());
        appendTrail(task, actor, "撤回申请", cmd.getReason().trim(), "发起人");
        stampUpdate(task);
        if (approvalTaskRepository.update(task) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
        return "已撤回：" + task.getTitle();
    }

    // ==================== 内部工具 ====================

    /** 是否仍需处理（demo isOpenTask）：待提交 / 审批中；非法状态视为已处理 */
    private static boolean isOpen(String status) {
        PartnerApprovalStatusEnum s = PartnerApprovalStatusEnum.of(status);
        return s != null && s.isOpen();
    }

    private static boolean isValidAction(String action) {
        return "approve".equals(action) || "reject".equals(action)
                || "delegate".equals(action) || "withdraw".equals(action);
    }

    /** 解析审批轨迹 JSON；空/非法按空列表兜底并留 warn */
    private List<FePartnerApprovalTrail> readTrail(String json) {
        if (json == null || json.isBlank()) {
            return new ArrayList<>();
        }
        try {
            FePartnerApprovalTrail[] items = JSON.readValue(json, FePartnerApprovalTrail[].class);
            return items == null ? new ArrayList<>() : new ArrayList<>(Arrays.asList(items));
        } catch (Exception e) {
            log.warn("[伙伴·审批] 审批轨迹 JSON 解析失败，按空列表处理：{}", e.getMessage());
            return new ArrayList<>();
        }
    }

    /** 追加一条审批轨迹（at=今天，与 demo trail.push 同口径；轨迹只追加不修改） */
    private void appendTrail(FePartnerApprovalTask task, String actor, String action, String opinion, String node) {
        List<FePartnerApprovalTrail> trail = readTrail(task.getTrail());
        trail.add(new FePartnerApprovalTrail()
                .setAt(PortalTradeCalc.formatDate(PortalTradeCalc.today()))
                .setActor(actor)
                .setAction(action)
                .setOpinion(opinion)
                .setNode(node));
        task.setTrail(JSON.writeValueAsString(trail));
    }

    private void stampUpdate(FePartnerApprovalTask x) {
        x.setUpdateBy(PartnerAudit.username());
        x.setUpdateTime(LocalDateTime.now());
    }

    private static int normalizePageNum(int pageNum) {
        return pageNum <= 0 ? 1 : pageNum;
    }

    private static int normalizePageSize(int pageSize) {
        return pageSize <= 0 ? DEFAULT_PAGE_SIZE : Math.min(pageSize, MAX_PAGE_SIZE);
    }
}
