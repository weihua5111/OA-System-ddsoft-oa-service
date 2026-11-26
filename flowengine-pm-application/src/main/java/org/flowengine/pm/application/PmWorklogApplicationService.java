package org.flowengine.pm.application;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.pm.application.support.PmActivityRecorder;
import org.flowengine.pm.application.support.PmNoticeSender;
import org.flowengine.pm.application.support.PmPermissionChecker;
import org.flowengine.pm.domain.model.entity.PmCostRecord;
import org.flowengine.pm.domain.model.entity.PmMember;
import org.flowengine.pm.domain.model.entity.PmRate;
import org.flowengine.pm.domain.model.entity.PmTask;
import org.flowengine.pm.domain.model.entity.PmWorklog;
import org.flowengine.pm.domain.repository.PmCostRecordRepository;
import org.flowengine.pm.domain.repository.PmMemberRepository;
import org.flowengine.pm.domain.repository.PmRateRepository;
import org.flowengine.pm.domain.repository.PmTaskRepository;
import org.flowengine.pm.domain.repository.PmWorklogRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 工时应用服务（20261127-chenweihua，契约 05 §11）
 * <p>
 * 工时是成本闭环入口：create/红冲/删除即时联动任务 consumed/remaining（乐观锁+重试一次）；
 * approved 才按费率归集 pm_cost_record（红冲单 hours 为负 → 负数成本回退 AC）。
 * 同人同日 draft+submitted+approved 合计 12h 硬限、8h 软提示（不拒绝，返回消息由前端提示）。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PmWorklogApplicationService {

    private static final int MAX_PAGE_SIZE = 1000;
    private static final BigDecimal HOURS_MAX = new BigDecimal("24");
    private static final BigDecimal DAY_HARD_LIMIT = new BigDecimal("12");
    private static final BigDecimal DAY_SOFT_LIMIT = new BigDecimal("8");
    /** 计入当日合计的状态：rejected 已释放额度、deleted 由仓储过滤 */
    private static final List<String> DAY_COUNT_STATUSES = List.of("draft", "submitted", "approved");

    private final PmWorklogRepository worklogRepository;
    private final PmTaskRepository taskRepository;
    private final PmRateRepository rateRepository;
    private final PmCostRecordRepository costRecordRepository;
    private final PmMemberRepository memberRepository;
    private final PmPermissionChecker permission;
    private final PmActivityRecorder activityRecorder;
    private final PmNoticeSender noticeSender;

    public IPage<PmWorklog> page(Integer pageNum, Integer pageSize, Long projectId, Long taskId, Long userId,
                                 String status, String dateFrom, String dateTo) {
        Long effectiveUserId = userId;
        if (projectId != null) {
            permission.requireView(projectId);
            // 无审批权限者只能看本人，防止越权窥探他人工时
            if (!permission.hasPerm(projectId, "worklog:approve")) {
                effectiveUserId = LoginHelper.getUserId();
            }
        } else if (!permission.isSuperAdmin()) {
            // 跨项目查询无法逐项目判审批权限，非超管一律收敛到本人
            effectiveUserId = LoginHelper.getUserId();
        }
        return doPage(pageNum, pageSize, projectId, taskId, effectiveUserId, status, dateFrom, dateTo);
    }

    public IPage<PmWorklog> my(Integer pageNum, Integer pageSize, String status, String dateFrom, String dateTo) {
        return doPage(pageNum, pageSize, null, null, LoginHelper.getUserId(), status, dateFrom, dateTo);
    }

    private IPage<PmWorklog> doPage(Integer pageNum, Integer pageSize, Long projectId, Long taskId, Long userId,
                                    String status, String dateFrom, String dateTo) {
        int pn = pageNum == null || pageNum < 1 ? 1 : pageNum;
        int ps = pageSize == null || pageSize < 1 ? 10 : Math.min(pageSize, MAX_PAGE_SIZE);
        LocalDate from = parseDate(dateFrom);
        LocalDate to = parseDate(dateTo);
        LambdaQueryWrapper<PmWorklog> w = new LambdaQueryWrapper<>();
        w.eq(projectId != null, PmWorklog::getProjectId, projectId);
        w.eq(taskId != null, PmWorklog::getTaskId, taskId);
        w.eq(userId != null, PmWorklog::getUserId, userId);
        w.eq(StringUtils.isNotBlank(status), PmWorklog::getStatus, status);
        w.ge(from != null, PmWorklog::getWorkDate, from);
        w.le(to != null, PmWorklog::getWorkDate, to);
        w.orderByDesc(PmWorklog::getWorkDate).orderByDesc(PmWorklog::getCreateTime);
        return worklogRepository.selectPage(new Page<>(pn, ps), w);
    }

    /** 返回 {id, message?}：message 仅在当日合计超 8h 软限时携带，由前端提示 */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> create(PmWorklog cmd) {
        if (cmd.getProjectId() == null || cmd.getTaskId() == null) {
            throw new ServiceException("项目与任务不能为空");
        }
        if (cmd.getWorkDate() == null) {
            throw new ServiceException("工作日期不能为空");
        }
        permission.requireWritable(cmd.getProjectId());
        permission.require(cmd.getProjectId(), "worklog:add");
        validateHours(cmd.getHours(), false);
        if (cmd.getWorkDate().isAfter(LocalDate.now())) {
            throw new ServiceException("工作日期不能是未来日期");
        }
        requireTaskInProject(cmd.getTaskId(), cmd.getProjectId());
        Long userId = LoginHelper.getUserId();
        BigDecimal dayTotal = sumDayHours(userId, cmd.getWorkDate(), null).add(cmd.getHours());
        if (dayTotal.compareTo(DAY_HARD_LIMIT) > 0) {
            throw new ServiceException("当日工时合计 " + dayTotal.stripTrailingZeros().toPlainString()
                    + "h，超过 12 小时硬限，无法记录");
        }
        PmWorklog entity = new PmWorklog();
        entity.setProjectId(cmd.getProjectId());
        entity.setTaskId(cmd.getTaskId());
        entity.setUserId(userId);
        entity.setUserName(LoginHelper.getNickName());
        entity.setWorkDate(cmd.getWorkDate());
        entity.setHours(cmd.getHours());
        entity.setWorkType(StringUtils.isBlank(cmd.getWorkType()) ? "dev" : cmd.getWorkType());
        entity.setRemark(cmd.getRemark());
        entity.setStatus("draft");
        entity.setVersion(0);
        entity.setTenantId(LoginHelper.getTenantId());
        entity.setCreateBy(LoginHelper.getUserIdStr());
        entity.setCreateTime(LocalDateTime.now());
        entity.setDelFlag("0");
        worklogRepository.insert(entity);
        adjustTaskHours(cmd.getTaskId(), cmd.getHours());
        activityRecorder.record(cmd.getProjectId(), "worklog", entity.getId(), "create", null);
        Map<String, Object> out = new HashMap<>();
        out.put("id", String.valueOf(entity.getId()));
        if (dayTotal.compareTo(DAY_SOFT_LIMIT) > 0) {
            out.put("message", "记录成功，但当日工时合计已达 " + dayTotal.stripTrailingZeros().toPlainString()
                    + " 小时（超过 8 小时），请注意工作负荷");
        }
        return out;
    }

    @Transactional(rollbackFor = Exception.class)
    public Integer update(PmWorklog cmd) {
        PmWorklog existing = requireExisting(cmd.getId());
        permission.requireWritable(existing.getProjectId());
        permission.require(existing.getProjectId(), "worklog:add");
        requireOwnEditable(existing);
        boolean redFlush = existing.getRedFlushOf() != null;
        BigDecimal newHours = cmd.getHours() != null ? cmd.getHours() : existing.getHours();
        LocalDate newDate = cmd.getWorkDate() != null ? cmd.getWorkDate() : existing.getWorkDate();
        if (cmd.getHours() != null) {
            validateHours(cmd.getHours(), redFlush);
        }
        if (newDate.isAfter(LocalDate.now())) {
            throw new ServiceException("工作日期不能是未来日期");
        }
        boolean hoursChanged = cmd.getHours() != null && cmd.getHours().compareTo(existing.getHours()) != 0;
        boolean dateChanged = !newDate.equals(existing.getWorkDate());
        if (hoursChanged || dateChanged) {
            BigDecimal dayTotal = sumDayHours(existing.getUserId(), newDate, existing.getId()).add(newHours);
            if (dayTotal.compareTo(DAY_HARD_LIMIT) > 0) {
                throw new ServiceException("当日工时合计 " + dayTotal.stripTrailingZeros().toPlainString()
                        + "h，超过 12 小时硬限，无法保存");
            }
        }
        PmWorklog patch = new PmWorklog();
        patch.setId(existing.getId());
        patch.setHours(cmd.getHours());
        patch.setWorkDate(cmd.getWorkDate());
        patch.setWorkType(cmd.getWorkType());
        patch.setRemark(cmd.getRemark());
        patch.setUpdateBy(LoginHelper.getUserIdStr());
        patch.setUpdateTime(LocalDateTime.now());
        Integer expected = cmd.getVersion() != null ? cmd.getVersion() : existing.getVersion();
        int rows = worklogRepository.updateWithVersion(patch, expected);
        if (rows == 0) {
            throw new ServiceException("工时已被其他人修改，请刷新后重试", 409);
        }
        if (hoursChanged) {
            // 按差值联动任务，避免整额重复累计
            adjustTaskHours(existing.getTaskId(), cmd.getHours().subtract(existing.getHours()));
        }
        List<Map<String, Object>> diffs = activityRecorder.newDiffs();
        PmActivityRecorder.addIfChanged(diffs, "hours", existing.getHours(), newHours);
        PmActivityRecorder.addIfChanged(diffs, "workDate", existing.getWorkDate(), newDate);
        PmActivityRecorder.addIfChanged(diffs, "workType", existing.getWorkType(),
                cmd.getWorkType() != null ? cmd.getWorkType() : existing.getWorkType());
        activityRecorder.record(existing.getProjectId(), "worklog", existing.getId(), "update", diffs);
        return (existing.getVersion() == null ? 0 : existing.getVersion()) + 1;
    }

    @Transactional(rollbackFor = Exception.class)
    public void submit(List<Long> ids) {
        List<PmWorklog> logs = requireAllExist(ids);
        Long userId = LoginHelper.getUserId();
        Map<Long, List<PmWorklog>> byProject = new LinkedHashMap<>();
        for (PmWorklog w : logs) {
            if (!Objects.equals(w.getUserId(), userId)) {
                throw new ServiceException("只能提交本人的工时记录");
            }
            if (!"draft".equals(w.getStatus()) && !"rejected".equals(w.getStatus())) {
                throw new ServiceException("只有草稿或已驳回工时可提交（#" + w.getId() + "）");
            }
            permission.requireWritable(w.getProjectId());
            permission.require(w.getProjectId(), "worklog:add");
            byProject.computeIfAbsent(w.getProjectId(), k -> new ArrayList<>()).add(w);
        }
        for (PmWorklog w : logs) {
            PmWorklog patch = new PmWorklog();
            patch.setId(w.getId());
            patch.setStatus("submitted");
            patch.setUpdateBy(LoginHelper.getUserIdStr());
            patch.setUpdateTime(LocalDateTime.now());
            if (worklogRepository.updateWithVersion(patch, w.getVersion()) == 0) {
                throw new ServiceException("工时已被其他人修改，请刷新后重试", 409);
            }
            activityRecorder.record(w.getProjectId(), "worklog", w.getId(), "submit", null);
        }
        // 批量取回项目负责人，逐项目合并一条待审批通知，避免逐条轰炸
        LambdaQueryWrapper<PmMember> mw = new LambdaQueryWrapper<>();
        mw.in(PmMember::getProjectId, byProject.keySet()).eq(PmMember::getRoleCode, "owner");
        List<PmMember> owners = memberRepository.selectList(mw);
        for (Map.Entry<Long, List<PmWorklog>> e : byProject.entrySet()) {
            BigDecimal total = e.getValue().stream().map(PmWorklog::getHours)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            String content = LoginHelper.getNickName() + " 提交了 " + e.getValue().size() + " 条工时（合计 "
                    + total.stripTrailingZeros().toPlainString() + "h），待审批";
            for (PmMember owner : owners) {
                if (Objects.equals(owner.getProjectId(), e.getKey())) {
                    noticeSender.send(owner.getUserId(), e.getKey(), "worklog_submit", "工时待审批",
                            content, "worklog", e.getValue().get(0).getId());
                }
            }
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public void approve(List<Long> ids, boolean approved, String reason) {
        if (!approved && StringUtils.isBlank(reason)) {
            throw new ServiceException("驳回必须填写理由");
        }
        List<PmWorklog> logs = requireAllExist(ids);
        Map<Long, Boolean> checkedProjects = new HashMap<>();
        for (PmWorklog w : logs) {
            if (!"submitted".equals(w.getStatus())) {
                throw new ServiceException("只有已提交工时可审批（#" + w.getId() + "）");
            }
            if (checkedProjects.putIfAbsent(w.getProjectId(), Boolean.TRUE) == null) {
                permission.requireWritable(w.getProjectId());
                permission.require(w.getProjectId(), "worklog:approve");
            }
        }
        // 费率价目表为系统级小表，一次取回内存匹配，避免逐条查库
        List<PmRate> rates = approved ? rateRepository.selectList(new LambdaQueryWrapper<>()) : List.<PmRate>of();
        Map<String, String> roleByProjectUser = approved ? loadMemberRoles(logs) : Map.<String, String>of();
        String next = approved ? "approved" : "rejected";
        Map<String, List<PmWorklog>> notifyGroups = new LinkedHashMap<>();
        for (PmWorklog w : logs) {
            PmWorklog patch = new PmWorklog();
            patch.setId(w.getId());
            patch.setStatus(next);
            patch.setApproverId(LoginHelper.getUserId());
            patch.setApproverName(LoginHelper.getNickName());
            patch.setApprovedAt(LocalDateTime.now());
            if (!approved) {
                patch.setRejectReason(reason);
            }
            patch.setUpdateBy(LoginHelper.getUserIdStr());
            patch.setUpdateTime(LocalDateTime.now());
            if (worklogRepository.updateWithVersion(patch, w.getVersion()) == 0) {
                throw new ServiceException("工时已被其他人修改，请刷新后重试", 409);
            }
            if (approved) {
                collectCost(w, rates, roleByProjectUser);
            }
            activityRecorder.record(w.getProjectId(), "worklog", w.getId(), next,
                    List.of(PmActivityRecorder.diff("status", w.getStatus(), next)));
            notifyGroups.computeIfAbsent(w.getUserId() + ":" + w.getProjectId(), k -> new ArrayList<>()).add(w);
        }
        for (List<PmWorklog> group : notifyGroups.values()) {
            PmWorklog first = group.get(0);
            BigDecimal total = group.stream().map(PmWorklog::getHours)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            String content = "您提交的 " + group.size() + " 条工时（合计 "
                    + total.stripTrailingZeros().toPlainString() + "h）"
                    + (approved ? "已审批通过" : "被驳回：" + reason);
            noticeSender.send(first.getUserId(), first.getProjectId(), "worklog_approve_result",
                    "工时审批结果", content, "worklog", first.getId());
        }
    }

    /** 红冲：仅 approved 可冲；生成负数草稿单走正常 submit/approve，原记录不动 */
    @Transactional(rollbackFor = Exception.class)
    public Long redFlush(Long id) {
        PmWorklog original = requireExisting(id);
        permission.requireWritable(original.getProjectId());
        permission.require(original.getProjectId(), "worklog:add");
        // 契约「本人+审批」：记录人本人或持有审批权限者可发起
        if (!Objects.equals(original.getUserId(), LoginHelper.getUserId())) {
            permission.require(original.getProjectId(), "worklog:approve");
        }
        if (!"approved".equals(original.getStatus())) {
            throw new ServiceException("只有已通过的工时可红冲");
        }
        LambdaQueryWrapper<PmWorklog> dw = new LambdaQueryWrapper<>();
        dw.eq(PmWorklog::getRedFlushOf, id).ne(PmWorklog::getStatus, "rejected");
        if (worklogRepository.selectCount(dw) > 0) {
            throw new ServiceException("该工时已存在红冲单，不可重复红冲");
        }
        PmWorklog flush = new PmWorklog();
        flush.setProjectId(original.getProjectId());
        flush.setTaskId(original.getTaskId());
        flush.setUserId(original.getUserId());
        flush.setUserName(original.getUserName());
        flush.setWorkDate(original.getWorkDate());
        flush.setHours(original.getHours().negate());
        flush.setWorkType(original.getWorkType());
        flush.setRemark("红冲 #" + id);
        flush.setStatus("draft");
        flush.setRedFlushOf(id);
        flush.setVersion(0);
        flush.setTenantId(LoginHelper.getTenantId());
        flush.setCreateBy(LoginHelper.getUserIdStr());
        flush.setCreateTime(LocalDateTime.now());
        flush.setDelFlag("0");
        worklogRepository.insert(flush);
        adjustTaskHours(original.getTaskId(), flush.getHours());
        activityRecorder.record(original.getProjectId(), "worklog", flush.getId(), "red_flush",
                List.of(PmActivityRecorder.diff("redFlushOf", null, id)));
        return flush.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void delete(List<Long> ids) {
        List<PmWorklog> logs = requireAllExist(ids);
        for (PmWorklog w : logs) {
            permission.requireWritable(w.getProjectId());
            permission.require(w.getProjectId(), "worklog:add");
            requireOwnEditable(w);
            // 删除释放已占用工时：consumed/remaining 反向调整
            adjustTaskHours(w.getTaskId(), w.getHours().negate());
        }
        worklogRepository.deleteByIds(ids);
        for (PmWorklog w : logs) {
            activityRecorder.record(w.getProjectId(), "worklog", w.getId(), "delete", null);
        }
    }

    /** 按人/按工作类型汇总（仅 approved），内存聚合避免多次分组查询 */
    public Map<String, Object> stats(Long projectId, String dateFrom, String dateTo) {
        permission.requireView(projectId);
        LocalDate from = parseDate(dateFrom);
        LocalDate to = parseDate(dateTo);
        LambdaQueryWrapper<PmWorklog> w = new LambdaQueryWrapper<>();
        w.select(PmWorklog::getUserId, PmWorklog::getUserName, PmWorklog::getWorkType, PmWorklog::getHours);
        w.eq(PmWorklog::getProjectId, projectId).eq(PmWorklog::getStatus, "approved");
        w.ge(from != null, PmWorklog::getWorkDate, from);
        w.le(to != null, PmWorklog::getWorkDate, to);
        List<PmWorklog> logs = worklogRepository.selectList(w);
        Map<Long, BigDecimal> byUser = new LinkedHashMap<>();
        Map<Long, String> userNames = new HashMap<>();
        Map<String, BigDecimal> byType = new LinkedHashMap<>();
        BigDecimal total = BigDecimal.ZERO;
        for (PmWorklog l : logs) {
            byUser.merge(l.getUserId(), l.getHours(), BigDecimal::add);
            userNames.putIfAbsent(l.getUserId(), l.getUserName());
            byType.merge(l.getWorkType() == null ? "dev" : l.getWorkType(), l.getHours(), BigDecimal::add);
            total = total.add(l.getHours());
        }
        List<Map<String, Object>> userList = new ArrayList<>();
        byUser.forEach((uid, hours) -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("userId", String.valueOf(uid));
            m.put("userName", userNames.get(uid));
            m.put("hours", hours);
            userList.add(m);
        });
        List<Map<String, Object>> typeList = new ArrayList<>();
        byType.forEach((type, hours) -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("workType", type);
            m.put("hours", hours);
            typeList.add(m);
        });
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("totalHours", total);
        out.put("byUser", userList);
        out.put("byType", typeList);
        return out;
    }

    /** approved 归集成本：人费率优先，其次角色费率，再无默认 0；红冲单 hours 为负 → 负数成本回退 AC */
    private void collectCost(PmWorklog w, List<PmRate> rates, Map<String, String> roleByProjectUser) {
        LocalDate workDate = w.getWorkDate();
        BigDecimal rate = rates.stream()
                .filter(r -> Objects.equals(r.getUserId(), w.getUserId()))
                .filter(r -> r.getEffectiveFrom() == null || !r.getEffectiveFrom().isAfter(workDate))
                .max(Comparator.comparing(PmRate::getEffectiveFrom,
                        Comparator.nullsFirst(Comparator.naturalOrder())))
                .map(PmRate::getRate)
                .orElse(null);
        if (rate == null) {
            String roleCode = roleByProjectUser.get(w.getProjectId() + ":" + w.getUserId());
            if (roleCode != null) {
                rate = rates.stream()
                        .filter(r -> r.getUserId() == null && roleCode.equals(r.getRoleCode()))
                        .filter(r -> r.getEffectiveFrom() == null || !r.getEffectiveFrom().isAfter(workDate))
                        .max(Comparator.comparing(PmRate::getEffectiveFrom,
                                Comparator.nullsFirst(Comparator.naturalOrder())))
                        .map(PmRate::getRate)
                        .orElse(null);
            }
        }
        if (rate == null) {
            rate = BigDecimal.ZERO;
        }
        PmCostRecord cost = new PmCostRecord();
        cost.setProjectId(w.getProjectId());
        cost.setCostDate(workDate);
        cost.setSubject("labor");
        cost.setAmount(w.getHours().multiply(rate).setScale(2, RoundingMode.HALF_UP));
        cost.setSource("worklog");
        cost.setSourceId(w.getId());
        cost.setRemark((w.getRedFlushOf() != null ? "红冲回退 " : "工时归集 ") + w.getUserName()
                + " " + w.getHours().stripTrailingZeros().toPlainString() + "h × " + rate.toPlainString());
        cost.setTenantId(LoginHelper.getTenantId());
        cost.setCreateBy(LoginHelper.getUserIdStr());
        cost.setCreateTime(LocalDateTime.now());
        cost.setDelFlag("0");
        costRecordRepository.insert(cost);
    }

    /** key = projectId:userId，一次批量取回项目成员角色供费率匹配 */
    private Map<String, String> loadMemberRoles(List<PmWorklog> logs) {
        List<Long> projectIds = logs.stream().map(PmWorklog::getProjectId).distinct().toList();
        LambdaQueryWrapper<PmMember> mw = new LambdaQueryWrapper<>();
        mw.in(PmMember::getProjectId, projectIds);
        Map<String, String> out = new HashMap<>();
        for (PmMember m : memberRepository.selectList(mw)) {
            out.putIfAbsent(m.getProjectId() + ":" + m.getUserId(), m.getRoleCode());
        }
        return out;
    }

    /** 任务工时读-改-写带乐观锁；并发冲突重读重试一次，仍失败抛 409 由前端刷新 */
    private void adjustTaskHours(Long taskId, BigDecimal delta) {
        for (int attempt = 0; attempt < 2; attempt++) {
            PmTask task = taskRepository.selectById(taskId);
            if (task == null) {
                throw new ServiceException("任务不存在或已被删除");
            }
            PmTask patch = new PmTask();
            patch.setId(taskId);
            patch.setConsumedHours(nz(task.getConsumedHours()).add(delta).max(BigDecimal.ZERO));
            // 未填剩余估时的任务不臆造初值，仅在有值时按差值扣减/回补
            if (task.getRemainingHours() != null) {
                patch.setRemainingHours(task.getRemainingHours().subtract(delta).max(BigDecimal.ZERO));
            }
            patch.setUpdateBy(LoginHelper.getUserIdStr());
            patch.setUpdateTime(LocalDateTime.now());
            if (taskRepository.updateWithVersion(patch, task.getVersion()) > 0) {
                return;
            }
        }
        throw new ServiceException("任务已被其他人修改，请刷新后重试", 409);
    }

    private void requireTaskInProject(Long taskId, Long projectId) {
        PmTask task = taskRepository.selectById(taskId);
        if (task == null) {
            throw new ServiceException("任务不存在或已被删除");
        }
        if (!Objects.equals(task.getProjectId(), projectId)) {
            throw new ServiceException("任务不属于该项目，无法记录工时");
        }
    }

    private BigDecimal sumDayHours(Long userId, LocalDate workDate, Long excludeId) {
        LambdaQueryWrapper<PmWorklog> w = new LambdaQueryWrapper<>();
        w.select(PmWorklog::getHours);
        w.eq(PmWorklog::getUserId, userId).eq(PmWorklog::getWorkDate, workDate);
        w.in(PmWorklog::getStatus, DAY_COUNT_STATUSES);
        w.ne(excludeId != null, PmWorklog::getId, excludeId);
        return worklogRepository.selectList(w).stream()
                .map(PmWorklog::getHours).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private void requireOwnEditable(PmWorklog w) {
        if (!Objects.equals(w.getUserId(), LoginHelper.getUserId())) {
            throw new ServiceException("只能操作本人的工时记录");
        }
        if (!"draft".equals(w.getStatus()) && !"rejected".equals(w.getStatus())) {
            throw new ServiceException("已提交或已通过的工时不可修改/删除");
        }
    }

    private PmWorklog requireExisting(Long id) {
        PmWorklog w = id == null ? null : worklogRepository.selectById(id);
        if (w == null) {
            throw new ServiceException("工时记录不存在或已被删除");
        }
        return w;
    }

    private List<PmWorklog> requireAllExist(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择工时记录");
        }
        List<PmWorklog> logs = worklogRepository.selectByIds(ids);
        if (logs.size() != ids.stream().distinct().count()) {
            throw new ServiceException("部分工时记录不存在或已被删除");
        }
        return logs;
    }

    private void validateHours(BigDecimal hours, boolean redFlush) {
        if (hours == null) {
            throw new ServiceException("工时不能为空");
        }
        if (hours.abs().compareTo(HOURS_MAX) > 0) {
            throw new ServiceException("单条工时不能超过 24 小时");
        }
        if (redFlush && hours.signum() >= 0) {
            throw new ServiceException("红冲单工时必须为负数");
        }
        if (!redFlush && hours.signum() <= 0) {
            throw new ServiceException("工时必须大于 0");
        }
    }

    private static BigDecimal nz(BigDecimal v) {
        return v == null ? BigDecimal.ZERO : v;
    }

    private static LocalDate parseDate(String s) {
        if (StringUtils.isBlank(s)) {
            return null;
        }
        try {
            return LocalDate.parse(s.trim());
        } catch (DateTimeParseException e) {
            throw new ServiceException("日期格式错误，应为 yyyy-MM-dd：" + s);
        }
    }
}