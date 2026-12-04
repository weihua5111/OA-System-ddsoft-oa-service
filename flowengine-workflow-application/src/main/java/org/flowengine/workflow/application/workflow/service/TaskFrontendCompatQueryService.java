package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.workflow.dto.TaskVO;
import org.flowengine.workflow.application.workflow.util.BatchQueryUtil;
import org.flowengine.workflow.domain.gateway.SysUserProfileGateway;
import org.flowengine.workflow.domain.model.definition.Category;
import org.flowengine.workflow.domain.model.definition.WorkflowModel;
import org.flowengine.workflow.domain.model.instance.InstCc;
import org.flowengine.workflow.domain.model.instance.InstInfo;
import org.flowengine.workflow.domain.model.instance.InstStepBrief;
import org.flowengine.workflow.domain.repository.CategoryRepository;
import org.flowengine.workflow.domain.repository.InstCcRepository;
import org.flowengine.workflow.domain.repository.InstInfoRepository;
import org.flowengine.workflow.domain.repository.InstStepQueryRepository;
import org.flowengine.workflow.domain.repository.StepSignUserQueryRepository;
import org.flowengine.workflow.domain.repository.WorkflowModelRepository;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 前端 {@code /workflow/task/*} 兼容路径的查询聚合服务。
 *
 * <p><b>为什么单独建一个服务而不是把方法散着加进现有 Service</b>：
 * 原 {@code WorkflowTaskFrontendCompatController} 为了「省一层开销」直接注入了 5 个
 * infrastructure Mapper（InstInfo / InstStep / InstCC / SysUser / StepSignUser），
 * 自己写计数、分页、列表补全，把 application 层的职责搬进了 api 层。
 * 这些查询横跨 4 张表、5 个端口，塞进任何既有 Service 都会让那个类的职责失焦，
 * 因此按「同一批前端兼容接口」聚成一个服务，Controller 只做参数接收与单行转发。
 *
 * <p><b>口径即契约</b>：本类每个计数方法的注释都写明了它与旧 Mapper 方法的对应关系。
 * 这些数字直接渲染成前端 tab 角标，改一个过滤条件就会造成「角标与列表行数对不上」，
 * 因此口径变更必须显式 review，不允许顺手加条件。
 *
 * <p>本类只承接「兼容路径原有的查询与补全动作」，不新增业务语义。
 *
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TaskFrontendCompatQueryService {

    /** 批量补全实例信息时的分片大小：控制单次 IN 查询的 id 个数，避免 IN 列表过长撑爆 SQL */
    private static final int INST_INFO_QUERY_BATCH = 500;

    private final InstInfoRepository instInfoRepository;
    private final InstCcRepository instCcRepository;
    private final StepSignUserQueryRepository stepSignUserQueryRepository;
    private final InstStepQueryRepository instStepQueryRepository;
    private final SysUserProfileGateway sysUserProfileGateway;
    /**  → 分类」，走领域仓储不直连 Mapper */
    private final WorkflowModelRepository workflowModelRepository;
    private final CategoryRepository categoryRepository;
    /**
     * 收回按钮要按「当前登录人是否实际下推人」判断，
     * 登录态取 {@code TaskSupportService#resolveLoginUserId()}（与撤回、提交等写链路同一口径，
     * 不能信任前端传的 userId）。
     */
    private final TaskSupportService taskSupportService;

    // ==================== 批量计数（/task/counts、/task/counts/formId） ====================

    /**
     * 批量统计五路任务数量（待办/已办/我的申请/抄送/我的抄送）。
     *
     * <p>返回的 key 即前端契约，含 12 个字段：
     * <ul>
     *   <li>tab 角标（精确 status=1）：todoCount / doneCount / myApplyCount / ccCount / myCcCount / allRunningCount</li>
     *   <li>抄送未读角标：ccUnreadCount（抄送我的未读数）/ myCcUnreadCount（我抄送的未读数）</li>
     *   <li>历史口径（含挂起）：myApplyRunningCount / doneRunningCount / ccRunningCount / myCcRunningCount</li>
     * </ul>
     * 两套口径并存是历史原因（20260804 语义变更时保留了旧字段），不在本类统一。
     *
     * <p>20261204-chenweihua 新增 ccUnreadCount / myCcUnreadCount：
     * 「抄送我的」「我抄送的」两个 Tab 的角标要表示「还有多少条抄送没人看」，
     * 接收人读过（read_status=1）就应该消掉，与 status=1 的运行中口径是两回事。
     * 原有的 ccCount / myCcCount 仍保持「status=1 行数」口径不动 —— 工作台等其它页面在消费它们。
     *
     * @param userId 用户ID
     * @return 字段名 → 数量
     */
    public Map<String, Long> batchCounts(String userId) {
        // tab 角标口径：该 tab 列表里 status===1 的行数
        long todoCount = stepSignUserQueryRepository.countTodoByUserId(userId);
        long doneCount = stepSignUserQueryRepository.countDoneByUserIdStatus1(userId);
        long myApplyCount = instInfoRepository.countTodoByStarterStatus1(userId);
        long ccCount = instCcRepository.countCcToUserRunningStatus1(userId);
        long myCcCount = instCcRepository.countCcFromUserRunningStatus1(userId);
        // 全部 tab 角标 = 五路并集去重后 status=1 的总数，与 /task/all 列表口径严格对齐
        long allRunningCount = instInfoRepository.countAllRunningByUserId(userId);

        // 旧字段保留（前端可能仍有引用），单独命名避免与上面 6 个 tab 角标冲突
        long myApplyRunningCount = instInfoRepository.countTodoByStarter(userId);
        long doneRunningCount = instInfoRepository.countDoneRunningByUserId(userId);
        long ccRunningCount = instCcRepository.countCcToUserRunning(userId);
        long myCcRunningCount = instCcRepository.countCcFromUserRunning(userId);

        // 抄送未读角标：按 read_status 统计，接收人读过后立即从角标里消失
        long ccUnreadCount = instCcRepository.countUnreadByCcUserId(userId);
        long myCcUnreadCount = instCcRepository.countUnreadByCcFormUserId(userId);

        // 12 对 key-value 超出 Map.of 的 10 对上限，改用 ofEntries
        return Map.ofEntries(
                Map.entry("todoCount", todoCount),
                Map.entry("doneCount", doneCount),
                Map.entry("myApplyCount", myApplyCount),
                Map.entry("myApplyRunningCount", myApplyRunningCount),
                Map.entry("doneRunningCount", doneRunningCount),
                Map.entry("ccCount", ccCount),
                Map.entry("myCcCount", myCcCount),
                Map.entry("ccUnreadCount", ccUnreadCount),
                Map.entry("myCcUnreadCount", myCcUnreadCount),
                Map.entry("ccRunningCount", ccRunningCount),
                Map.entry("myCcRunningCount", myCcRunningCount),
                Map.entry("allRunningCount", allRunningCount)
        );
    }

    /**
     * 按表单维度批量统计五路任务数量（均为「运行中」口径）。
     *
     * <p>字段命名与 {@link #batchCounts(String)} 保持一致，前端 updateCounts 可共用映射逻辑；
     * 额外带一个 {@code totalNum}（= allRunningCount）兼容旧字段。
     *
     * @param userId 用户ID
     * @param formId 表单ID
     * @return 字段名 → 数量
     */
    public Map<String, Long> batchCountsByFormId(String userId, String formId) {
        long todoRunning = instInfoRepository.countTodoByFormIdAndUserId(formId, userId);
        long myApplyRunningCount = instInfoRepository.countMyApplyRunningByFormId(formId, userId);
        long doneRunningCount = instInfoRepository.countDoneRunningByFormIdAndUserId(formId, userId);
        long ccRunningCount = instInfoRepository.countCcToUserRunningByFormId(formId, userId);
        long myCcRunningCount = instInfoRepository.countCcFromUserRunningByFormId(formId, userId);
        long allRunningCount = todoRunning + doneRunningCount + myApplyRunningCount
                + ccRunningCount + myCcRunningCount;

        // 20261204-chenweihua：抄送未读角标是「有没有人看」的通知口径，不按表单维度切分，
        // 这里与 batchCounts 取同一份用户级未读数，保证两条取数路径的角标含义一致。
        long ccUnreadCount = instCcRepository.countUnreadByCcUserId(userId);
        long myCcUnreadCount = instCcRepository.countUnreadByCcFormUserId(userId);

        // 13 对 key-value 超出 Map.of 的 10 对上限，用 ofEntries
        return Map.ofEntries(
                Map.entry("todoCount", todoRunning),
                Map.entry("doneCount", doneRunningCount),
                Map.entry("myApplyCount", myApplyRunningCount),
                Map.entry("myApplyRunningCount", myApplyRunningCount),
                Map.entry("doneRunningCount", doneRunningCount),
                Map.entry("ccCount", ccRunningCount),
                Map.entry("myCcCount", myCcRunningCount),
                Map.entry("ccUnreadCount", ccUnreadCount),
                Map.entry("myCcUnreadCount", myCcUnreadCount),
                Map.entry("ccRunningCount", ccRunningCount),
                Map.entry("myCcRunningCount", myCcRunningCount),
                Map.entry("allRunningCount", allRunningCount),
                Map.entry("totalNum", allRunningCount)
        );
    }

    // ==================== 我发起的任务（/task/my-launch） ====================

    /**
     * 按发起人 + 关键词 + 流水号分页查询实例。
     *
     * @param userId  发起人
     * @param keyword 关键词（可空/空白）
     * @param sn      流水号（可空/空白）
     * @param offset  偏移量
     * @param limit   每页条数
     * @return 实例列表
     */
    public List<InstInfo> findMyLaunchPage(String userId, String keyword, String sn, int offset, int limit) {
        return instInfoRepository.findByStarterWithFilter(userId, keyword, sn, offset, limit);
    }

    /**
     * 按发起人 + 关键词 + 流水号统计实例总数（条件与 {@link #findMyLaunchPage} 一致）。
     */
    public long countMyLaunch(String userId, String keyword, String sn) {
        return instInfoRepository.countByStarterWithFilter(userId, keyword, sn);
    }

    /**
     * {@code /task/all} 第 3 路「我的申请」：按发起人限量拉取，不带 keyword/sn 过滤
     * （关键词由并集合并后统一再过一遍，见 Controller 侧第 7 步）。
     *
     * @param userId 发起人
     * @param limit  单路拉取上限（防御单用户实例爆炸）
     * @return 实例列表
     */
    public List<InstInfo> findMyApplyForUnion(String userId, int limit) {
        return instInfoRepository.findByStarterWithFilter(userId, null, null, 0, limit);
    }

    // ==================== 列表补全（/task/all、/task/copy、/task/cc 共用） ====================

    /**
     * 批量补全 {@code instId → InstInfo}。
     *
     * <p>一次查回一页所需的全部实例：逐条 {@code findByInstId} 会随列表长度线性放大查询次数。
     * IN 列表按 {@value #INST_INFO_QUERY_BATCH} 条分片，单片失败只记日志不抛出 ——
     * 与迁移前 Controller 的实现一致，避免某一片超时把整个列表接口打成 500。
     *
     * @param instIds 实例ID列表，允许为 null 或空
     * @return instId → 实例信息；未命中的 key 不包含在内
     */
    public Map<String, InstInfo> batchInstInfo(List<String> instIds) {
        Map<String, InstInfo> map = new LinkedHashMap<>();
        if (instIds == null || instIds.isEmpty()) {
            return map;
        }
        List<InstInfo> rows = BatchQueryUtil.queryInBatches(instIds, INST_INFO_QUERY_BATCH, part -> {
            try {
                return instInfoRepository.findByInstIds(part);
            } catch (Exception e) {
                log.warn("[task-compat] 批量查询实例失败: size={}, err={}", part.size(), e.getMessage());
                return List.of();
            }
        });
        for (InstInfo info : rows) {
            if (info.getInstId() != null) {
                map.putIfAbsent(info.getInstId(), info);
            }
        }
        return map;
    }

    /**
     * 批量补全 {@code instId → curhandler}（当前办理人）。
     *
     * @param instIds 实例ID列表，允许为 null 或空
     * @return instId → 当前办理人；空值不写入
     */
    public Map<String, String> batchCurhandler(List<String> instIds) {
        Map<String, String> map = new LinkedHashMap<>();
        if (instIds == null || instIds.isEmpty()) {
            return map;
        }
        try {
            List<InstStepBrief> steps = instStepQueryRepository.findCurrentStepsByInstIds(instIds);
            if (steps != null) {
                for (InstStepBrief step : steps) {
                    if (step.getInstId() != null && step.getCurhandler() != null
                            && !step.getCurhandler().isBlank()) {
                        map.putIfAbsent(step.getInstId(), step.getCurhandler());
                    }
                }
            }
        } catch (Exception e) {
            log.warn("[task-compat] 批量查询 curhandler 失败: {}", e.getMessage());
        }
        return map;
    }

    // ==================== 抄送写操作（/task/cc/{id}/confirm、/task/cc/{id}） ====================

    /**
     * 逻辑删除抄送记录。
     *
     * <p>刻意不复用 {@link InstCcApplicationService#deleteCc(Long)}：那个方法会额外写一条
     * {@code fe_wf_operate_log} 操作日志。本次是分层搬迁，不借机新增副作用，
     * 保持与迁移前 Controller 直连 {@code InstCCMapper.deleteByCcId} 的行为完全一致。
     *
     * @param ccId 抄送记录ID
     * @return 受影响行数，0 表示记录不存在
     */
    public int deleteCcById(Long ccId) {
        return instCcRepository.deleteByCcId(ccId);
    }

    // ==================== 用户真实姓名解析 ====================

    /**
     * 单个 userId → 真实姓名（昵称优先，为空回落登录名）。
     *
     * @param userId 用户标识
     * @return 真实姓名；查不到返回 null，调用方应保留原 userId 兜底
     */
    public String findRealName(String userId) {
        return sysUserProfileGateway.findRealName(userId);
    }

    /**
     * 一批 userId → 真实姓名。
     *
     * <p><b>为什么必须批量</b>：迁移前 Controller 用一个 static ConcurrentHashMap 缓存姓名，
     * 那个缓存无上限、不失效、跨租户共享，既是内存泄漏也是脏数据源。改成一次 IN 查询后
     * 既消除 N+1，也不需要缓存 —— 单次请求内的映射由调用方自己持有。
     *
     * @param userIds 用户标识列表，允许为 null 或空
     * @return userId → 真实姓名；未命中的 key 不包含在内
     */
    public Map<String, String> findRealNames(List<String> userIds) {
        return sysUserProfileGateway.findRealNames(userIds);
    }

    /**
     * 从抄送记录里收集需要解析姓名的发起人ID（去重、剔空）。
     *
     * <p>供 Controller 在组装 VO 之前做一次批量预取，避免逐条查 sys_user。
     */
    public static List<String> collectStarterIds(List<InstCc> ccList, Map<String, InstInfo> instMap) {
        if (ccList == null || ccList.isEmpty()) {
            return List.of();
        }
        return ccList.stream()
                .map(cc -> instMap == null ? null : instMap.get(cc.getInstId()))
                .filter(Objects::nonNull)
                .map(InstInfo::getStarter)
                .filter(s -> s != null && !s.isBlank())
                .distinct()
                .collect(Collectors.toList());
    }

    // ==================== 列表展示字段补全（当前办理人姓名 / 业务类型） ====================

    /**
     * 给任务列表补两个「只用于展示」的字段，各接口返回前调一次即可。
     *
     * <p><b>1) currentHandlerName —— 当前办理人姓名</b><br>
     * 引擎把待办人写在 {@code fe_wf_inst_step.deal_user}，写入口径是登录态复合标示
     * 「用户类型:用户ID」（{@code LoginUser.getLoginId()}，见
     * {@code SubmitPostProcessService#buildCurhandler}），多人用逗号拼接。
     * 各列表接口只把它原样塞进 {@code curhandler / currentHandler}，
     * 前端「当前办理人」列因此露出 {@code sys_user:1} 这种内部标示。
     * 这两个字段<b>不能</b>改写成姓名：{@code approval/index.vue} 的
     * {@code isCurrentUserHandler} 要靠它们与当前用户 ID 比对，决定「办理/加签/委托」按钮显隐。
     * 所以姓名单独放 {@code currentHandlerName}，前端只在列渲染里读它。</p>
     *
     * <p><b>2) businessType —— 业务类型兜底</b><br>
     * {@code fe_wf_inst_info.business_type} 绝大多数为空（发起链路只传
     * procKey/procId/title/formData，从不传业务类型），列只能显示「-」。
     * 按项目既有口径（{@code AppBusinessQueryService} 的
     * {@code COALESCE(NULLIF(business_type,''), 流程定义分类名)}）用流程定义所属分类名兜底。</p>
     *
     * <p><b>性能</b>：按「去重后的办理人 / procKey」各批量查一次，
     * 且只在真有要补的行时才发查询（无办理人、业务类型已有值的页面一次库都不查）；
     * 分类名在同一次调用内再按 categoryId 去重复用，不会出现逐行查库。</p>
     *
     * @param tasks 当前页任务列表，允许 null / 空；只就地改 VO 字段，不增删元素
     */
    public void enrichTaskDisplay(List<TaskVO> tasks) {
        if (tasks == null || tasks.isEmpty()) {
            return;
        }
        // 1) 先扫一遍去重：谁要查姓名、谁要兜底业务类型
        Set<String> handlerUserIds = new LinkedHashSet<>();
        Set<String> procKeys = new LinkedHashSet<>();
        for (TaskVO task : tasks) {
            if (isBlank(task.getCurrentHandlerName())) {
                handlerUserIds.addAll(handlerUserIdsOf(rawHandler(task)));
            }
            if (isBlank(task.getBusinessType()) && !isBlank(task.getProcKey())) {
                procKeys.add(task.getProcKey());
            }
        }
        // 2) 各自一次批量查库（都为空时下面两个 map 直接是空，不产生任何 SQL）
        Map<String, String> realNames = handlerUserIds.isEmpty()
                ? Map.of()
                : sysUserProfileGateway.findRealNames(new ArrayList<>(handlerUserIds));
        Map<String, String> categoryNames = procKeys.isEmpty()
                ? Map.of()
                : batchCategoryNames(procKeys);
        // 3) 回写
        for (TaskVO task : tasks) {
            if (isBlank(task.getCurrentHandlerName())) {
                task.setCurrentHandlerName(handlerNamesOf(rawHandler(task), realNames));
            }
            if (isBlank(task.getBusinessType())) {
                task.setBusinessType(categoryNames.get(task.getProcKey()));
            }
        }
        // 4) ：回填「能否收回」，口径见 batchCanWithdraw
        Map<String, Boolean> canWithdraw = batchCanWithdraw(tasks);
        for (TaskVO task : tasks) {
            task.setCanWithdraw(Boolean.TRUE.equals(canWithdraw.get(task.getInstId())));
        }
    }

    /**
     * 批量计算每行能否收回。
     *
     * <p><b>业务规则</b>（用户 20261127 明确）：流程提交后、下一步骤的主办人/经办人
     * <b>还没阅读</b>之前，只有<b>实际把流程从本步骤下推到下一步骤的那个人</b>
     * 可以把流程收回到上一步骤。因此：
     * <ul>
     *   <li>不是下推人（含同一步骤的其他经办人）→ 不能收回；</li>
     *   <li>下一步骤已有人阅读 → 不能收回；</li>
     *   <li>流程已结束（已完成/已退回/已作废）→ 不能收回；</li>
     *   <li>不能收回的，前端不渲染【收回】按钮。</li>
     * </ul>
     * 收回按<b>实例</b>判断，与"这行代表哪个 Tab 的哪一步"无关，所以五个列表统一在这里回填。
     *
     * <p><b>性能</b>：整页只发两条批量 SQL（下推人一条、已读一条），
     * 且第二步只在「本页确实有自己是下推人的实例」时才查，不做逐行查询、不调 Flowable。
     * IN 列表按 {@value #INST_INFO_QUERY_BATCH} 条分片（与实例批量补全同一批大小）。
     *
     * @param tasks 当前页任务列表（非空，调用方已判空）
     * @return instId → 能否收回；取不到登录态时返回空 Map（即全部不可收回）
     */
    private Map<String, Boolean> batchCanWithdraw(List<TaskVO> tasks) {
        // 登录态优先：收回资格与"当前登录人"强相关，取不到就一律不给收回入口
        String loginUserId = taskSupportService.resolveLoginUserId();
        if (isBlank(loginUserId)) {
            return Map.of();
        }
        List<String> instIds = tasks.stream()
                .map(TaskVO::getInstId)
                .filter(id -> !isBlank(id))
                .distinct()
                .collect(Collectors.toList());
        if (instIds.isEmpty()) {
            return Map.of();
        }
        // 1) 谁是实际下推人：没有可收回上一步的实例不会出现在这里
        Map<String, String> pushers = new LinkedHashMap<>();
        for (int from = 0; from < instIds.size(); from += INST_INFO_QUERY_BATCH) {
            List<String> part = instIds.subList(from, Math.min(from + INST_INFO_QUERY_BATCH, instIds.size()));
            pushers.putAll(stepSignUserQueryRepository.lastPusherUserIds(part));
        }
        // 2) 只保留"当前登录人就是下推人"的实例，其余直接判定不可收回
        List<String> mine = pushers.entrySet().stream()
                .filter(e -> loginUserId.equals(e.getValue()))
                .map(Map.Entry::getKey)
                .collect(Collectors.toList());
        if (mine.isEmpty()) {
            return Map.of();
        }
        // 3) 下一步骤已有人阅读 → 不能收回（已读口径：sign_user.read_time 非空）
        Set<String> readInstIds = new LinkedHashSet<>();
        for (int from = 0; from < mine.size(); from += INST_INFO_QUERY_BATCH) {
            List<String> part = mine.subList(from, Math.min(from + INST_INFO_QUERY_BATCH, mine.size()));
            readInstIds.addAll(stepSignUserQueryRepository.listReadInstIdsAtCurrentStep(part));
        }
        Map<String, Boolean> result = new LinkedHashMap<>(mine.size());
        for (String instId : mine) {
            result.put(instId, !readInstIds.contains(instId));
        }
        return result;
    }

    /** 原始办理人串：{@code curhandler} 优先，兼容只设了别名字段 {@code currentHandler} 的接口 */
    private static String rawHandler(TaskVO task) {
        if (!isBlank(task.getCurhandler())) {
            return task.getCurhandler().trim();
        }
        return isBlank(task.getCurrentHandler()) ? null : task.getCurrentHandler().trim();
    }

    /**
     * 办理人串 → 纯用户ID 列表。
     *
     * <p>deal_user 写入口径不统一：{@code buildCurhandler} 拼的是 {@code 用户类型:用户ID}，
     * 而 {@code WorkflowStartStepApplicationService} 直接写发起人 ID（纯数字）。
     * 要拿它去 sys_user 取姓名就必须先剥类型前缀，否则永远查不到。
     * 只在冒号后面全是数字时才剥，避免误伤含冒号的登录名。</p>
     */
    private static List<String> handlerUserIdsOf(String raw) {
        if (raw == null) {
            return List.of();
        }
        List<String> ids = new ArrayList<>(2);
        for (String token : raw.split(",")) {
            String userId = toUserId(token);
            if (userId != null) {
                ids.add(userId);
            }
        }
        return ids;
    }

    /** 单个 deal_user token → 纯用户ID；空 token 返回 null */
    private static String toUserId(String token) {
        String trimmed = token.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        int sep = trimmed.lastIndexOf(':');
        if (sep < 0) {
            return trimmed;
        }
        String tail = trimmed.substring(sep + 1);
        // 后缀不是纯数字（如 "a:b:c" 这类登录名）时原样保留，交给查名逻辑兜底
        return tail.isEmpty() || !tail.chars().allMatch(Character::isDigit) ? trimmed : tail;
    }

    /**
     * 办理人串 → 姓名串（多人顿号分隔）。
     * 查不到用户的（离职、外部账号等）保留纯用户ID，不让整格空白。
     */
    private static String handlerNamesOf(String raw, Map<String, String> realNames) {
        if (raw == null) {
            return null;
        }
        StringBuilder names = new StringBuilder(raw.length());
        for (String token : raw.split(",")) {
            String userId = toUserId(token);
            if (userId == null) {
                continue;
            }
            if (names.length() > 0) {
                names.append('、');
            }
            String realName = realNames.get(userId);
            names.append(isBlank(realName) ? userId : realName.trim());
        }
        return names.length() == 0 ? null : names.toString();
    }

    /**
     * procKey → 流程定义所属分类名。
     * 同一 modelKey 会有多个版本，取最新版本的分类即可；分类查不到时该行不写，留给前端显示「-」。
     */
    private Map<String, String> batchCategoryNames(Set<String> procKeys) {
        Map<String, String> result = new LinkedHashMap<>(procKeys.size());
        // categoryId → 分类名：本次调用内的缓存，同分类的多个流程共用一次查询（查不到记空串，不再重复查）
        Map<Long, String> nameByCategoryId = new LinkedHashMap<>();
        for (String procKey : procKeys) {
            workflowModelRepository.findLatestByModelKey(procKey)
                    .map(WorkflowModel::getCategoryId)
                    .ifPresent(categoryId -> {
                        String categoryName = nameByCategoryId.computeIfAbsent(
                                categoryId, id -> categoryRepository.findById(id)
                                        .map(Category::getCategoryName)
                                        .orElse(""));
                        if (!isBlank(categoryName)) {
                            result.putIfAbsent(procKey, categoryName);
                        }
                    });
        }
        return result;
    }

    /**
     * D9 —— 批量解析 procKey → 分类ID（字符串）。
     * <p>
     * 抄送列表按分类过滤要用：实例本身不存 categoryId，分类挂在流程模型上
     * （fe_wf_model.category_id，即 fe_wf_category.id 数字主键），与前端分类树
     * 节点 key（String(category.id)）同一取值空间。沿用 enrichTaskDisplay 的
     * 「procKey → 最新模型 → categoryId」链路，逐 procKey 查一次（同分类共用模型查询结果）。
     * 查不到分类的 procKey 不放入结果（调用方据此过滤掉无分类实例）。
     *
     * @param procKeys 流程业务键集合
     * @return procKey → 分类ID字符串
     */
    public Map<String, String> batchCategoryIdsByProcKey(Set<String> procKeys) {
        Map<String, String> result = new LinkedHashMap<>(procKeys.size());
        for (String procKey : procKeys) {
            if (isBlank(procKey)) {
                continue;
            }
            workflowModelRepository.findLatestByModelKey(procKey)
                    .map(WorkflowModel::getCategoryId)
                    .ifPresent(categoryId -> result.putIfAbsent(procKey, String.valueOf(categoryId)));
        }
        return result;
    }

    /** 空串/空白判断（本类多处使用，统一走这里避免各处重复写 isBlank 组合条件） */
    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
