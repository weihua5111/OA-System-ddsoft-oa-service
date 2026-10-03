package org.flowengine.avue.application.freeflow;

import com.baomidou.mybatisplus.core.metadata.IPage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.avue.domain.model.entity.FreeFlowCc;
import org.flowengine.avue.domain.model.entity.FreeFlowInst;
import org.flowengine.avue.domain.model.entity.FreeFlowTask;
import org.flowengine.avue.domain.repository.FreeFlowRepository;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Avue 自由流应用服务（计划 D2）
 * 20261003-chenweihua：邮件式人传人——收件人 1..N 串行棒次 + 抄送只读知会，
 * 零预置人员（决策 B）。与 Flowable 零耦合：不引 workflow 模块、不碰流程引擎的任何数据表。
* 队列模型：任务 seq 只在注入时单调递增（apply 按收件人序建 1..N，转交从
     * inst.seq 继续 +1），借 seq 表达式"同一批注入内部按序消化、批间回环续接"；
     * currentTaskId 只指向"当前可办"那一条，未来棒次不提前暴露。
     * 并发控制：处理走 finishTask + casAdvanceInstance 双 CAS，单事务内完成，
     * 任一 CAS 失败即整体回滚，杜绝一任务被办两次、或两人抢同一棒。
     */
@Slf4j
@RequiredArgsConstructor
@Service
public class AvueFreeFlowApplicationService {

    /** G5 超时默认守卫：任务创建后 72 小时（3 天）未处理即标定超时。
     *  与迁移脚本 fe_avue_freeflow_task.timeout_hours 默认值保持一致，常量单点，不散落两处 */
    static final int DEFAULT_TIMEOUT_HOURS = 72;

    private final FreeFlowRepository freeFlowRepository;

    /** apply：建实例 + 首棒队列 + 实例级抄送，单事务（业务行写入在 B4，失败由上游一起回滚） */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> apply(Long configId, String bizTable, String bizId, String title,
                                     List<String> targetUsers, List<String> ccUsers) {
        String starter = LoginHelper.getUserIdStr();
        if (starter == null || starter.isBlank()) {
            throw new ServiceException("无法获取当前登录用户");
        }
        if (configId == null) {
            throw new ServiceException("配置ID不能为空");
        }
        if (StringUtils.isBlank(bizTable) || StringUtils.isBlank(bizId)) {
            throw new ServiceException("业务数据定位信息缺失");
        }
        List<String> receivers = distinctNonBlank(targetUsers);
        if (receivers.isEmpty()) {
            throw new ServiceException("收件人至少选择 1 人");
        }

        FreeFlowInst inst = new FreeFlowInst()
            .setConfigId(configId).setBizTable(bizTable).setBizId(bizId).setTitle(title)
            .setStarter(starter).setStarterName(LoginHelper.getNickName())
            .setStatus("open").setSeq(receivers.size());
        freeFlowRepository.saveInst(inst);

        // 收件人按选择顺序建串行棒次；id 升序天然等于棒次顺序
        List<FreeFlowTask> tasks = new ArrayList<>(receivers.size());
        for (int i = 0; i < receivers.size(); i++) {
            tasks.add(new FreeFlowTask()
                .setInstId(inst.getId()).setSeq(i + 1)
                .setHandlerId(receivers.get(i)).setAction("pending").setReadFlag(0));
        }
        freeFlowRepository.saveTasks(tasks);

        // 首棒指针：第一条任务（seq=1）
        if (!freeFlowRepository.casAdvanceInstance(inst.getId(), null, tasks.get(0).getId(), null, null, null)) {
            throw new ServiceException("流程初始化失败，请重试");
        }

        List<String> ccs = distinctNonBlank(ccUsers);
        if (!ccs.isEmpty()) {
            List<FreeFlowCc> ccRows = new ArrayList<>(ccs.size());
            for (String uid : ccs) {
                ccRows.add(new FreeFlowCc()
                    .setInstId(inst.getId()).setTaskId(null)
                    .setUserId(uid).setReadFlag(0).setDelFlag(0));
            }
            freeFlowRepository.saveCcs(ccRows);
        }

        log.info("[FreeFlow] 发起成功 instId={} configId={} bizId={} 收件人={} 抄送={} 发起人={}",
            inst.getId(), configId, bizId, receivers.size(), ccs.size(), starter);
        return Map.of("instId", String.valueOf(inst.getId()),
            "firstTaskId", String.valueOf(tasks.get(0).getId()));
    }

    /**
     * handle：当前处理人办本棒。
     * approved=本棒通过、指针推进到下一棒（环形取棒：先取同批转交继承人的后继，
     *          无则回环原队列剩余棒次，无 pending 则实例 done）；
     * transferred=追加接棒人（可带实例级抄送 nextCcUsers）并指向第一人；
     * returned=退回发起人——等价于 transferred 给 [发起人]，发起人这一棒 approved 即接回
     *          原下游队列、rejected 即终止（实例状态恒为 open/done/cancel，与 4.6 DDL 对齐）；
     * rejected=实例终态 cancel，剩余 pending 棒次随实例离开 open 而永久失效。
     */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> handle(Long taskId, String action, String opinion,
                                      List<String> nextTargetUsers, List<String> nextCcUsers) {
        String me = LoginHelper.getUserIdStr();
        FreeFlowTask task = freeFlowRepository.getTask(taskId);
        if (task == null || !"pending".equals(task.getAction())) {
            throw new ServiceException("任务不存在或已处理");
        }
        if (!task.getHandlerId().equals(me)) {
            throw new ServiceException("只有当前处理人可以办理该任务");
        }
        FreeFlowInst inst = freeFlowRepository.getInst(task.getInstId());
        if (inst == null || !"open".equals(inst.getStatus())) {
            throw new ServiceException("流程不存在或已结束");
        }
        // 只有被实例指针指向的棒次可办（未来棒次拒绝提前处理；returned 后新注入棒次靠指针暴露）
        if (!taskId.equals(inst.getCurrentTaskId())) {
            throw new ServiceException("尚未轮到您处理");
        }
        LocalDateTime now = LocalDateTime.now();
        String nextAction = switch (action) {
            case "approved", "transferred", "rejected", "returned" -> action;
            default -> throw new ServiceException("不支持的处理动作: " + action);
        };

        // transferred / returned 同构：给一批接班人注入新棒并指向第一人；returned 的接班人恒为发起人
        if ("transferred".equals(nextAction) || "returned".equals(nextAction)) {
            List<String> successors = "returned".equals(nextAction)
                ? List.of(inst.getStarter())
                : distinctNonBlank(nextTargetUsers);
            if (successors.isEmpty()) {
                throw new ServiceException("转交必须指定接棒人");
            }
            if (!freeFlowRepository.finishTask(taskId, nextAction, opinion, now)) {
                throw new ServiceException("任务已被处理");   // CAS 失败=并发抢办
            }
            List<FreeFlowTask> injected = new ArrayList<>(successors.size());
            int seq = inst.getSeq();
            for (String uid : successors) {
                seq++;
                injected.add(new FreeFlowTask()
                    .setInstId(inst.getId()).setSeq(seq)
                    .setHandlerId(uid).setAction("pending").setReadFlag(0));
            }
            freeFlowRepository.saveTasks(injected);
            if (!freeFlowRepository.casAdvanceInstance(inst.getId(), taskId,
                    injected.get(0).getId(), seq, null, null)) {
                throw new ServiceException("流程已被他人推进，请刷新后重试");
            }
            // 20261003-chenweihua P2-1：转交/退回可随棒次追加实例级抄送（task_id=null，
            // 语意"知会"，与 apply 的 cc 口径一致）；approved/rejected 不新增（无新任务产生）
            List<String> ccs = distinctNonBlank(nextCcUsers);
            if (!ccs.isEmpty()) {
                List<FreeFlowCc> ccRows = new ArrayList<>(ccs.size());
                for (String uid : ccs) {
                    ccRows.add(new FreeFlowCc()
                        .setInstId(inst.getId()).setTaskId(null)
                        .setUserId(uid).setReadFlag(0).setDelFlag(0));
                }
                freeFlowRepository.saveCcs(ccRows);
            }
            log.info("[FreeFlow] {} instId={} taskId={} 接班{}人 抄送{}人", nextAction, inst.getId(), taskId, successors.size(), ccs.size());
            return Map.of("status", "open", "currentTaskId", String.valueOf(injected.get(0).getId()));
        }

        if (!freeFlowRepository.finishTask(taskId, nextAction, opinion, now)) {
            throw new ServiceException("任务已被处理");
        }

        if ("approved".equals(nextAction)) {
            // 20261003-chenweihua P1-2：环形取棒——先取同批转交继承人中的后继（seq>当前棒），
            // 无后继回环原队列剩余棒次；保证多继承人批次内部先消化、批间按序续接。
            FreeFlowTask next = freeFlowRepository.getNextPendingTask(inst.getId(), task.getSeq());
            if (next == null) {
                if (!freeFlowRepository.casAdvanceInstance(inst.getId(), taskId, null,
                        null, "done", now)) {
                    throw new ServiceException("流程已被他人推进，请刷新后重试");
                }
                log.info("[FreeFlow] 全部棒次完成 instId={}", inst.getId());
                return Map.of("status", "done", "currentTaskId", "");
            }
            if (!freeFlowRepository.casAdvanceInstance(inst.getId(), taskId,
                    next.getId(), null, null, null)) {
                throw new ServiceException("流程已被他人推进，请刷新后重试");
            }
            return Map.of("status", "open", "currentTaskId", String.valueOf(next.getId()));
        }

        // rejected：实例终态 cancel
        if (!freeFlowRepository.casAdvanceInstance(inst.getId(), taskId, null,
                null, "cancel", now)) {
            throw new ServiceException("流程已被他人推进，请刷新后重试");
        }
        log.info("[FreeFlow] 拒绝终止 instId={} 操作人={}", inst.getId(), me);
        return Map.of("status", "cancel", "currentTaskId", "");
    }

    /** todo：type=task 我的待办（仅指针当前棒）；type=cc 抄送我的。records 附实例信息，批量查无 N+1 */
    public Map<String, Object> todo(String type, int page, int limit) {
        String me = LoginHelper.getUserIdStr();
        Map<String, Object> rows;
        long total;
        if ("cc".equals(type)) {
            IPage<FreeFlowCc> p = freeFlowRepository.pageMyCc(me, page, limit);
            total = p.getTotal();
            List<Long> instIds = p.getRecords().stream().map(FreeFlowCc::getInstId).distinct().toList();
            Map<Long, FreeFlowInst> instMap = loadInstMap(instIds);
            List<Map<String, Object>> list = new ArrayList<>(p.getRecords().size());
            for (FreeFlowCc cc : p.getRecords()) {
                FreeFlowInst inst = instMap.get(cc.getInstId());
                list.add(Map.of(
                    "id", str(cc.getId()), "instId", str(cc.getInstId()),
                    "title", inst == null ? "" : nvl(inst.getTitle()),
                    "bizId", inst == null ? "" : nvl(inst.getBizId()),
                    "bizTable", inst == null ? "" : nvl(inst.getBizTable()),
                    "configId", inst == null ? "" : str(inst.getConfigId()),
                    "starterName", inst == null ? "" : nvl(inst.getStarterName()),
                    "readFlag", cc.getReadFlag() == null ? 0 : cc.getReadFlag(),
                    "createTime", cc.getCreateTime() == null ? "" : cc.getCreateTime().toString()));
            }
            rows = Map.of("records", list);
        } else {
            IPage<FreeFlowTask> p = freeFlowRepository.pageMyTasks(me, page, limit);
            total = p.getTotal();
            List<Long> instIds = p.getRecords().stream().map(FreeFlowTask::getInstId).distinct().toList();
            Map<Long, FreeFlowInst> instMap = loadInstMap(instIds);
            List<Map<String, Object>> list = new ArrayList<>(p.getRecords().size());
            for (FreeFlowTask t : p.getRecords()) {
                FreeFlowInst inst = instMap.get(t.getInstId());
                list.add(Map.of(
                    "id", str(t.getId()), "instId", str(t.getInstId()), "seq", t.getSeq(),
                    "title", inst == null ? "" : nvl(inst.getTitle()),
                    "bizId", inst == null ? "" : nvl(inst.getBizId()),
                    "bizTable", inst == null ? "" : nvl(inst.getBizTable()),
                    "configId", inst == null ? "" : str(inst.getConfigId()),
                    "status", inst == null ? "" : nvl(inst.getStatus()),
                    "createTime", t.getCreateTime() == null ? "" : t.getCreateTime().toString()));
            }
            rows = Map.of("records", list);
        }
        return Map.of("records", rows.get("records"), "total", total);
    }

    /** trace：实例全棒次轨迹（参与人可见：处理人/抄送人/发起人，防任意遍历） */
    public List<Map<String, Object>> trace(Long instId) {
        FreeFlowInst inst = freeFlowRepository.getInst(instId);
        if (inst == null) {
            throw new ServiceException("流程不存在");
        }
        String me = LoginHelper.getUserIdStr();
        if (!me.equals(inst.getStarter()) && !freeFlowRepository.isParticipant(instId, me)) {
            throw new ServiceException("无权查看该流程轨迹");
        }
        List<FreeFlowTask> tasks = freeFlowRepository.listTasksByInst(instId);
        Set<String> ids = new LinkedHashSet<>();
        tasks.forEach(t -> ids.add(t.getHandlerId()));
        Map<String, String> names = freeFlowRepository.resolveNames(ids);
        List<Map<String, Object>> result = new ArrayList<>(tasks.size());
        for (FreeFlowTask t : tasks) {
            result.add(Map.of(
                "id", str(t.getId()), "seq", t.getSeq(),
                "handlerId", nvl(t.getHandlerId()),
                "handlerName", names.getOrDefault(t.getHandlerId(), ""),
                "action", nvl(t.getAction()),
                "opinion", nvl(t.getOpinion()),
                "readFlag", t.getReadFlag() == null ? 0 : t.getReadFlag(),
                "createTime", t.getCreateTime() == null ? "" : t.getCreateTime().toString(),
                "finishTime", t.getFinishTime() == null ? "" : t.getFinishTime().toString()));
        }
        return result;
    }

    /**
     * G5 撤回：发起人可在当前待办任务尚未被处理时撤回整单。
     * 实例 open + 当前棒 pending 才允许；实例→recalled、指针清空、剩余 pending 任务→cancelled。
     * 已处理过的历史棒次保持不变（轨迹留痕），已结束（done/cancel/recalled）实例不可撤。
     * 并发正确性不靠先查后写：recallInst 单条 UPDATE...WHERE EXISTS 在事务提交点校验
     * "实例仍 open ∩ 指针未变 ∩ 当前棒仍 pending"，任一不满足立即判负，杜绝
     * "正在办理的任务被同期撤回"的竞态窗口。
     */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> recall(Long instId) {
        String me = LoginHelper.getUserIdStr();
        FreeFlowInst inst = freeFlowRepository.getInst(instId);
        if (inst == null) {
            throw new ServiceException("流程不存在");
        }
        if (!me.equals(inst.getStarter())) {
            throw new ServiceException("只有发起人可以撤回该流程");
        }
        if (!"open".equals(inst.getStatus())) {
            throw new ServiceException("流程已结束，无法撤回");
        }
        Long currentTaskId = inst.getCurrentTaskId();
        if (currentTaskId == null) {
            // open 实例必有指针；走到这说明数据异常，防御性拒绝，避免"找不到当前棒"误撤
            throw new ServiceException("流程已结束，无法撤回");
        }
        LocalDateTime now = LocalDateTime.now();
        if (!freeFlowRepository.recallInst(instId, currentTaskId, now)) {
            throw new ServiceException("任务已被处理，撤回失败");
        }
        int cancelled = freeFlowRepository.terminatePendingTasks(instId);
        log.info("[FreeFlow] 撤回成功 instId={} 发起人={} 终止待办={}", instId, me, cancelled);
        return Map.of("instId", String.valueOf(instId), "status", "recalled", "cancelledTasks", cancelled);
    }

    /**
     * G5 催办：发起人或相关人（处理人/抄送人）对待办中任务催办，仅落库+查询接口
     * （次数原子 +1、记录本次催办时间），不触发任何通知/Flowable 依赖。
     * 权限：发起人恒可催；其他人须 isParticipant（处理过本单或抄送过本单）。
     * 并发：urgeTask 用 action=pending 谓词 CAS，任务在发起与执行之间被处理则判负。
     */
    public Map<String, Object> urge(Long taskId) {
        String me = LoginHelper.getUserIdStr();
        FreeFlowTask task = freeFlowRepository.getTask(taskId);
        if (task == null || !"pending".equals(task.getAction())) {
            throw new ServiceException("任务不存在或已处理");
        }
        FreeFlowInst inst = freeFlowRepository.getInst(task.getInstId());
        if (inst == null || !"open".equals(inst.getStatus())) {
            throw new ServiceException("流程不存在或已结束");
        }
        if (!me.equals(inst.getStarter()) && !freeFlowRepository.isParticipant(inst.getId(), me)) {
            throw new ServiceException("无权催办该任务");
        }
        LocalDateTime now = LocalDateTime.now();
        if (!freeFlowRepository.urgeTask(taskId, now)) {
            throw new ServiceException("任务已被处理，无法催办");
        }
        FreeFlowTask fresh = freeFlowRepository.getTask(taskId);
        int count = fresh == null || fresh.getUrgeCount() == null ? 0 : fresh.getUrgeCount();
        log.info("[FreeFlow] 催办 taskId={} instId={} 催办人={} 累计={}", taskId, inst.getId(), me, count);
        return Map.of("taskId", String.valueOf(taskId), "urgeCount", count, "urgeTime", now.toString());
    }

    /**
     * G5 超时扫描（手动触发端点）：把"open 实例当前指针、仍 pending、且已超过
     * timeout_hours"的任务标定超时（timeout_flag=1）。只标记不阻塞——action 保持
     * pending，处理路由与 handle 完全不变；已标定/已处理任务跳过（markTaskTimeout
     * CAS 幂等，0 行不计入 marked）。单次 IN 查询取候选，循环内纯函数判定+单行 CAS，
     * 无 N+1 读实例；扫描失败不影响任何待办（标记天然可重入）。
     */
    public Map<String, Object> timeoutScan() {
        List<FreeFlowTask> candidates = freeFlowRepository.listTimeoutCandidates();
        LocalDateTime now = LocalDateTime.now();
        int marked = 0;
        for (FreeFlowTask t : candidates) {
            if (isOverdue(t, now) && freeFlowRepository.markTaskTimeout(t.getId(), now)) {
                marked++;
            }
        }
        log.info("[FreeFlow] 超时扫描 scanned={} marked={}", candidates.size(), marked);
        return Map.of("scanned", candidates.size(), "marked", marked);
    }

    /**
     * G5 超时判定纯函数：create_time + timeout_hours 严格早于 now 才算超时
     * （整点边界不算——"3 天未处理"语义是超过 3 天）；hours<=0=不设守卫；
     * hours 为 null 按 DEFAULT_TIMEOUT_HOURS=72 兜底（与建表默认值单点对齐）；
     * create_time 缺失绝不算超时（宁缓勿错，扫描可重入）。
     */
    static boolean isOverdue(FreeFlowTask task, LocalDateTime now) {
        if (task == null || task.getCreateTime() == null || now == null) {
            return false;
        }
        int hours = task.getTimeoutHours() == null ? DEFAULT_TIMEOUT_HOURS : task.getTimeoutHours();
        if (hours <= 0) {
            return false;
        }
        return task.getCreateTime().plusHours(hours).isBefore(now);
    }

    private Map<Long, FreeFlowInst> loadInstMap(List<Long> instIds) {
        if (instIds.isEmpty()) {
            return Map.of();
        }
        return freeFlowRepository.getInstByIds(instIds).stream()
            .collect(java.util.stream.Collectors.toMap(FreeFlowInst::getId, i -> i));
    }

    /** 去空白、去重（保持选择顺序——串行棒次顺序即用户勾选顺序） */
    private static List<String> distinctNonBlank(List<String> users) {
        if (users == null || users.isEmpty()) {
            return List.of();
        }
        return users.stream()
            .filter(s -> s != null && !s.isBlank())
            .map(String::trim)
            .distinct()
            .toList();
    }

    private static String str(Long v) {
        return v == null ? "" : String.valueOf(v);
    }

    private static String nvl(String v) {
        return v == null ? "" : v;
    }
}
