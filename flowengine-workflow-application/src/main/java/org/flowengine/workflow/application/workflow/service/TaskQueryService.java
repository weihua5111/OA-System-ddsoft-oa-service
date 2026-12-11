package org.flowengine.workflow.application.workflow.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.application.step.StepOperationConfigApplicationServiceImpl;
import org.flowengine.workflow.application.step.dto.StepOperationConfigDTO;
import org.flowengine.workflow.application.workflow.converter.WorkflowPOConverter;
import org.flowengine.workflow.application.workflow.dto.*;
import org.flowengine.workflow.application.workflow.dto.PagedResult;
import org.flowengine.workflow.application.workflow.dto.TaskUserProfile;
import org.flowengine.workflow.application.workflow.vo.OpinionVO;
import org.flowengine.workflow.domain.gateway.FlowableEngineGateway;
import org.flowengine.workflow.domain.model.instance.InstInfo;
import org.flowengine.workflow.domain.model.instance.InstStepBrief;
import org.flowengine.workflow.domain.model.opinion.Opinion;
import org.flowengine.workflow.domain.model.user.StepSignUser;
import org.flowengine.workflow.domain.model.user.SysUser;
import org.flowengine.workflow.domain.repository.InstInfoRepository;
import org.flowengine.workflow.domain.repository.InstStepQueryRepository;
import org.flowengine.workflow.domain.repository.OpinionRepository;
import org.flowengine.workflow.domain.repository.ProcessOperateLogRepository;
import org.flowengine.workflow.domain.repository.StepSignUserRepository;
import org.flowengine.workflow.domain.repository.SysUserRepository;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.springframework.stereotype.Service;

/**
 * 任务列表查询与 VO 组装。
 * <p>
 * 由 {@link TaskApplicationService} 拆分而来：方法体自拆分起未做任何逻辑改动，
 * 只把原先同类内的直接调用改为对协作类的调用。
 *
 * <p>调用约束：事务边界与对 Controller 的暴露面由 {@link TaskApplicationService} 统一收口，
 * 外部一律通过它进入，不要直接注入本类。绕过门面调用虽然当前也能工作，
 * 但会跳过门面上标注的 {@code @Transactional}，事务边界就与经门面进来不一致了。</p>
 */
@Service
@RequiredArgsConstructor
public class TaskQueryService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(TaskQueryService.class);

    private final FlowableEngineGateway flowableEngineGateway;
    private final InstInfoRepository instInfoRepository;
    private final InstStepQueryRepository instStepQueryRepository;
    private final ObjectMapper objectMapper;
    private final OpinionRepository opinionRepository;
    private final OpinionApplicationService opinionApplicationService;
    private final ProcessOperateLogRepository processOperateLogRepository;
    private final StepOperationConfigApplicationServiceImpl stepOperationConfigService;
    private final StepSignUserRepository stepSignUserRepository;
    private final SysUserRepository sysUserRepository;
    private final TaskSupportService taskSupportService;

    /**
     * 获取我的待办任务
     * <p>
     * userId 为空（前端没传 / 没登录态）时，从 SaToken 安全上下文兜底取当前登录用户，
     * 避免 {@code stepSignUserRepository.listByUserId(null)} 在 PostgreSQL 下
     * 走 {@code WHERE user_id = NULL} 永远返回空集，导致「待我审批」Tab 始终显示 0 条。
     * <p>
     * 取不到登录态时再返回空列表（与前端异常兜底一致）。
     */
    public List<TaskVO> getMyTasks(String userId) {
        String resolvedUserId = taskSupportService.resolveCurrentUserId(userId);
        log.info("获取待办任务: userId={} (resolved={})", userId, resolvedUserId);
        List<StepSignUser> list = stepSignUserRepository.listByUserId(resolvedUserId);
        return enrichTasks(list);
    }

    /**
     * 获取我的已办任务
     * 对应 flowsvc 的 /process/yiBan
     * <p>
     * userId 为空时同样走 resolveCurrentUserId 兜底，与 getMyTasks 行为一致。
     */
    public List<TaskVO> getMyDoneTasks(String userId, Integer page, Integer size) {
        String resolvedUserId = taskSupportService.resolveCurrentUserId(userId);
        log.info("获取已办任务: userId={} (resolved={})", userId, resolvedUserId);
        List<StepSignUser> list = stepSignUserRepository.listDoneByUserId(resolvedUserId, page, size);
        return enrichTasks(list);
    }

    /**
     * 性能优化：只取「我的待办」涉及的实例ID，不做列表富化。
     *
     * <p>为什么单独开这个方法：日历视图只需要 instId 去查 {@code fe_wf_inst_info} 画时间条，
     * 而 {@link #getMyTasks} 会连带跑完整套 {@code enrichTasks}
     * ——批量实例、当前办理人、sys_user 姓名、步骤按钮配置、Jackson 反序列化，
     * 这些字段日历一个都不用，等于白跑 4 路批量 SQL。
     * 待办 + 已办各跑一遍富化，正是 {@code /workflow/task/calendar}
     * 比 {@code /workflow/task/todo} 慢数倍的主因（实测均值 620ms、最差 2366ms）。
     *
     * <p>SQL 与 {@link #getMyTasks} 复用同一条 {@code selectByUserId}，
     * 不另写一份「只查 inst_id」的语句：宁可多传几个字段，也要保证
     * 「日历上能看到的实例」与「待办列表」口径完全一致，不会因为两处各写一套 SQL 而漂移。
     *
     * @param userId 用户ID，为空时由登录态兜底（与 {@link #getMyTasks} 一致）
     * @return 去重后的实例ID，保持 SQL 返回顺序
     */
    public List<String> getMyTaskInstIds(String userId) {
        String resolvedUserId = taskSupportService.resolveCurrentUserId(userId);
        return distinctInstIds(stepSignUserRepository.listByUserId(resolvedUserId));
    }

    /**
     * 性能优化：只取「我的已办」涉及的实例ID，不做列表富化。
     *
     * <p>口径与 {@link #getMyDoneTasks} 完全一致（同一条 {@code selectDoneByUserId}，
     * 含「本人发起过的流程」补集），同样只做「取ID」这一步。
     *
     * @param userId 用户ID，为空时由登录态兜底
     * @param page   偏移量（语义与 {@link #getMyDoneTasks} 的入参一致）
     * @param size   条数上限
     * @return 去重后的实例ID，保持 SQL 返回顺序
     */
    public List<String> getMyDoneTaskInstIds(String userId, Integer page, Integer size) {
        String resolvedUserId = taskSupportService.resolveCurrentUserId(userId);
        return distinctInstIds(stepSignUserRepository.listDoneByUserId(resolvedUserId, page, size));
    }

    /**
     * 签字记录 → 去重后的实例ID。
     *
     * <p>用 LinkedHashSet 而不是 {@code stream().distinct()}：同人同实例可能有多个步骤/多条签字行，
     * 先落到集合再去重，既能省掉重复ID后续的 IN 查询量，也保留 SQL 的「最新在前」顺序。
     */
    private static List<String> distinctInstIds(List<StepSignUser> rows) {
        if (rows == null || rows.isEmpty()) {
            return List.of();
        }
        Set<String> instIds = new LinkedHashSet<>(rows.size() * 2);
        for (StepSignUser row : rows) {
            // getInstid()：该字段对外只有这个「兼容 oa-jeesite 旧系统」的小写访问器
            // （enrichTasks 里取 instId 用的也是它），写成 getInstId() 编译不过。
            String instId = row == null ? null : row.getInstid();
            if (instId != null && !instId.isBlank()) {
                instIds.add(instId);
            }
        }
        return new ArrayList<>(instIds);
    }

    /**
     * 获取已办任务数量
     * <p>
     * userId 为空时同样走 resolveCurrentUserId 兜底。
     */
    public long getMyDoneTasksCount(String userId) {
        String resolvedUserId = taskSupportService.resolveCurrentUserId(userId);
        return stepSignUserRepository.countDoneByUserId(resolvedUserId);
    }

    /**
     * 兼容层：待办分页
     */
    public PagedResult<TaskVO> getTodoTasks(Long userId, int pageNum, int pageSize) {
        String uid = String.valueOf(userId);
        int offset = Math.max(0, (pageNum - 1) * pageSize);
        var rows = stepSignUserRepository.listTodoByUserIdPage(uid, offset, pageSize);
        long total = stepSignUserRepository.countTodoByUserId(uid);
        return new PagedResult<>(rows.stream().map(this::convertToVO).toList(), total, pageNum, pageSize);
    }

    /**
     * 兼容层：已办分页
     */
    public PagedResult<TaskVO> getDoneTasks(Long userId, int pageNum, int pageSize) {
        String uid = String.valueOf(userId);
        int offset = Math.max(0, (pageNum - 1) * pageSize);
        var rows = stepSignUserRepository.listDoneByUserId(uid, offset, pageSize);
        long total = stepSignUserRepository.countDoneByUserId(uid);
        return new PagedResult<>(rows.stream().map(this::convertToVO).toList(), total, pageNum, pageSize);
    }

    /**
     * 兼容层：任务详情（别名）
     */
    public TaskVO getTask(String taskId) {
        return getTaskDetail(taskId);
    }

    /**
     * 获取任务详情
     */
    public TaskVO getTaskDetail(String taskId) {
        StepSignUser task = stepSignUserRepository.findByTaskId(taskId);
        if (task == null) {
            throw new WorkflowBusinessException("任务不存在: " + taskId);
        }
        return convertToVO(task);
    }

    /**
     * 获取实例的任务列表
     */
    public List<TaskVO> getTasksByInstance(String instId) {
        List<StepSignUser> list = stepSignUserRepository.listByInstId(instId);
        return list.stream().map(this::convertToVO).toList();
    }

    /**
     * 获取任务办理详情
     * 包含任务信息、表单配置、流程变量、审批历史等
     *
     * @param taskId 任务ID
     * @return 任务详情DTO
     */
    public TaskDetailDTO getTaskDetailForHandle(String taskId) {
        log.info("获取任务办理详情: taskId={}", taskId);

        // 获取任务基本信息
        StepSignUser task = stepSignUserRepository.findByTaskId(taskId);
        if (task == null) {
            throw new WorkflowBusinessException("任务不存在: " + taskId);
        }

        // 获取实例信息
        InstInfo instInfo = instInfoRepository.findByInstId(task.getInstid()).orElse(null);

        // 获取流程变量
        Map<String, Object> variables = flowableEngineGateway.getTaskVariables(taskId);

        // 获取审批历史
        List<HistoryStepDTO> historyList = getTaskHistory(taskId);

        // 获取流程追溯SVG
        String traceSvg = flowableEngineGateway.getProcessTraceSvg(task.getInstid());

        // 构建任务详情DTO
        return new TaskDetailDTO(
            task.getTaskId(),
            task.getStepid(),
            task.getStepid(), // stepName需要从步骤定义获取
            task.getInstid(),
            instInfo != null ? instInfo.getName() : null,
            task.getProcKey(),
            task.getProcKey(), // definitionKey
            task.getProcKey(), // definitionName需要从流程定义获取
            instInfo != null ? instInfo.getName() : null,
            instInfo != null ? instInfo.getBusinessKey() : null,
            task.getUserId(), // starterId
            taskSupportService.getUserNameById(task.getUserId()),
            task.getUserId(), // assigneeId
            taskSupportService.getUserNameById(task.getUserId()),
            task.getDealStatus() != null ? "pending" : "completed",
            null, // priority
            task.getCreateTime() != null ? task.getCreateTime().toString() : null,
            task.getReadTime() != null ? task.getReadTime().toString() : null,
            null, // dueDate
            false, // overdue
            true, // withdrawable
            true, // urgeable
            true, // delegatable
            true, // rejectable
            true, // signable
            null, // formId
            null, // formVersion
            null, // formConfig
            variables,
            historyList,
            traceSvg
        );
    }

    /**
     * 获取任务变量
     *
     * @param taskId 任务ID
     * @return 流程变量Map
     */
    public Map<String, Object> getTaskVariables(String taskId) {
        log.info("获取任务变量: taskId={}", taskId);
        return flowableEngineGateway.getTaskVariables(taskId);
    }

    /**
     * 获取任务审批历史
     *
     * @param taskId 任务ID
     * @return 审批历史列表
     */
    public List<HistoryStepDTO> getTaskHistory(String taskId) {
        log.info("获取任务审批历史: taskId={}", taskId);

        // 获取任务信息
        StepSignUser task = stepSignUserRepository.findByTaskId(taskId);
        if (task == null) {
            throw new WorkflowBusinessException("任务不存在: " + taskId);
        }

        // 获取意见列表
        List<Opinion> opinions = opinionRepository.findByInstId(task.getInstid());

        // 转换为HistoryStepDTO
        return opinions.stream().map(opinion -> new HistoryStepDTO(
            opinion.getStepId(),
            opinion.getStepId(), // stepKey
            opinion.getStepId(), // stepName
            opinion.getUserId(),
            taskSupportService.getUserNameById(opinion.getUserId()),
            "completed", // status
            opinion.getOpinionTypeStr(), // result
            opinion.getContent(),
            opinion.getCreateTime() != null ? opinion.getCreateTime().toString() : null,
            opinion.getCreateTime() != null ? opinion.getCreateTime().toString() : null,
            null // duration
        )).toList();
    }

    /**
     * 获取意见列表
     * 对应 flowsvc 的 /inststep/opinionsList
     */
    public List<OpinionVO> getOpinionList(String instId, String stepId) {
        log.info("获取意见列表: instId={}, stepId={}", instId, stepId);
        // 本接口原先直连 Mapper 取数，绕过了协同工作的
        // signOpinionOption/signOpinionMaskFlag 过滤，导致经办人可看到他人会签意见原文。
        // 改走已接入脱敏的意见查询口径；两个方法内部均为「实例+步骤」组合查询，不会跨实例串数据。
        List<Opinion> opinions;
        if (stepId != null && !stepId.isEmpty()) {
            opinions = opinionApplicationService.getOpinionsByInstIdAndStepId(instId, stepId);
        } else {
            opinions = opinionApplicationService.getOpinionsByInstId(instId);
        }
        return WorkflowPOConverter.INSTANCE.toOpinionVOListFromDomain(opinions);
    }

    /**
     * 兼容层：用户信息
     */
    public TaskUserProfile getUserInfo(Long userId) {
        SysUser u = sysUserRepository.findByUserId(userId);
        if (u == null) {
            throw new WorkflowBusinessException("用户不存在: " + userId);
        }
        return new TaskUserProfile(u.getUserId(), u.getUserName(), u.getNickName(), null);
    }

    private TaskVO convertToVO(StepSignUser po) {
        if (po == null) return null;
        TaskVO vo = new TaskVO();
        vo.setTaskId(po.getTaskId());
        vo.setStepId(po.getStepid());
        vo.setInstId(po.getInstid());
        vo.setUserId(po.getUserId());
        vo.setUserType(po.getUserType());
        vo.setDealStatus(po.getDealStatus());
        vo.setCreateTime(po.getCreateTime() != null ? po.getCreateTime().toString() : null);
        vo.setReceiveTime(po.getReadTime() != null ? po.getReadTime().toString() : null);
        return vo;
    }

    /**
     * +  ProcInst 字段。
     * <p>字段对齐：</p>
     * <ul>
     *   <li>instName/processName/name/snum/urgency/status/holdUpStatus/timeOutStatus/deleteStatus/startdate → inst_info</li>
     *   <li>curhandler → inst_step.curhandler（当前步骤办理人）</li>
     *   <li>starter/starterName → inst_info.starter + sys_user.nick_name（发起人）</li>
     *   <li>userName → sys_user.nick_name（当前待办人 userId 对应的姓名，不是发起人）</li>
     * </ul>
     */
    private List<TaskVO> enrichTasks(List<StepSignUser> list) {
        if (list == null || list.isEmpty()) {
            return List.of();
        }
        List<TaskVO> baseVOs = list.stream().map(this::convertToVO).toList();
        Set<String> instIds = list.stream()
                .map(StepSignUser::getInstid)
                .filter(s -> s != null && !s.isBlank())
                .collect(Collectors.toSet());
        if (instIds.isEmpty()) {
            return baseVOs;
        }

        // ============== 批量取实例 ==============
        // 一次查回本页全部实例：逐条 selectByInstId 会随任务数线性放大查询次数
        Map<String, InstInfo> instMap = new HashMap<>();
        final int instBatchSize = 500;
        List<String> instIdList = new ArrayList<>(instIds);
        for (int from = 0; from < instIdList.size(); from += instBatchSize) {
            int to = Math.min(from + instBatchSize, instIdList.size());
            List<String> part = instIdList.subList(from, to);
            try {
                List<InstInfo> infos = instInfoRepository.findByInstIds(part);
                if (infos != null) {
                    for (InstInfo po : infos) {
                        if (po.getInstId() != null) {
                            instMap.putIfAbsent(po.getInstId(), po);
                        }
                    }
                }
            } catch (Exception e) {
                log.warn("[任务列表] 批量查询实例失败 size={}, err={}", part.size(), e.getMessage());
            }
        }

        // ============== 收集所有 userId（当前待办人 + 发起人）批量查 sys_user ==============
        // 当前待办人 userId —— 来自 step_sign_user.userId，是当前任务的 assignee
        Set<String> userIds = list.stream()
                .map(StepSignUser::getUserId)
                .filter(s -> s != null && !s.isBlank())
                .collect(Collectors.toSet());
        // 发起人 userId —— 来自 inst_info.starter
        Set<String> starters = instMap.values().stream()
                .map(InstInfo::getStarter)
                .filter(s -> s != null && !s.isBlank())
                .collect(Collectors.toSet());
        userIds.addAll(starters);

        // 批量查 sys_user —— 兼容 String 和 Long 两种 userId 格式
        // 原对去重后的 userIds 逐个 safeSelectUserById 查询形成 N+1，
        // 改为一次 selectByUserIds 批量取回、内存按 String.valueOf(userId) 建索引后回填，
        // 姓名取值规则（nickName 优先、空则回退 userName）与原循环保持一致。
        Map<String, String> userIdToName = new HashMap<>();
        try {
            List<SysUser> users = sysUserRepository.findByUserIds(new ArrayList<>(userIds));
            if (users != null) {
                for (SysUser user : users) {
                    if (user == null || user.getUserId() == null) {
                        continue;
                    }
                    String realName = user.getNickName();
                    if (realName == null || realName.isBlank()) realName = user.getUserName();
                    if (realName != null && !realName.isBlank()) {
                        userIdToName.put(String.valueOf(user.getUserId()), realName);
                    }
                }
            }
        } catch (Throwable t) {
            log.debug("[任务列表] 批量查 sys_user 失败 size={}, err={}", userIds.size(), t.getMessage());
        }

        // ============== 批量查当前办理人（inst_step.curhandler） ==============
        Map<String, String> handlerMap = new HashMap<>();
        try {
            List<InstStepBrief> steps =
                    instStepQueryRepository.findCurrentStepsByInstIds(new ArrayList<>(instIds));
            if (steps != null) {
                for (var step : steps) {
                    if (step.getInstId() != null && step.getCurhandler() != null && !step.getCurhandler().isBlank()) {
                        handlerMap.put(step.getInstId(), step.getCurhandler());
                    }
                }
            }
        } catch (Exception e) {
            log.warn("[任务列表] 批量查询curhandler失败: {}", e.getMessage());
        }

        // 步骤操作按钮配置：原本每条任务单独查一次（N 次往返）。
        // 待办列表的流程定义通常只有少数几种，按 procId 去重后批量取回，再由内存索引回填。
        // 开发时间：2026-10-05
        // 作者：chenweihua
        Map<String, Map<String, StepOperationConfigDTO>> buttonConfigsByProcId = new HashMap<>();
        try {
            List<String> procIdList = instMap.values().stream()
                    .map(InstInfo::getProcId)
                    .filter(s -> s != null && !s.isBlank())
                    .distinct()
                    .toList();
            buttonConfigsByProcId = new HashMap<>(
                    stepOperationConfigService.getConfigsByDefinitionIds(procIdList));
        } catch (Exception e) {
            log.warn("[任务列表] 批量查询步骤按钮配置失败: {}", e.getMessage());
        }

        // ============== 回填所有字段 ==============
        for (TaskVO vo : baseVOs) {
            // userName —— 当前待办人的姓名（来自 step_sign_user.userId）
            if (vo.getUserId() != null) {
                vo.setUserName(userIdToName.getOrDefault(vo.getUserId(), vo.getUserId()));
            }
            // 流程实例字段对齐
            InstInfo inst = instMap.get(vo.getInstId());
            if (inst != null) {
                // instName 解析。
                // 旧代码 processName != null ? processName : (name != null ? name : processName)
                // 在 processName 为 null 时无论如何都返回 null，等于兜底失效。
                // 修正：processName -> name -> null；避免 processName=null 时两次返回值。
                // 优先级反过来 —— instName 是"实例标题"，必须与详情页同源
                // （fe_wf_inst_info.name 由「工作名称配置」的标题表达式求值写入），
                // 取不到标题（未配置表达式）时才回落到流程定义名 process_name。
                // processName 仍保留流程定义名，供列表的"流程名"列使用，不再与标题混用。
                String instName = inst.getName();
                if (instName == null || instName.isBlank()) {
                    instName = inst.getProcessName();
                }
                vo.setInstName(instName);
                vo.setProcessName(inst.getProcessName());
                vo.setStepName(inst.getCurrentStepName());
                vo.setCurstep(inst.getCurrentStepName());
                vo.setProcKey(inst.getProcKey());
                vo.setProcId(inst.getProcId());
                vo.setCurhandler(handlerMap.get(vo.getInstId()));
                vo.setSn(inst.getSn());
                vo.setUrgency(inst.getUrgency());
                vo.setStartdate(inst.getStartime() != null ? inst.getStartime().toString() : null);
                vo.setStatus(inst.getStatus());
                vo.setHoldUpStatus(inst.getHoldUpStatus());
                vo.setTimeOutStatus(inst.getTimeOutStatus());
                vo.setDeleteStatus(inst.getDeleteStatus());
                vo.setBusinessKey(inst.getBusinessKey());
                // 业务类型 → 直接读 inst_info.business_type（写入时已按 category_id 解析）
                vo.setBusinessType(inst.getBusinessType());
                vo.setTenantId(inst.getTenantId());
                // starter / starterName —— 发起人字段（区别于当前待办人 userName）
                String starter = inst.getStarter();
                vo.setStarter(starter);
                if (starter != null) {
                    vo.setStarterName(userIdToName.getOrDefault(starter, starter));
                }
                // 流程未结束 → 任务在引擎中处于 active 状态（isru=true）
                // 引用同包 SubmitPostProcessService 的唯一定义，不再另存一份副本：
                // 两处各写一个 3，一旦流程结束状态码调整就会漏改一处
                vo.setIsru(inst.getStatus() != null && inst.getStatus() != SubmitPostProcessService.INST_STATUS_ENDED);

                // 填充步骤操作按钮（linkageButton）
                try {
                    String procId = inst.getProcId();
                    String currentStepId = inst.getCurrentStepId();
                    if (procId != null && currentStepId != null) {
                        // 改走上面一次性取回的两级索引，键缺失即视为该步骤没有按钮配置。
                        StepOperationConfigDTO buttonConfig = buttonConfigsByProcId
                                .getOrDefault(procId, Map.of())
                                .get(currentStepId);
                        if (buttonConfig != null && buttonConfig.getButtonConfig() != null) {
                            // 序列化按钮配置为 JSON 数组字符串，兼容前端 linkageButton 字段
                            String buttonJson = objectMapper.writeValueAsString(buttonConfig.getButtonConfig());
                            vo.setLinkageButton(buttonJson);
                            log.debug("[任务列表] 填充按钮配置成功: instId={}, procId={}, stepId={}, buttons={}",
                                    vo.getInstId(), procId, currentStepId, buttonJson);
                        }
                    }
                } catch (Exception e) {
                    log.warn("[任务列表] 填充按钮配置失败: instId={}, err={}", vo.getInstId(), e.getMessage());
                }

                // 填充 appConventionButton（固定顺序的常规按钮）
                // [0]办理 [1]加签 [2]委托 [3]收回 [4]查看
                // 待办(isru=true)时显示：办理、加签、委托
                // 已办时显示：收回
                // 非主办人时显示：查看
                try {
                    boolean isru = Boolean.TRUE.equals(vo.getIsru());
                    List<Map<String, Object>> conventionButtons = new java.util.ArrayList<>();
                    if (isru) {
                        // 待办：办理、加签、委托
                        conventionButtons.add(Map.of("label", "办理", "value", true));
                        conventionButtons.add(Map.of("label", "加签", "value", true));
                        conventionButtons.add(Map.of("label", "委托", "value", true));
                        conventionButtons.add(Map.of("label", "收回", "value", false));
                        conventionButtons.add(Map.of("label", "查看", "value", true));
                    } else {
                        // 已办：收回、查看
                        conventionButtons.add(Map.of("label", "办理", "value", false));
                        conventionButtons.add(Map.of("label", "加签", "value", false));
                        conventionButtons.add(Map.of("label", "委托", "value", false));
                        // 收回按钮逻辑：在 ProcessTaskTable.vue 中通过 takeBack 字段控制
                        conventionButtons.add(Map.of("label", "收回", "value", true));
                        conventionButtons.add(Map.of("label", "查看", "value", true));
                    }
                    vo.setAppConventionButton(objectMapper.writeValueAsString(conventionButtons));
                } catch (Exception e) {
                    log.warn("[任务列表] 填充 appConventionButton 失败: instId={}, err={}", vo.getInstId(), e.getMessage());
                }

                // 填充 appConfigurationButton（自定义按钮，暂无数据源时返回空数组）
                try {
                    vo.setAppConfigurationButton("[]");
                } catch (Exception e) {
                    log.warn("[任务列表] 填充 appConfigurationButton 失败: instId={}, err={}", vo.getInstId(), e.getMessage());
                }
            }
        }
        return baseVOs;
    }

    /**
     * 流程数据完整性诊断。
     * <p>
     * 检查某实例相关的 6 张表是否数据齐全，用于端到端测试 / 排错。
     * 任何 @GetMapping("/diagnose") 都可以调用此接口查看流程状态。
     * </p>
     *
     * @param instId 流程实例 ID
     * @return 诊断报告 Map
     */
    public java.util.Map<String, Object> diagnoseFlowData(String instId) {
        java.util.Map<String, Object> report = new java.util.LinkedHashMap<>();
        report.put("instId", instId);
        java.util.List<String> issues = new java.util.ArrayList<>();

        // 1. inst_info
        InstInfo info = instInfoRepository.findByInstId(instId).orElse(null);
        if (info == null) {
            issues.add("fe_wf_inst_info: 记录不存在");
        } else {
            report.put("inst_info.status", info.getStatus());
            report.put("inst_info.current_step_name", info.getCurrentStepName());
            if (info.getStatus() == null) issues.add("inst_info.status 为 null");
        }

        // 2. step_sign_user
        var signUsers = stepSignUserRepository.listByInstId(instId);
        report.put("step_sign_user.count", signUsers == null ? 0 : signUsers.size());
        if (signUsers == null || signUsers.isEmpty()) {
            issues.add("fe_wf_step_sign_user: 没有任何待办记录");
        }

        // 3. inst_step (核心问题表)
        var instSteps = instStepQueryRepository.findByInstId(instId);
        report.put("inst_step.count", instSteps == null ? 0 : instSteps.size());
        if (instSteps != null) {
            long finished = instSteps.stream().filter(s -> s.getDealTime() != null).count();
            long pending = instSteps.stream().filter(s -> s.getDealTime() == null).count();
            report.put("inst_step.finished", finished);
            report.put("inst_step.pending", pending);
            if (finished == 0 && (signUsers == null || signUsers.isEmpty())) {
                issues.add("fe_wf_inst_step: 无任何已完成记录（步骤条会卡在'申请'）");
            }
        }

        // 4. opinion
        var opinions = opinionRepository.findByInstId(instId);
        report.put("opinion.count", opinions == null ? 0 : opinions.size());

        // 5. operate_log
        // countByProcessInstanceId 端口内部转发同一条 selectByProcessInstanceId 自定义 SQL 再取 size，
        // 条数口径（含 ORDER BY）与迁移前完全一致；(int) 收窄保持报告 Map 的值类型不变。
        long logCount = processOperateLogRepository.countByProcessInstanceId(instId);
        report.put("operate_log.count", (int) logCount);
        if (logCount == 0) {
            issues.add("fe_wf_operate_log: 没有任何操作日志");
        }

        // 6. stepsForFrontend 模拟走一步
        if (info != null) {
            try {
                org.flowengine.workflow.application.workflow.service.ProcessInstanceApplicationService pias =
                    org.flowengine.common.core.utils.SpringUtils.getBean(org.flowengine.workflow.application.workflow.service.ProcessInstanceApplicationService.class);
                // 直接调私有不方便，改为通过 /process/instance/profile?instId=X 路径（让前端触发）
                report.put("frontend_trigger", "重新打开详情页触发 getProfileDetail（含步骤列表构建）");
            } catch (Exception e) {
                log.warn("[diagnoseFlowData] 获取 ProcessInstanceApplicationService 失败: {}", e.getMessage());
            }
        }

        report.put("issues", issues);
        report.put("healthy", issues.isEmpty());
        return report;
    }

}
