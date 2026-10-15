package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.workflow.util.BatchQueryUtil;
import org.flowengine.workflow.domain.gateway.SysUserProfileGateway;
import org.flowengine.workflow.domain.model.instance.InstCc;
import org.flowengine.workflow.domain.model.instance.InstInfo;
import org.flowengine.workflow.domain.model.instance.InstStepBrief;
import org.flowengine.workflow.domain.repository.InstCcRepository;
import org.flowengine.workflow.domain.repository.InstInfoRepository;
import org.flowengine.workflow.domain.repository.InstStepQueryRepository;
import org.flowengine.workflow.domain.repository.StepSignUserQueryRepository;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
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
 * @author chenweihua
 * @since JDK 25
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

    // ==================== 批量计数（/task/counts、/task/counts/formId） ====================

    /**
     * 批量统计五路任务数量（待办/已办/我的申请/抄送/我的抄送）。
     *
     * <p>返回的 key 即前端契约，含 10 个字段：
     * <ul>
     *   <li>tab 角标（精确 status=1）：todoCount / doneCount / myApplyCount / ccCount / myCcCount / allRunningCount</li>
     *   <li>历史口径（含挂起）：myApplyRunningCount / doneRunningCount / ccRunningCount / myCcRunningCount</li>
     * </ul>
     * 两套口径并存是历史原因（20260804 语义变更时保留了旧字段），不在本类统一。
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

        return Map.of(
                "todoCount", todoCount,
                "doneCount", doneCount,
                "myApplyCount", myApplyCount,
                "myApplyRunningCount", myApplyRunningCount,
                "doneRunningCount", doneRunningCount,
                "ccCount", ccCount,
                "myCcCount", myCcCount,
                "ccRunningCount", ccRunningCount,
                "myCcRunningCount", myCcRunningCount,
                "allRunningCount", allRunningCount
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

        // 11 对 key-value 超出 Map.of 的 10 对上限，用 ofEntries
        return Map.ofEntries(
                Map.entry("todoCount", todoRunning),
                Map.entry("doneCount", doneRunningCount),
                Map.entry("myApplyCount", myApplyRunningCount),
                Map.entry("myApplyRunningCount", myApplyRunningCount),
                Map.entry("doneRunningCount", doneRunningCount),
                Map.entry("ccCount", ccRunningCount),
                Map.entry("myCcCount", myCcRunningCount),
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
}
