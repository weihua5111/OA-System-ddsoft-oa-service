package org.flowengine.crm.application.service;

import cn.hutool.json.JSONArray;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.event.TaskSyncBackEvent;
import org.flowengine.common.core.domain.event.TaskSyncContext;
import org.flowengine.common.core.domain.event.TaskSyncEvent;
import org.springframework.context.ApplicationEventPublisher;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.SnowflakeIdUtils;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.crm.application.cmd.CrmApprovalFlowCmd;
import org.flowengine.crm.application.cmd.CrmDocDetailCmd;
import org.flowengine.crm.application.cmd.TaskAttachmentCmd;
import org.flowengine.crm.application.cmd.TaskCmd;
import org.flowengine.crm.application.cmd.TaskFinishCmd;
import org.flowengine.crm.application.support.CrmDataScopeResolver;
import org.flowengine.crm.application.support.CrmScopeGuard;
import org.flowengine.crm.api.vo.CrmDocDetailVO;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmTask;
import org.flowengine.crm.domain.enums.CrmDocDomainEnum;
import org.flowengine.crm.domain.enums.CrmFlowActionEnum;
import org.flowengine.crm.domain.enums.TaskStatusEnum;
import org.flowengine.crm.domain.enums.TaskTypeEnum;
import org.flowengine.crm.domain.query.TaskQuery;
import org.flowengine.crm.domain.repository.FeCrmTaskRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * CRM 任务应用服务。
 * 编排领域动作与事务边界，<b>只注入 Repository 端口</b>
 * （规范 §1.1：出现任何 *Mapper 字段即违规）。
 *
 * <p><b>数据权限</b>：任务是 owner 类资源，列表默认收敛到当前登录人。
 * 显式传 ownerId（看某人）或 deptId（看部门）时以传入值为准，
 * 否则主管在任务列表里只能看到自己的任务，无法处理下属任务。
 */
@Slf4j
/**
 * 显式 Bean 名，CRM 模块统一 crm 前缀。
 * Spring 默认取「首字母小写的类名」当 Bean 名，与其它模块同名类会直接抢名导致启动失败。
 */
@Service("crmTaskApplicationService")
@RequiredArgsConstructor
public class TaskApplicationService {

    private final FeCrmTaskRepository taskRepository;

    /** 任务同步到任务管理中心（collab_task 总表） */
    private final ApplicationEventPublisher eventPublisher;

    /**
     * 04）：任务操作流水。
     * 任务详情页的动态区此前只能写死文案（「处理中 / 未能完成 / 取消」的流水待后端补表）。
     */
    private final CrmApprovalFlowApplicationService approvalFlowApplicationService;

    /** 统一单据详情（状态 + 可执行动作 + 操作轨迹） */
    private final CrmDocDetailApplicationService docDetailApplicationService;

    /** 分页上限：防止前端传 pageSize=100000 把整表拖出来 */
    private static final int MAX_PAGE_SIZE = 200;

    /** 默认每页条数 */
    private static final int DEFAULT_PAGE_SIZE = 10;

    /** /list 接口的返回条数上限 */
    private static final int MAX_LIST_SIZE = 200;

    /** 任务编号前缀，最终编号 = 前缀 + 雪花 id */
    private static final String TASK_NO_PREFIX = "TK";

    /**
     * 任务分页。
     * pageSize 强制收敛到 200 —— 不设上限的话
     * 一次误操作就能把几十万行任务全查出来拖垮数据库。
     */
    public PageResult<FeCrmTask> page(int pageNum, int pageSize, TaskQuery query) {
        int safePageNum = Math.max(pageNum, 1);
        int safePageSize = pageSize <= 0 ? DEFAULT_PAGE_SIZE : Math.min(pageSize, MAX_PAGE_SIZE);
        return taskRepository.selectPage(safePageNum, safePageSize, applyOwnerScope(query));
    }

    /** 任务列表（下拉选择用），条数上限 200 */
    public List<FeCrmTask> list(TaskQuery query) {
        List<FeCrmTask> list = taskRepository.selectList(applyOwnerScope(query));
        return list.size() > MAX_LIST_SIZE ? list.subList(0, MAX_LIST_SIZE) : list;
    }

    /** 任务详情，不存在抛业务异常 */
    public FeCrmTask detail(Long id) {
        return requireExists(id);
    }

    /**
     * 单据详情（BP-04）：任务主体 + 状态 + 可执行动作 + 操作轨迹。
     *
     * <p>：任务没有审批单，轨迹段是操作流水（完成 / 未完成 / 取消）。
     */
    public CrmDocDetailVO docDetail(Long id) {
        FeCrmTask task = requireExists(id);
        CrmDocDetailCmd cmd = new CrmDocDetailCmd();
        cmd.setDomain(CrmDocDomainEnum.TASK);
        cmd.setDocId(task.getId());
        cmd.setStatus(task.getStatus());
        cmd.setDoc(task);
        cmd.setOwnerId(task.getOwnerId());
        return docDetailApplicationService.build(cmd);
    }

    /**
     * 新建任务。
     * 编号允许前端不传，由服务端生成 ——
     * 任务编号要唯一且可排序，让前端各自拼字符串必然出现重号。
     */
    @Transactional(rollbackFor = Exception.class)
    public Long create(TaskCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("任务信息不能为空");
        }
        if (StringUtils.isBlank(cmd.getTitle())) {
            throw new ServiceException("任务标题不能为空");
        }
        FeCrmTask entity = new FeCrmTask();
        entity.setTaskNo(StringUtils.isBlank(cmd.getTaskNo()) ? generateTaskNo() : cmd.getTaskNo());
        entity.setTitle(cmd.getTitle());
        entity.setTaskType(resolveTaskType(cmd.getTaskType()));
        entity.setBizType(cmd.getBizType());
        entity.setBizId(cmd.getBizId());
        entity.setBizName(cmd.getBizName());
        entity.setStatus(TaskStatusEnum.NOT_STARTED.getCode());
        entity.setStartTime(cmd.getStartTime());
        entity.setDeadline(cmd.getDeadline());
        entity.setFinishTime(cmd.getFinishTime());
        entity.setContent(cmd.getContent());
        entity.setResult(cmd.getResult());
        entity.setCreatorId(cmd.getCreatorId() != null ? cmd.getCreatorId() : currentUserId());
        entity.setCreatorName(cmd.getCreatorName());
        entity.setOwnerId(cmd.getOwnerId());
        entity.setOwnerName(cmd.getOwnerName());
        entity.setDeptId(cmd.getDeptId());
        entity.setRemark(cmd.getRemark());
        // 紧要程度 / 参与人员 / 任务提醒 / 提醒方式（只存储展示，不做推送）
        entity.setPriority(cmd.getPriority());
        entity.setParticipants(cmd.getParticipants());
        entity.setRemindType(cmd.getRemindType());
        entity.setRemindWay(cmd.getRemindWay());
        entity.setDelFlag("0");
        Long id = taskRepository.insert(entity);
        publishSync(entity, "UPSERT");
        return id;
    }

    /**
     * 把 CRM 任务同步到任务管理中心总表。
     * 用 @EventListener（同步）而非 @TransactionalEventListener，确保与 CRM 任务写入同一事务提交；
     * 监听器内部用 REQUIRES_NEW 独立事务，同步失败不影响 CRM 主流程。
     */
    private void publishSync(FeCrmTask task, String action) {
        // 双向同步防循环：总表回写引起的变更不再往总表发正向事件
        if (TaskSyncContext.isBackSync()) {
            log.debug("[TaskSync] 总表回写触发的 CRM 任务变更，跳过正向同步: id={}", task.getId());
            return;
        }
        try {
            eventPublisher.publishEvent(TaskSyncEvent.builder()
                    .action(action)
                    .source("CRM")
                    .sourceId(task.getId())
                    .bizType(task.getBizType())
                    .bizId(task.getBizId())
                    .bizName(task.getBizName())
                    .title(task.getTitle())
                    .description(task.getContent())
                    .taskType(task.getTaskType())
                    .sourceStatus(task.getStatus())
                    .priority(task.getPriority())
                    .ownerId(task.getOwnerId())
                    .creatorId(task.getCreatorId())
                    .deptId(task.getDeptId())
                    .startTime(task.getStartTime())
                    .deadline(task.getDeadline())
                    .finishTime(task.getFinishTime())
                    .participantIds(task.getParticipants())
                    .build());
        } catch (Exception e) {
            log.warn("[TaskSync] 发布 CRM 任务同步事件失败: id={}", task.getId(), e);
        }
    }

    /* ---------------- 任务中心反向同步（20261130） ---------------- */

    /**
     * 任务中心工作台编辑同步副本后回写 CRM 原任务。
     *
     * <p>只覆盖总表能维护的字段，CRM 自有字段（任务编号、创建人、结果、备注、附件等）保持不变；
     * 用仓储直接更新，不走 {@link #update(TaskCmd)}，避免表单未传字段被当作空值清空。
     */
    @Transactional(rollbackFor = Exception.class)
    public void applyCenterUpdate(TaskSyncBackEvent event) {
        if (event == null || event.getSourceId() == null) {
            return;
        }
        FeCrmTask exist = taskRepository.selectById(event.getSourceId());
        if (exist == null) {
            log.warn("[TaskSyncBack] CRM 原任务不存在，忽略回写: sourceId={}", event.getSourceId());
            return;
        }
        if (event.getTitle() != null) {
            exist.setTitle(event.getTitle());
        }
        if (event.getDescription() != null) {
            exist.setContent(event.getDescription());
        }
        // 总表 type 与 CRM taskType 不是同一套编码，只有能识别时才覆盖
        if (event.getTaskType() != null && TaskTypeEnum.ofCode(event.getTaskType()) != null) {
            exist.setTaskType(event.getTaskType());
        }
        if (event.getStatus() != null) {
            String status = mapCenterStatus(event.getStatus());
            if (status != null) {
                exist.setStatus(status);
            }
        }
        if (event.getPriority() != null) {
            exist.setPriority(mapCenterPriority(event.getPriority()));
        }
        if (event.getOwnerId() != null) {
            exist.setOwnerId(event.getOwnerId());
        }
        if (event.getStartTime() != null) {
            exist.setStartTime(event.getStartTime());
        }
        if (event.getDeadline() != null) {
            exist.setDeadline(event.getDeadline());
        }
        if (event.getFinishTime() != null) {
            exist.setFinishTime(event.getFinishTime());
        }
        if (event.getParticipantIds() != null) {
            exist.setParticipants(event.getParticipantIds());
        }
        // 关联业务归属在工作台可改，回写到原任务后模块侧展示保持一致
        if (event.getBizType() != null) {
            exist.setBizType(event.getBizType());
        }
        if (event.getBizId() != null) {
            exist.setBizId(event.getBizId());
        }
        if (event.getBizName() != null) {
            exist.setBizName(event.getBizName());
        }
        taskRepository.update(exist);
        log.info("[TaskSyncBack] 回写 CRM 任务: sourceId={}, operator={}", event.getSourceId(), event.getOperatorId());
    }

    /** 任务中心删除同步副本后回写 CRM：逻辑删除原任务 */
    @Transactional(rollbackFor = Exception.class)
    public void applyCenterDelete(Long sourceId) {
        if (sourceId == null) {
            return;
        }
        if (taskRepository.selectById(sourceId) == null) {
            return;
        }
        taskRepository.deleteById(sourceId);
        log.info("[TaskSyncBack] 回写删除 CRM 任务: sourceId={}", sourceId);
    }

    /** 总表 9 态 → CRM 状态 key */
    private String mapCenterStatus(Integer status) {
        if (status == null) {
            return null;
        }
        return switch (status) {
            case 1, 2 -> TaskStatusEnum.NOT_STARTED.getCode();
            case 3, 4, 5 -> TaskStatusEnum.DOING.getCode();
            case 6 -> TaskStatusEnum.FINISHED.getCode();
            case 7 -> TaskStatusEnum.UNFINISHED.getCode();
            case 8, 9 -> TaskStatusEnum.CANCELLED.getCode();
            default -> null;
        };
    }

    /** 总表 1低/2中/3高/4紧急 → CRM 优先级 */
    private String mapCenterPriority(Integer priority) {
        if (priority == null) {
            return null;
        }
        return switch (priority) {
            case 1 -> "low";
            case 3 -> "high";
            case 4 -> "urgent";
            default -> "medium";
        };
    }

    /**
     * 修改任务。
     * 状态变更在这里也走状态机判定 ——
     * 否则前端直接改 status 就能把 finished / cancelled 的终态任务改回未开始。
     */
    @Transactional(rollbackFor = Exception.class)
    public void update(TaskCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("任务 id 不能为空");
        }
        FeCrmTask exist = requireExists(cmd.getId());
        if (StringUtils.isNotBlank(cmd.getStatus()) && !cmd.getStatus().equals(exist.getStatus())) {
            assertTransition(exist, cmd.getStatus());
        }
        exist.setTaskNo(StringUtils.isBlank(cmd.getTaskNo()) ? exist.getTaskNo() : cmd.getTaskNo());
        exist.setTitle(StringUtils.isBlank(cmd.getTitle()) ? exist.getTitle() : cmd.getTitle());
        exist.setTaskType(StringUtils.isBlank(cmd.getTaskType()) ? exist.getTaskType() : cmd.getTaskType());
        exist.setBizType(cmd.getBizType());
        exist.setBizId(cmd.getBizId());
        exist.setBizName(cmd.getBizName());
        exist.setStartTime(cmd.getStartTime());
        exist.setDeadline(cmd.getDeadline());
        exist.setFinishTime(cmd.getFinishTime());
        exist.setContent(cmd.getContent());
        exist.setResult(cmd.getResult());
        exist.setOwnerId(cmd.getOwnerId());
        exist.setOwnerName(cmd.getOwnerName());
        exist.setDeptId(cmd.getDeptId());
        exist.setRemark(cmd.getRemark());
        // 四字段随编辑正常覆盖（两个编辑入口都走任务表单，四项必带值）；
        // 附件不在此覆盖 —— 登记/移除走独立端点，避免整行编辑把并发上传的附件冲掉。
        exist.setPriority(cmd.getPriority());
        exist.setParticipants(cmd.getParticipants());
        exist.setRemindType(cmd.getRemindType());
        exist.setRemindWay(cmd.getRemindWay());
        if (StringUtils.isNotBlank(cmd.getStatus())) {
            exist.setStatus(cmd.getStatus());
            // 走编辑接口直接置为已完成时补齐完成时间：
            // 否则会出现「状态已完成但 finish_time 为空」的记录，
            // 任务时效统计（按完成时间算耗时）会算出空值。
            if (TaskStatusEnum.FINISHED.getCode().equals(cmd.getStatus()) && exist.getFinishTime() == null) {
                exist.setFinishTime(LocalDateTime.now());
            }
        }
        taskRepository.update(exist);
        publishSync(exist, "UPSERT");
    }

    /** 逻辑删除任务 */
    @Transactional(rollbackFor = Exception.class)
    public void remove(Long id) {
        FeCrmTask exist = requireExists(id);
        taskRepository.deleteById(exist.getId());
        publishSync(exist, "DELETE");
    }

    /**
     * 完成任务：status=finished，回填 finish_time 与 result。
     * finished / cancelled 是终态，不能再被「完成」覆盖 ——
     * 终态被改写会让任务统计口径失真。
     */
    @Transactional(rollbackFor = Exception.class)
    public void finish(Long id, TaskFinishCmd cmd) {
        FeCrmTask exist = requireExists(id);
        TaskStatusEnum current = resolveStatus(exist.getStatus());
        if (current.isFinal()) {
            throw new ServiceException("任务当前状态为「" + current.getLabel() + "」，不允许再次完成");
        }
        if (!current.canTransitionTo(TaskStatusEnum.FINISHED)) {
            throw new ServiceException("任务状态不允许从「" + current.getLabel() + "」变更为「"
                    + TaskStatusEnum.FINISHED.getLabel() + "」");
        }
        exist.setStatus(TaskStatusEnum.FINISHED.getCode());
        exist.setFinishTime(LocalDateTime.now());
        exist.setResult(cmd == null ? null : cmd.getResult());
        taskRepository.update(exist);
        publishSync(exist, "UPSERT");
        // 记操作轨迹（任务动态区）
        recordFlow(exist, CrmFlowActionEnum.TASK_FINISH.getCode(),
                current.getCode(), TaskStatusEnum.FINISHED.getCode(),
                cmd == null ? null : cmd.getResult());
    }

    /**
     * 开始处理任务：status=doing。
     *
     * <p>：任务状态机里 not_started → doing 是唯一一条正路，
     * 但后端此前没有这条路径的端点 —— 页面上「未开始」的任务只能取消或删除，
     * 永远进不了「进行中」，而「处理任务 / 未能完成」两个动作都只在进行中才有意义。
     * 状态机允许、端点缺位，就是一条断掉的链。
     */
    @Transactional(rollbackFor = Exception.class)
    public void start(Long id) {
        FeCrmTask exist = requireExists(id);
        TaskStatusEnum current = resolveStatus(exist.getStatus());
        if (!current.canTransitionTo(TaskStatusEnum.DOING)) {
            throw new ServiceException("任务当前状态为「" + current.getLabel() + "」，不允许开始处理");
        }
        exist.setStatus(TaskStatusEnum.DOING.getCode());
        taskRepository.update(exist);
        publishSync(exist, "UPSERT");
        // 记操作轨迹（任务动态区）
        recordFlow(exist, CrmFlowActionEnum.TASK_START.getCode(),
                current.getCode(), TaskStatusEnum.DOING.getCode(), null);
    }

    /**
     * 标记未完成：status=unfinished。
     *
     * <p>：此前页面上「未能完成」按钮调的是 finish 接口 ——
     * finish 只会把状态写成 finished，于是用户点「未能完成」、
     * 页面提示「已标记为未完成」，库里记的却是已完成。数据在骗人。
     * 任务状态机里本来就有 unfinished 这一态（doing / timeout / unfinished 都能回到 doing），
     * 这里给它一个独立端点。
     */
    @Transactional(rollbackFor = Exception.class)
    public void unfinish(Long id, TaskFinishCmd cmd) {
        FeCrmTask exist = requireExists(id);
        TaskStatusEnum current = resolveStatus(exist.getStatus());
        if (current.isFinal()) {
            throw new ServiceException("任务当前状态为「" + current.getLabel() + "」，不允许标记未完成");
        }
        if (!current.canTransitionTo(TaskStatusEnum.UNFINISHED)) {
            throw new ServiceException("任务状态不允许从「" + current.getLabel() + "」变更为「"
                    + TaskStatusEnum.UNFINISHED.getLabel() + "」");
        }
        exist.setStatus(TaskStatusEnum.UNFINISHED.getCode());
        exist.setResult(cmd == null ? null : cmd.getResult());
        taskRepository.update(exist);
        publishSync(exist, "UPSERT");
        // 记操作轨迹（任务动态区）
        recordFlow(exist, CrmFlowActionEnum.TASK_UNFINISH.getCode(),
                current.getCode(), TaskStatusEnum.UNFINISHED.getCode(),
                cmd == null ? null : cmd.getResult());
    }

    /**
     * 取消任务：status=cancelled。
     */
    @Transactional(rollbackFor = Exception.class)
    public void cancel(Long id) {
        FeCrmTask exist = requireExists(id);
        TaskStatusEnum current = resolveStatus(exist.getStatus());
        if (current.isFinal()) {
            throw new ServiceException("任务当前状态为「" + current.getLabel() + "」，不允许取消");
        }
        exist.setStatus(TaskStatusEnum.CANCELLED.getCode());
        taskRepository.update(exist);
        publishSync(exist, "UPSERT");
        // 记操作轨迹（任务动态区）
        recordFlow(exist, CrmFlowActionEnum.TASK_CANCEL.getCode(),
                current.getCode(), TaskStatusEnum.CANCELLED.getCode(), null);
    }

    /* ---------------- 相关附件（20261123） ---------------- */

    /** 附件上传时间的展示格式（与前端 formatCrmDateTime 的入参口径一致） */
    private static final DateTimeFormatter ATTACHMENT_TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /**
     * 登记附件：文件本体已走统一上传（crm 目录），这里只把元数据追加进 attachments jsonb。
     * id / 上传人 / 上传时间由服务端生成，前端只报 name / url / size。
     */
    @Transactional(rollbackFor = Exception.class)
    public void addAttachment(Long id, TaskAttachmentCmd cmd) {
        if (cmd == null || StringUtils.isBlank(cmd.getName()) || StringUtils.isBlank(cmd.getUrl())) {
            throw new ServiceException("附件名称与地址不能为空");
        }
        FeCrmTask exist = requireExists(id);
        JSONArray array = parseAttachments(exist.getAttachments());
        JSONObject item = new JSONObject();
        item.set("id", SnowflakeIdUtils.nextIdStr());
        item.set("name", cmd.getName());
        item.set("url", cmd.getUrl());
        item.set("size", cmd.getSize());
        // 端点带 @SaCheckPermission，此处必有登录态
        item.set("uploaderId", String.valueOf(LoginHelper.getUserId()));
        item.set("uploaderName", LoginHelper.getNickName());
        item.set("uploadTime", LocalDateTime.now().format(ATTACHMENT_TIME_FORMAT));
        array.add(item);
        exist.setAttachments(array.toString());
        taskRepository.update(exist);
        publishSync(exist, "UPSERT");
    }

    /**
     * 移除附件：按附件 id 从 jsonb 数组里过滤掉对应元素。
     * 只删元数据登记，不删磁盘文件 —— 统一上传的文件
     * 可能被其它业务引用，物理删除归文件管理模块统一处理。
     */
    @Transactional(rollbackFor = Exception.class)
    public void removeAttachment(Long id, String attachmentId) {
        if (StringUtils.isBlank(attachmentId)) {
            throw new ServiceException("附件 id 不能为空");
        }
        FeCrmTask exist = requireExists(id);
        JSONArray array = parseAttachments(exist.getAttachments());
        JSONArray kept = new JSONArray();
        boolean removed = false;
        for (Object element : array) {
            if (element instanceof JSONObject item && attachmentId.equals(item.getStr("id"))) {
                removed = true;
                continue;
            }
            kept.add(element);
        }
        if (!removed) {
            throw new ServiceException("附件不存在或已删除");
        }
        exist.setAttachments(kept.toString());
        taskRepository.update(exist);
        publishSync(exist, "UPSERT");
    }

    /** 解析附件 jsonb 文本；空文本 / 脏数据一律按空数组处理，不能让详情页整个打不开 */
    private JSONArray parseAttachments(String text) {
        if (StringUtils.isBlank(text)) {
            return new JSONArray();
        }
        try {
            return JSONUtil.parseArray(text);
        } catch (Exception e) {
            return new JSONArray();
        }
    }

    /**
     * 记一条任务操作轨迹（BP-04）。
     *
     * <p>任务没有审批单，所以 approvalId 留空；bizType 用 task。
     */
    private void recordFlow(FeCrmTask task, String action, String fromStatus, String toStatus, String remark) {
        CrmApprovalFlowCmd cmd = new CrmApprovalFlowCmd();
        cmd.setBizType(CrmDocDomainEnum.TASK.getCode());
        cmd.setBizId(task.getId());
        cmd.setAction(action);
        cmd.setFromStatus(fromStatus);
        cmd.setToStatus(toStatus);
        cmd.setRemark(remark);
        approvalFlowApplicationService.record(cmd);
    }

    /** 状态流转合法性判定 */
    private void assertTransition(FeCrmTask exist, String targetStatus) {
        TaskStatusEnum current = resolveStatus(exist.getStatus());
        TaskStatusEnum target = TaskStatusEnum.ofCode(targetStatus);
        if (target == null) {
            throw new ServiceException("任务状态「" + targetStatus + "」不合法");
        }
        if (!current.canTransitionTo(target)) {
            throw new ServiceException("任务状态不允许从「" + current.getLabel() + "」变更为「" + target.getLabel() + "」");
        }
    }

    /** 解析任务状态，脏数据直接报错而不是静默当成未开始 */
    private TaskStatusEnum resolveStatus(String status) {
        TaskStatusEnum current = TaskStatusEnum.ofCode(status);
        if (current == null) {
            throw new ServiceException("任务状态「" + status + "」不合法");
        }
        return current;
    }

    private String resolveTaskType(String taskType) {
        if (StringUtils.isBlank(taskType)) {
            return TaskTypeEnum.NORMAL.getCode();
        }
        if (TaskTypeEnum.ofCode(taskType) == null) {
            throw new ServiceException("任务类型「" + taskType + "」不合法");
        }
        return taskType;
    }

    /**
     * 生成任务编号：TK + 雪花 ID。
     * 用雪花 ID 而不是「时间戳 + 随机数」——
     * 雪花 ID 天然全局唯一且单调递增，编号按创建顺序排序时不需要再拼时间戳，
     * 随机后缀在并发建单下仍存在理论撞号。
     */
    private String generateTaskNo() {
        return TASK_NO_PREFIX + SnowflakeIdUtils.nextIdStr();
    }

        /**
     * 列表数据权限收敛（契约 §2.2）。
     *
     * <p>：口径统一交给 {@link CrmDataScopeResolver} 解析 ——
     * 各域各写一遍必然分叉（客户域收敛了、订单域没收敛），
     * 分叉在界面上表现为「某些页面看得到别人的数据、某些看不到」，极难定位。
     */
    private TaskQuery applyOwnerScope(TaskQuery query) {
        TaskQuery effective = query == null ? new TaskQuery() : query;
        CrmDataScopeResolver.resolve(
                effective.getScope(),
                effective::getOwnerId,
                effective::setOwnerId,
                effective::getDeptId,
                effective::setDeptId,
                null,
                null,
                true,
                true);
        return effective;
    }

    private FeCrmTask requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("任务 id 不能为空");
        }
        FeCrmTask exist = taskRepository.selectById(id);
        if (exist == null) {
            throw new ServiceException("任务不存在或已删除");
        }
        // C-2）：与日程同一处理 —— 列表按 owner_id（负责人）收敛，
        // 单条操作按「负责人或创建人」放行；只认负责人会让派发任务的人改不动自己派出去的单子。
        CrmScopeGuard.assertScope(exist, "任务",
                FeCrmTask::getId, FeCrmTask::getOwnerId, FeCrmTask::getCreatorId,
                FeCrmTask::getDeptId, null, null);
        return exist;
    }

    /** 当前登录人；定时任务 / 免登链路取不到时返回 null */
    private Long currentUserId() {
        try {
            return LoginHelper.getUserId();
        } catch (Exception e) {
            return null;
        }
    }
}
