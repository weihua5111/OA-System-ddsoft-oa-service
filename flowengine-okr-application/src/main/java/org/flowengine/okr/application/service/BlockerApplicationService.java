package org.flowengine.okr.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.okr.domain.entity.FeOkrBlocker;
import org.flowengine.okr.domain.entity.FeOkrCycle;
import org.flowengine.okr.domain.entity.FeOkrKeyResult;
import org.flowengine.okr.domain.enums.BlockerStatusEnum;
import org.flowengine.okr.domain.enums.ChangeActionEnum;
import org.flowengine.okr.domain.enums.CycleStatusEnum;
import org.flowengine.okr.domain.repository.FeOkrBlockerRepository;
import org.flowengine.okr.domain.repository.FeOkrCycleRepository;
import org.flowengine.okr.domain.repository.FeOkrKeyResultRepository;
import org.flowengine.okr.application.support.OkrChangeRecorder;
import org.flowengine.okr.application.support.OkrDataScopeApplier;
import org.flowengine.okr.application.support.OkrDataScopeResolver;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

/**
 * 阻塞项应用服务（方案 §4 M5，7 项：登记、分级、升级、解决、关闭、三选一强制决策、风险看板）。
 *
 * <p>20261010-chenweihua：阻塞项与打卡是两种截然不同的信号——
 * 打卡是<b>周期性正面汇报</b>（每周重置），阻塞是<b>事件性负面信号</b>（跨周存在直到被了结）。
 * 把二者混在一张表会让「本周打卡几次」和「当前有几个未了结阻塞」两个语义打架，
 * 所以独立成 fe_okr_blocker。
 *
 * <p><b>为什么单独维护 escalated 列</b>：升级后可能被撤回，撤回时若靠 escalate_to 是否为空
 * 来推断「是否升级过」，这段历史就永久消失了。而「这个 KR 曾经升级过阻塞」正是复盘与
 * 复盘后追责时最该看到的信息，因此升级标记一旦置位就不再回落。
 *
 * <p><b>20261106-chenweihua（M7 自动留痕）</b>：阻塞的每个动作都留一行，且<b>按动作留痕而不是
 * 按字段留痕</b>（升级 / 撤回 / 解决 / 关闭用 {@code record} 单字段，编辑类才用逐字段 diff）。
 * 原因：一次升级会同时改 escalated / escalate_to / escalate_time 三列，逐字段 diff 会写成三行，
 * 而「谁把它推给了谁」是一件事；解决与关闭的 change_reason 直接取业务填写的说明，
 * 复盘时读到的就是当时的原话，而不是「status：open → resolved」这种没有信息量的描述。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class BlockerApplicationService {

    /** 合法严重程度。20261010-chenweihua：白名单式校验，不用 enum 是为了让前端能自由扩展文案 */
    private static final Set<String> SEVERITIES = Set.of("low", "medium", "high", "critical");

    private final FeOkrBlockerRepository blockerRepository;
    private final FeOkrKeyResultRepository keyResultRepository;
    private final FeOkrCycleRepository cycleRepository;
    private final OkrDataScopeResolver dataScopeResolver;
    private final OkrChangeRecorder changeRecorder;

    /**
     * 登记阻塞项。
     *
     * <p>20261010-chenweihua：objectiveId/cycleId 继承自 KR，不接受调用方传入——
     * 允许传入就等于允许把阻塞挂到别的目标下，风险看板会漏掉它真实的归属。
     */
    @Transactional(rollbackFor = Exception.class)
    public Long raise(FeOkrBlocker blocker) {
        if (blocker == null) {
            throw new ServiceException("阻塞项信息不能为空");
        }
        if (blocker.getKeyResultId() == null) {
            throw new ServiceException("阻塞项必须关联关键结果");
        }
        if (!StringUtils.hasText(blocker.getTitle())) {
            throw new ServiceException("阻塞项标题不能为空");
        }
        validateSeverity(blocker.getSeverity());

        FeOkrKeyResult kr = keyResultRepository.selectById(blocker.getKeyResultId());
        if (kr == null) {
            throw new ServiceException("关键结果不存在或已删除");
        }
        // 归档只读：阻塞挂到 KR 上，KR 挂到周期上，写之前一路问到周期状态
        assertCycleWritable(requireCycle(kr.getCycleId()));
        blocker.setObjectiveId(kr.getObjectiveId());
        blocker.setCycleId(kr.getCycleId());
        blocker.setOwnerId(blocker.getOwnerId() == null ? kr.getOwnerId() : blocker.getOwnerId());
        blocker.setDeptId(blocker.getDeptId() == null ? kr.getDeptId() : blocker.getDeptId());
        if (!StringUtils.hasText(blocker.getStatus())) {
            blocker.setStatus(BlockerStatusEnum.OPEN.getCode());
        }
        // escalated 初始必为 '0'：靠 null 判断「是否升级过」会让历史查询三态化
        if (!StringUtils.hasText(blocker.getEscalated())) {
            blocker.setEscalated("0");
        }
        if (!StringUtils.hasText(blocker.getSeverity())) {
            blocker.setSeverity("medium");
        }
        blocker.setDelFlag("0");
        Long id = blockerRepository.insert(blocker);
        changeRecorder.recordCreate(OkrChangeRecorder.TYPE_BLOCKER, id, blocker.getCycleId(), blocker, null);
        return id;
    }

    /**
     * 升级到上级（进入上级风险看板）。
     *
     * <p>20261010-chenweihua：已解决/已关闭的阻塞不允许升级——把一个已经了结的问题
     * 推给上级只会制造无效告警，且上级看到后无法处理（问题已经没了）。
     *
     * <p>20261106-chenweihua：补上归档只读守卫。本方法是五个写操作里唯一漏掉它的一个，
     * 结果是已归档季度的阻塞仍能被推给上级；同时留痕需要的周期 id 也从这里顺带取到，
     * 不必在写留痕时再查一次 KR。
     */
    @Transactional(rollbackFor = Exception.class)
    public void escalate(Long blockerId, Long escalateTo) {
        FeOkrBlocker blocker = requireExists(blockerId);
        if (escalateTo == null) {
            throw new ServiceException("升级对象不能为空");
        }
        FeOkrCycle cycle = requireCycleOfBlocker(blocker);
        assertCycleWritable(cycle);
        BlockerStatusEnum status = BlockerStatusEnum.ofCode(blocker.getStatus());
        if (status == BlockerStatusEnum.RESOLVED) {
            throw new ServiceException("阻塞项已解决，不能升级");
        }
        if (status == BlockerStatusEnum.CLOSED) {
            throw new ServiceException("阻塞项已关闭，不能升级");
        }
        Long beforeEscalateTo = blocker.getEscalateTo();
        blocker.setEscalated("1");
        blocker.setEscalateTo(escalateTo);
        blocker.setEscalateTime(LocalDateTime.now());
        blockerRepository.update(blocker);
        changeRecorder.record(OkrChangeRecorder.TYPE_BLOCKER, blocker.getId(), cycle.getId(),
                ChangeActionEnum.UPDATE, "escalateTo",
                changeRecorder.json(beforeEscalateTo), changeRecorder.json(escalateTo), "升级阻塞项至上级");
    }

    /**
     * 撤回升级。
     *
     * <p>20261010-chenweihua：只清 escalateTo 与 escalateTime，
     * <b>escalated 保持 '1'</b>——「曾经升级过」是事实，撤回的是升级动作而非历史。
     */
    @Transactional(rollbackFor = Exception.class)
    public void withdrawEscalation(Long blockerId) {
        FeOkrBlocker blocker = requireExists(blockerId);
        FeOkrCycle cycle = requireCycleOfBlocker(blocker);
        assertCycleWritable(cycle);
        Long beforeEscalateTo = blocker.getEscalateTo();
        blocker.setEscalateTo(null);
        blocker.setEscalateTime(null);
        blockerRepository.update(blocker);
        changeRecorder.record(OkrChangeRecorder.TYPE_BLOCKER, blocker.getId(), cycle.getId(),
                ChangeActionEnum.UPDATE, "escalateTo",
                changeRecorder.json(beforeEscalateTo), null, "撤回升级");
    }

    /**
     * 解决阻塞项。
     *
     * <p>20261010-chenweihua：解决说明必填。无说明的「已解决」在复盘阶段毫无价值——
     * 复盘要回答的是「当时是怎么解的」，一个光秃秃的 resolved 状态回答不了这个问题。
     */
    @Transactional(rollbackFor = Exception.class)
    public void resolve(Long blockerId, String resolveDesc) {
        FeOkrBlocker blocker = requireExists(blockerId);
        FeOkrCycle cycle = requireCycleOfBlocker(blocker);
        assertCycleWritable(cycle);
        if (!StringUtils.hasText(resolveDesc)) {
            throw new ServiceException("解决阻塞项必须填写解决说明");
        }
        if (BlockerStatusEnum.CLOSED.getCode().equals(blocker.getStatus())) {
            throw new ServiceException("阻塞项已关闭，不能再解决");
        }
        String beforeStatus = blocker.getStatus();
        blocker.setStatus(BlockerStatusEnum.RESOLVED.getCode());
        blocker.setResolveDesc(resolveDesc);
        blockerRepository.update(blocker);
        changeRecorder.record(OkrChangeRecorder.TYPE_BLOCKER, blocker.getId(), cycle.getId(),
                ChangeActionEnum.STATUS_CHANGE, "status",
                changeRecorder.json(beforeStatus), changeRecorder.json(blocker.getStatus()), resolveDesc);
    }

    /** 标记处理中。20261010-chenweihua：单独方法而非通用 setStatus，避免绕过状态语义校验 */
    @Transactional(rollbackFor = Exception.class)
    public void markResolving(Long blockerId) {
        FeOkrBlocker blocker = requireExists(blockerId);
        FeOkrCycle cycle = requireCycleOfBlocker(blocker);
        assertCycleWritable(cycle);
        if (!BlockerStatusEnum.OPEN.getCode().equals(blocker.getStatus())) {
            throw new ServiceException("只有未解决的阻塞项可以标记为处理中");
        }
        String beforeStatus = blocker.getStatus();
        blocker.setStatus(BlockerStatusEnum.RESOLVING.getCode());
        blockerRepository.update(blocker);
        changeRecorder.record(OkrChangeRecorder.TYPE_BLOCKER, blocker.getId(), cycle.getId(),
                ChangeActionEnum.STATUS_CHANGE, "status",
                changeRecorder.json(beforeStatus), changeRecorder.json(blocker.getStatus()),
                "标记为处理中");
    }

    /**
     * 关闭阻塞项（承认不解决了）。
     * 20261010-chenweihua：关闭也必须留原因——「不解决」在 OKR 复盘里是一个需要解释的决定，
     * 不能是一条无声的状态变更。
     */
    @Transactional(rollbackFor = Exception.class)
    public void close(Long blockerId, String reason) {
        FeOkrBlocker blocker = requireExists(blockerId);
        FeOkrCycle cycle = requireCycleOfBlocker(blocker);
        assertCycleWritable(cycle);
        if (!StringUtils.hasText(reason)) {
            throw new ServiceException("关闭阻塞项必须填写原因");
        }
        String beforeStatus = blocker.getStatus();
        blocker.setStatus(BlockerStatusEnum.CLOSED.getCode());
        blocker.setResolveDesc(reason);
        blockerRepository.update(blocker);
        changeRecorder.record(OkrChangeRecorder.TYPE_BLOCKER, blocker.getId(), cycle.getId(),
                ChangeActionEnum.STATUS_CHANGE, "status",
                changeRecorder.json(beforeStatus), changeRecorder.json(blocker.getStatus()), reason);
    }

    /** 查某 KR 的阻塞项 */
    public List<FeOkrBlocker> listByKeyResult(Long keyResultId) {
        if (keyResultId == null) {
            throw new ServiceException("关键结果 id 不能为空");
        }
        return blockerRepository.selectByKeyResultId(keyResultId);
    }

    /**
     * 逻辑删除阻塞项。
     * 20261010-chenweihua：误登记（填错 KR、重复登记）是常态，需要删除出口。
     * 但已了结的阻塞项不建议删——它是复盘材料，删掉会让「这个季度遇到什么问题」缺失。
     */
    @Transactional(rollbackFor = Exception.class)
    public void remove(Long blockerId) {
        FeOkrBlocker blocker = requireExists(blockerId);
        FeOkrCycle cycle = requireCycleOfBlocker(blocker);
        assertCycleWritable(cycle);
        blockerRepository.deleteById(blockerId);
        changeRecorder.recordDelete(OkrChangeRecorder.TYPE_BLOCKER, blockerId, cycle.getId(), blocker, null);
    }

    /**
     * 风险看板：查周期内未了结的阻塞项。
     * 20261010-chenweihua：只捞未了结的——已解决的挂在看板上会让风险面板永远不清零，
     * 使用者会逐渐无视整个面板。
     */
    public List<FeOkrBlocker> listOpen(Long cycleId, Long deptId) {
        if (cycleId == null) {
            throw new ServiceException("周期 id 不能为空");
        }
        OkrDataScopeApplier scope = dataScopeResolver.applierDefault();
        if (scope.deniesAll()) {
            return List.of();
        }
        // 指定了无权看的部门 → 拒绝，而不是忽略参数放大范围
        if (deptId != null && !scope.allowsDept(deptId)) {
            return List.of();
        }
        List<FeOkrBlocker> rows = blockerRepository.selectOpenByCycle(cycleId, deptId);
        // 20261010-chenweihua（M10 接线）：selectOpenByCycle 本身没有权限约束，
        // 只在 deptId 非空时才收窄。风险看板会把阻塞标题、影响描述这类
        // 敏感内容直接铺开，因此这里必须再按可见范围过滤一次。
        // 不用 narrowDeptIds 下推的原因：该仓库方法只接受单个 deptId，
        // 表达不了「多个可见部门」，只能在上层过滤。
        return rows.stream().filter(b -> scope.allowsDept(b.getDeptId())).toList();
    }

    /**
     * 取阻塞项所属周期。
     *
     * <p>20261010-chenweihua：<b>经 KR 反查而不是直接用 blocker.cycleId</b>。
     * blocker.cycle_id 是 raise() 时从 KR 复制下来的冗余列，历史数据或异常写入都可能为空；
     * KR 才是「这条阻塞属于哪个周期」的权威来源。用冗余列做守卫会有一个静默漏洞：
     * cycle_id 为空的行守卫直接放行，归档周期照样能被改。
     */
    private FeOkrCycle requireCycleOfBlocker(FeOkrBlocker blocker) {
        FeOkrKeyResult kr = keyResultRepository.selectById(blocker.getKeyResultId());
        if (kr == null) {
            throw new ServiceException("阻塞项关联的关键结果不存在或已删除");
        }
        return requireCycle(kr.getCycleId());
    }

    private FeOkrCycle requireCycle(Long cycleId) {
        if (cycleId == null) {
            throw new ServiceException("阻塞项所属周期不能为空");
        }
        FeOkrCycle cycle = cycleRepository.selectById(cycleId);
        if (cycle == null) {
            throw new ServiceException("阻塞项所属周期不存在或已删除");
        }
        return cycle;
    }

    /** 归档周期只读（方案 §4 M1）：归档季度内的执行轨迹不允许被重写 */
    private void assertCycleWritable(FeOkrCycle cycle) {
        if (CycleStatusEnum.ofCode(cycle.getStatus()) == CycleStatusEnum.ARCHIVED) {
            throw new ServiceException("周期已归档，归档后不可修改阻塞项");
        }
    }

    private FeOkrBlocker requireExists(Long blockerId) {
        if (blockerId == null) {
            throw new ServiceException("阻塞项 id 不能为空");
        }
        FeOkrBlocker blocker = blockerRepository.selectById(blockerId);
        if (blocker == null) {
            throw new ServiceException("阻塞项不存在或已删除");
        }
        return blocker;
    }

    private void validateSeverity(String severity) {
        if (!StringUtils.hasText(severity)) {
            return;
        }
        if (!SEVERITIES.contains(severity)) {
            throw new ServiceException("非法严重程度：" + severity);
        }
    }
}
