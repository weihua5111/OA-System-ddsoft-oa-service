package org.flowengine.oaproject.task.application.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantIsolationGuard;
import org.flowengine.oaproject.task.application.dto.OaTaskCheckItemCreateDTO;
import org.flowengine.oaproject.task.application.dto.OaTaskCheckItemVO;
import org.flowengine.oaproject.task.application.dto.OaTaskCheckProgressVO;
import org.flowengine.oaproject.task.application.dto.OaTaskCheckRecordCreateDTO;
import org.flowengine.oaproject.task.application.dto.OaTaskCheckRecordVO;
import org.flowengine.oaproject.task.application.service.OaTaskCheckItemService;
import org.flowengine.oaproject.task.application.service.OaTaskLogService;
import org.flowengine.oaproject.task.domain.model.CollabTaskCheckRecord;
import org.flowengine.oaproject.task.domain.model.CollabTaskChecklist;
import org.flowengine.oaproject.task.domain.model.CollabTask;
import org.flowengine.oaproject.task.domain.model.CollabTaskMember;
import org.flowengine.oaproject.task.domain.repository.CollabTaskCheckRecordStorePort;
import org.flowengine.oaproject.task.domain.repository.CollabTaskChecklistStorePort;
import org.flowengine.oaproject.task.domain.repository.CollabTaskMemberStorePort;
import org.flowengine.oaproject.task.domain.repository.CollabTaskStorePort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 任务检查事项服务实现（真实持久化到 collab_task_checklist / collab_task_check_record）。
 *
 * <p>接口参数以 content 承载检查项标题，持久化字段为 title；
 * checked：0未勾 1已勾；sortOrder 用于排序。
 *
 * <p>：
 * <ol>
 *   <li>检查事项必须关联「直接子任务」（collab_task.parent_id = 任务 id），
 *       否则拒绝新建 —— 这是用户明确要求的不变式，也是唯一能给出可读错误的位置
 *       （DTO 上的 @NotNull 会返回 400 且无法说明原因，因为该 DTO 被 update/reorder 复用）。</li>
 *   <li>检查事项带周期（ONCE/DAILY/WEEKLY/BIWEEKLY/MONTHLY）+ 下次检查日期，
 *       每次填写检查结果只追加一条 collab_task_check_record 并顺延下次日期，
 *       不依赖后端定时器：到期判定由前端按 next_check_date 与今天比较完成。</li>
 * </ol>
 *
 */
@Slf4j
@Service
public class OaTaskCheckItemServiceImpl implements OaTaskCheckItemService {

    /** 检查周期：一次性 */
    private static final String CYCLE_ONCE = "ONCE";
    /** 检查周期：每周（新建未指定时的默认值） */
    private static final String CYCLE_WEEKLY = "WEEKLY";
    private static final Set<String> CYCLES =
            Set.of(CYCLE_ONCE, "DAILY", CYCLE_WEEKLY, "BIWEEKLY", "MONTHLY");

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter DATETIME_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final CollabTaskChecklistStorePort checklistPort;
    private final CollabTaskCheckRecordStorePort recordPort;
    private final CollabTaskStorePort taskPort;
    private final OaTaskLogService taskLogService;
    private final CollabTaskMemberStorePort memberPort;

    public OaTaskCheckItemServiceImpl(CollabTaskChecklistStorePort checklistPort,
                                      CollabTaskCheckRecordStorePort recordPort,
                                      CollabTaskStorePort taskPort,
                                      OaTaskLogService taskLogService,
                                      CollabTaskMemberStorePort memberPort) {
        this.checklistPort = checklistPort;
        this.recordPort = recordPort;
        this.taskPort = taskPort;
        this.taskLogService = taskLogService;
        this.memberPort = memberPort;
    }

    @Override
    public List<OaTaskCheckItemVO> getCheckList(Long taskId) {
        List<CollabTaskChecklist> list = queryByTask(taskId);
        if (list.isEmpty()) {
            return Collections.emptyList();
        }
        // 一次批量取回子任务标题，避免逐行查询造成的 N+1
        Map<Long, String> titleMap = loadSubTaskTitles(list);
        return list.stream().map(po -> toVO(po, titleMap)).collect(Collectors.toList());
    }

    @Override
    public OaTaskCheckProgressVO getCheckProgress(Long taskId) {
        List<CollabTaskChecklist> list = queryByTask(taskId);
        int total = list.size();
        int checked = (int) list.stream()
                .filter(po -> po.getChecked() != null && po.getChecked() == 1).count();
        int percent = total == 0 ? 0 : Math.round(checked * 100f / total);
        return new OaTaskCheckProgressVO(total, checked, percent);
    }

    @Override
    public Long addCheckItem(OaTaskCheckItemCreateDTO dto, Long userId) {
        assertSubTaskBelongsToTask(dto.taskId(), dto.subTaskId());

        CollabTaskChecklist po = checklistPort.create();
        po.setTaskId(dto.taskId());
        po.setTitle(dto.content());
        po.setChecked(0);
        po.setSubTaskId(dto.subTaskId());
        po.setCheckCycle(normalizeCycle(dto.checkCycle()));
        // 未指定下次检查日就取今天：新建即到期，前端立刻能提示「待检查」，
        // 否则事项会一直没有节奏感（周期字段存在却从不触发）
        LocalDate next = parseDate(dto.nextCheckDate(), "下次检查日期");
        po.setNextCheckDate(next == null ? LocalDate.now() : next);
        po.setDueDate(parseDate(dto.dueDate(), "截止日期"));
        po.setAssigneeId(dto.assigneeId());
        po.setSortOrder(nextSortOrder(dto.taskId()));
        po.setCreateBy(userId);
        checklistPort.insert(po);
        // 补操作日志：新建检查事项
        taskLogService.record(dto.taskId(), "checklist", "新建检查事项", null, dto.content(),
                userId, LoginHelper.getUsername());
        return po.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateCheckItem(Long id, OaTaskCheckItemCreateDTO dto, Long userId) {
        CollabTaskChecklist po = requireItem(id);
        // 仅新建人可编辑；历史数据 createBy 为空时放行，避免旧事项无人能改
        if (po.getCreateBy() != null && !po.getCreateBy().equals(userId)) {
            throw new ServiceException("只有新建人才能编辑该检查事项");
        }
        if (dto.subTaskId() != null) {
            assertSubTaskBelongsToTask(po.getTaskId(), dto.subTaskId());
        }
        // 编辑支持全部字段。用 LambdaUpdateWrapper 显式 set 列——
        // 检查人/截止日/下次检查日传 null 即清空（updateById 默认忽略 null 字段，清不掉）；
        // 子任务/周期非 null 才更新，防止部分字段调用误清关联
        checklistPort.update(null, new UpdateWrapper<CollabTaskChecklist>()
                .eq("id", id)
                .set("title", dto.content())
                .set(dto.subTaskId() != null, "sub_task_id", dto.subTaskId())
                .set(dto.checkCycle() != null, "check_cycle", normalizeCycle(dto.checkCycle()))
                .set("next_check_date", parseDate(dto.nextCheckDate(), "下次检查日期"))
                .set("due_date", parseDate(dto.dueDate(), "截止日期"))
                .set("assignee_id", dto.assigneeId()));
        // 补操作日志：更新检查事项（before 取旧标题）
        taskLogService.record(po.getTaskId(), "checklist", "更新检查事项", po.getTitle(), dto.content(),
                userId, LoginHelper.getUsername());
    }

    @Override
    public void toggleCheckItem(Long id, boolean isChecked, Long userId, String userName) {
        CollabTaskChecklist po = requireItem(id);
        // 先捕获切换前状态，供操作日志 before/after 展示
        String before = po.getChecked() != null && po.getChecked() == 1 ? "已勾选" : "未勾选";
        // 手工勾选只改 checked，不动 next_check_date：到期提示由前端对已勾选项忽略即可，
        // 在此改写计划日期会让「定时检查」的节奏被一次手工勾选打乱
        po.setChecked(isChecked ? 1 : 0);
        checklistPort.updateById(po);
        // 补操作日志：切换检查项状态
        taskLogService.record(po.getTaskId(), "checklist", "切换检查项状态", before,
                isChecked ? "已勾选" : "未勾选", userId, userName);
    }

    @Override
    public void deleteCheckItem(Long id, Long userId) {
        // 先取标题/任务ID，删除成功后补操作日志
        CollabTaskChecklist po = checklistPort.selectById(id);
        checklistPort.deleteById(id);
        if (po != null) {
            taskLogService.record(po.getTaskId(), "checklist", "删除检查事项", po.getTitle(), null,
                    userId, LoginHelper.getUsername());
        }
    }

    @Override
    public void reorderCheckItems(List<OaTaskCheckItemCreateDTO> items, Long userId) {
        if (items == null || items.isEmpty()) {
            return;
        }
        Long logTaskId = null;
        for (int i = 0; i < items.size(); i++) {
            Long id = items.get(i).taskId();
            CollabTaskChecklist po = checklistPort.selectById(id);
            if (po != null) {
                if (logTaskId == null) {
                    logTaskId = po.getTaskId();
                }
                po.setSortOrder(i);
                checklistPort.updateById(po);
            }
        }
        // 补操作日志：检查项排序
        if (logTaskId != null) {
            taskLogService.record(logTaskId, "checklist", "检查项排序", null,
                    "共" + items.size() + "项", userId, LoginHelper.getUsername());
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void batchAddCheckItems(Long taskId, Long subTaskId, List<String> contents, Long userId) {
        if (contents == null || contents.isEmpty()) {
            return;
        }
        assertSubTaskBelongsToTask(taskId, subTaskId);
        int sort = nextSortOrder(taskId);
        LocalDate today = LocalDate.now();
        for (String content : contents) {
            CollabTaskChecklist po = checklistPort.create();
            po.setTaskId(taskId);
            po.setTitle(content);
            po.setChecked(0);
            po.setSubTaskId(subTaskId);
            po.setCheckCycle(CYCLE_WEEKLY);
            // 批量创建不逐项指定周期，默认每周、下次检查日为今天，之后由检查记录顺延
            po.setNextCheckDate(today);
            po.setSortOrder(sort++);
            po.setCreateBy(userId);
            checklistPort.insert(po);
        }
        // 补操作日志：批量新建检查事项
        taskLogService.record(taskId, "checklist", "批量新建检查事项", null,
                String.join("、", contents), userId, LoginHelper.getUsername());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long addCheckRecord(OaTaskCheckRecordCreateDTO dto, Long userId, String userName) {
        CollabTaskChecklist item = requireItem(dto.checkItemId());
        LocalDate checkDate = dto.checkDate() == null || dto.checkDate().isBlank()
                ? LocalDate.now()
                : parseDate(dto.checkDate(), "检查日期");
        int finished = dto.finished() == null ? 0 : dto.finished();

        CollabTaskCheckRecord record = recordPort.create();
        record.setCheckItemId(item.getId());
        record.setTaskId(item.getTaskId());
        record.setSubTaskId(item.getSubTaskId());
        record.setCheckDate(checkDate);
        record.setResult(dto.result());
        record.setFinished(finished);
        record.setCheckBy(userId);
        record.setCheckByName(userName);
        recordPort.insert(record);

        // 以本次检查日期为基准顺延，而不是以旧的 next_check_date 为基准：
        // 补填历史检查记录时不会出现「下次日期仍然早于本次日期」的倒退
        boolean once = CYCLE_ONCE.equals(item.getCheckCycle());
        LocalDate next = once ? null : nextOccurrence(item.getCheckCycle(), checkDate);
        checklistPort.update(null, new UpdateWrapper<CollabTaskChecklist>()
                .eq("id", item.getId())
                .set("next_check_date", next)
                // checked 只代表「该事项是否终结」，不能由一轮检查结果决定：
                // checked 的前端语义是划线完成，而「检查结果」按钮与「今日待检查」提示都排斥已勾选项，
                // 若周期项一次通过就置 1，下一轮到期时按钮会被永久禁用、再也无法填写；
                // 因此只有 ONCE 项（填完即终结、next 已置空）才跟随本次结论改写 checked，
                // 周期项保持原值，终结由用户手工勾选完成
                .set("checked", once ? (finished == 1 ? 1 : 0) : item.getChecked()));
        // 补操作日志：新增检查记录
        taskLogService.record(item.getTaskId(), "checkrecord", "新增检查记录", null, dto.result(),
                userId, userName);
        return record.getId();
    }

    @Override
    public List<OaTaskCheckRecordVO> listCheckRecords(Long checkItemId) {
        return recordPort.selectList(new QueryWrapper<CollabTaskCheckRecord>()
                        .eq("check_item_id", checkItemId)
                        .orderByDesc("check_date")
                        .orderByDesc("id"))
                .stream()
                .map(po -> new OaTaskCheckRecordVO(
                        po.getId(),
                        po.getCheckItemId(),
                        po.getTaskId(),
                        po.getSubTaskId(),
                        po.getCheckDate() == null ? null : po.getCheckDate().format(DATE_FORMAT),
                        po.getResult(),
                        po.getFinished(),
                        po.getCheckBy(),
                        po.getCheckByName(),
                        formatDateTime(po.getCreateTime())))
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> addCheckItemFromCapability(String tenantId, Long userId, String userName,
                                                          Long taskId, String title, Long subTaskId,
                                                          String checkCycle, String dueDate) {
        TenantIsolationGuard.requireTenantForRequest(tenantId, "OaTaskCheckItemService.addCheckItem");
        if (userId == null) {
            throw new ServiceException("未登录或登录已过期");
        }
        if (taskId == null) {
            throw new ServiceException("taskId 不能为空");
        }
        if (title == null || title.trim().isEmpty()) {
            throw new ServiceException("检查项标题不能为空");
        }
        // 库列 collab_task_checklist.title 为 varchar(255)，能力 schema 上限 300 需以库列宽收敛
        if (title.length() > 255) {
            throw new ServiceException("检查项标题不能超过 255 字");
        }
        CollabTask task = taskPort.selectById(taskId);
        if (task == null) {
            throw new ServiceException("任务不存在: id=" + taskId);
        }
        if (!isTaskScopeVisible(task, userId)) {
            throw new ServiceException("无权访问该任务: id=" + taskId);
        }
        assertSubTaskBelongsToTask(taskId, subTaskId);

        CollabTaskChecklist po = checklistPort.create();
        po.setTaskId(taskId);
        po.setTitle(title);
        po.setChecked(0);
        po.setSubTaskId(subTaskId);
        po.setCheckCycle(normalizeCycle(checkCycle));
        // 与原直写语义一致：未显式给下次检查日时不落值（库中为 NULL），
        // 区别于界面新建的「默认今天到期」；需要节奏时由检查记录顺延或显式传入
        po.setNextCheckDate(null);
        po.setDueDate(parseDate(dueDate, "截止日期"));
        po.setSortOrder(nextSortOrder(taskId));
        po.setCreateBy(userId);
        checklistPort.insert(po);
        taskLogService.record(taskId, "checklist", "新建检查事项", null, title, userId, userName);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("itemId", String.valueOf(po.getId()));
        out.put("created", true);
        return out;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> toggleCheckItemFromCapability(String tenantId, Long userId, String userName, Long itemId) {
        TenantIsolationGuard.requireTenantForRequest(tenantId, "OaTaskCheckItemService.toggleCheckItem");
        if (userId == null) {
            throw new ServiceException("未登录或登录已过期");
        }
        if (itemId == null) {
            throw new ServiceException("itemId 不能为空");
        }
        CollabTaskChecklist po = checklistPort.selectById(itemId);
        if (po == null) {
            throw new ServiceException("检查项不存在或无权操作: id=" + itemId);
        }
        CollabTask task = taskPort.selectById(po.getTaskId());
        if (task == null || !isTaskScopeVisible(task, userId)) {
            throw new ServiceException("检查项不存在或无权操作: id=" + itemId);
        }
        boolean currentlyChecked = po.getChecked() != null && po.getChecked() == 1;
        toggleCheckItem(itemId, !currentlyChecked, userId, userName);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("itemId", String.valueOf(itemId));
        out.put("toggled", true);
        return out;
    }

    /** 能力侧 TASK_SCOPE 可见性：负责人 / 创建人 / createBy / 任务成员。 */
    private boolean isTaskScopeVisible(CollabTask task, Long userId) {
        if (Objects.equals(task.getOwnerId(), userId)
                || Objects.equals(task.getCreatorId(), userId)
                || Objects.equals(task.getCreateBy(), userId)) {
            return true;
        }
        return memberPort.selectCount(new QueryWrapper<CollabTaskMember>()
                .eq("task_id", task.getId())
                .eq("user_id", userId)) > 0;
    }

    /** 按任务查全部检查事项（排序：sortOrder 优先，其次 id 保证稳定）。 */
    private List<CollabTaskChecklist> queryByTask(Long taskId) {
        return checklistPort.selectList(new QueryWrapper<CollabTaskChecklist>()
                .eq("task_id", taskId)
                .orderByAsc("sort_order")
                .orderByAsc("id"));
    }

    private CollabTaskChecklist requireItem(Long id) {
        CollabTaskChecklist po = checklistPort.selectById(id);
        if (po == null) {
            throw new ServiceException("检查项不存在: id=" + id);
        }
        return po;
    }

    private int nextSortOrder(Long taskId) {
        return queryByTask(taskId).stream()
                .map(CollabTaskChecklist::getSortOrder)
                .filter(Objects::nonNull)
                .mapToInt(Integer::intValue)
                .max().orElse(0) + 1;
    }

    /**
     * 校验检查事项关联的是本任务的「直接子任务」。
     *
     * <p>只允许一层（parent_id 必须等于 taskId），与用户确认的口径一致：
     * 孙任务不算，避免检查事项挂到不可见的层级上。
     */
    private void assertSubTaskBelongsToTask(Long taskId, Long subTaskId) {
        if (subTaskId == null) {
            throw new ServiceException("检查事项必须关联子任务，请先在「任务分解」中新建子任务");
        }
        CollabTask subTask = taskPort.selectById(subTaskId);
        if (subTask == null) {
            throw new ServiceException("关联的子任务不存在: id=" + subTaskId);
        }
        if (!Objects.equals(subTask.getParentId(), taskId)) {
            throw new ServiceException("只能关联本任务的直接子任务：" + subTask.getTitle());
        }
    }

    private Map<Long, String> loadSubTaskTitles(List<CollabTaskChecklist> list) {
        Set<Long> ids = list.stream()
                .map(CollabTaskChecklist::getSubTaskId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        if (ids.isEmpty()) {
            return Collections.emptyMap();
        }
        Map<Long, String> map = new HashMap<>();
        taskPort.selectBatchIds(ids).forEach(t -> map.put(t.getId(), t.getTitle()));
        return map;
    }

    private OaTaskCheckItemVO toVO(CollabTaskChecklist po, Map<Long, String> titleMap) {
        return new OaTaskCheckItemVO(
                po.getId(),
                po.getTitle(),
                po.getChecked() != null && po.getChecked() == 1,
                po.getTaskId(),
                po.getTitle(),
                po.getSortOrder(),
                po.getSubTaskId(),
                po.getSubTaskId() == null ? null : titleMap.get(po.getSubTaskId()),
                po.getCheckCycle() == null ? CYCLE_WEEKLY : po.getCheckCycle(),
                po.getNextCheckDate() == null ? null : po.getNextCheckDate().format(DATE_FORMAT),
                po.getDueDate() == null ? null : po.getDueDate().format(DATE_FORMAT),
                po.getAssigneeId(),
                // 新建人 id 透出给前端，控制「编辑」按钮仅新建人可见
                po.getCreateBy());
    }

    /** 周期归一化：空默认每周；非法值直接报错，防止脏数据让下次日期算不出来。 */
    private String normalizeCycle(String raw) {
        if (raw == null || raw.isBlank()) {
            return CYCLE_WEEKLY;
        }
        String cycle = raw.trim().toUpperCase();
        if (!CYCLES.contains(cycle)) {
            throw new ServiceException("不支持的检查周期: " + raw + "，可选 " + CYCLES);
        }
        return cycle;
    }

    /** 按周期取下一次检查日（ONCE 由调用方置空，不会走到这里）。 */
    private LocalDate nextOccurrence(String cycle, LocalDate from) {
        return switch (cycle == null ? CYCLE_WEEKLY : cycle) {
            case "DAILY" -> from.plusDays(1);
            case "BIWEEKLY" -> from.plusDays(14);
            case "MONTHLY" -> from.plusMonths(1);
            default -> from.plusWeeks(1);
        };
    }

    private LocalDate parseDate(String raw, String fieldLabel) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(raw.trim(), DATE_FORMAT);
        } catch (DateTimeParseException e) {
            throw new ServiceException(fieldLabel + "格式错误，应为 yyyy-MM-dd: " + raw);
        }
    }

    private String formatDateTime(LocalDateTime time) {
        return time == null ? null : time.format(DATETIME_FORMAT);
    }
}
