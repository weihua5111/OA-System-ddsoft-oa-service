package org.flowengine.okr.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.okr.domain.common.PageResult;
import org.flowengine.okr.domain.entity.FeOkrCycle;
import org.flowengine.okr.domain.entity.FeOkrKeyResult;
import org.flowengine.okr.domain.entity.FeOkrObjective;
import org.flowengine.okr.domain.enums.ChangeActionEnum;
import org.flowengine.okr.domain.enums.CycleStatusEnum;
import org.flowengine.okr.domain.enums.ObjectiveStatusEnum;
import org.flowengine.okr.domain.enums.OkrDataScopeEnum;
import org.flowengine.okr.domain.repository.FeOkrCycleRepository;
import org.flowengine.okr.domain.repository.FeOkrKeyResultRepository;
import org.flowengine.okr.domain.repository.FeOkrObjectiveCollaboratorRepository;
import org.flowengine.okr.domain.repository.FeOkrObjectiveReplyRepository;
import org.flowengine.okr.domain.repository.FeOkrObjectiveRepository;
import org.flowengine.okr.domain.service.ProgressCalculator;
import org.flowengine.okr.application.support.OkrChangeRecorder;
import org.flowengine.okr.application.support.OkrDataScopeApplier;
import org.flowengine.okr.application.support.OkrDataScopeResolver;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * 目标应用服务（方案 §4 M2，8 项：对齐树、权重校验、唯一 owner、数量建议、放弃必填原因）。
 *
 * <p>20261010-chenweihua：只注入 Repository 端口（规范 §5.4）。
 * 目标进度不单独落库维护，而是<b>由下属 KR 的进度推算后回显</b>——
 * 落库就得在每次打卡、每次增删 KR 时同步，漏一处就出现「O 的进度与 KR 对不上」的幽灵数据。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ObjectiveApplicationService {

    private final FeOkrObjectiveRepository objectiveRepository;
    private final FeOkrKeyResultRepository keyResultRepository;
    private final FeOkrCycleRepository cycleRepository;
    /**
     * 20261107-chenweihua：协作人与回复都挂在目标上，但都不属于目标表本身，
     * 因此在应用层组合维护（目标删除时级联软删），不把两张关联表塞进目标仓储。
     */
    private final FeOkrObjectiveCollaboratorRepository collaboratorRepository;
    private final FeOkrObjectiveReplyRepository replyRepository;
    private final OkrDataScopeResolver dataScopeResolver;
    private final OkrChangeRecorder changeRecorder;

    /** 单级权重合计上限 */
    private static final BigDecimal MAX_WEIGHT = new BigDecimal("100");
    /** 单个 O 建议的 KR 数下限 */
    private static final int KR_COUNT_MIN = 3;
    /** 单个 O 建议的 KR 数上限；超过则提示而非阻断 */
    private static final int KR_COUNT_MAX = 5;

    /**
     * 创建目标。
     *
     * @param objective 目标实体
     * @return 新目标主键
     */
    @Transactional(rollbackFor = Exception.class)
    public Long create(FeOkrObjective objective) {
        if (objective == null) {
            throw new ServiceException("目标信息不能为空");
        }
        if (StringUtils.isBlank(objective.getTitle())) {
            throw new ServiceException("目标标题不能为空");
        }
        // 唯一负责人：NOT NULL。多人共责等于无人负责，方案 §4 M2 明确定稿
        if (objective.getOwnerId() == null) {
            throw new ServiceException("目标负责人不能为空");
        }
        FeOkrCycle cycle = requireCycle(objective.getCycleId());
        assertCycleWritable(cycle);

        long parentId = objective.getParentId() == null ? 0L : objective.getParentId();
        objective.setParentId(parentId);
        // 层级：顶层 1，子级 = 父级 + 1。level 冗余落库供组织下钻免递归
        if (parentId == 0L) {
            objective.setLevel(1);
        } else {
            FeOkrObjective parent = objectiveRepository.selectById(parentId);
            if (parent == null) {
                throw new ServiceException("父目标不存在或已删除");
            }
            if (!parent.getCycleId().equals(objective.getCycleId())) {
                throw new ServiceException("父目标与当前目标不属于同一周期，不能建立对齐关系");
            }
            objective.setLevel(parent.getLevel() == null ? 2 : parent.getLevel() + 1);
        }
        validateWeight(objective.getCycleId(), parentId, objective.getWeight(), null);
        if (StringUtils.isBlank(objective.getStatus())) {
            objective.setStatus(ObjectiveStatusEnum.ACTIVE.getCode());
        }
        objective.setDelFlag("0");
        if (objective.getProgress() == null) {
            objective.setProgress(0);
        }
        Long id = objectiveRepository.insert(objective);
        // 20261107-chenweihua：协作人是目标的附属关系，必须与目标在同一事务内落库；
        // null 视为「未传、不设置」，空数组由前端显式提交以清空。
        if (objective.getCollaboratorIds() != null) {
            collaboratorRepository.replace(id, objective.getCollaboratorIds());
        }
        changeRecorder.recordCreate(OkrChangeRecorder.TYPE_OBJECTIVE, id, objective.getCycleId(),
                objective, null);
        return id;
    }

    /**
     * 更新目标。
     * 20261010-chenweihua：放弃态是终态，不允许再改回进行中；归档周期整体只读。
     */
    @Transactional(rollbackFor = Exception.class)
    public void update(FeOkrObjective objective) {
        if (objective == null || objective.getId() == null) {
            throw new ServiceException("目标 id 不能为空");
        }
        FeOkrObjective exist = requireExists(objective.getId());
        assertCycleWritable(requireCycle(exist.getCycleId()));
        if (ObjectiveStatusEnum.ofCode(exist.getStatus()) == ObjectiveStatusEnum.ABANDONED) {
            throw new ServiceException("目标已放弃，不能再修改");
        }
        if (StringUtils.isBlank(objective.getTitle())) {
            throw new ServiceException("目标标题不能为空");
        }
        if (objective.getOwnerId() == null) {
            throw new ServiceException("目标负责人不能为空");
        }
        validateWeight(exist.getCycleId(), exist.getParentId(), objective.getWeight(), exist.getId());
        Map<String, Object> before = changeRecorder.trace(exist);
        exist.setTitle(objective.getTitle());
        exist.setDescription(objective.getDescription());
        exist.setOwnerId(objective.getOwnerId());
        exist.setDeptId(objective.getDeptId());
        exist.setWeight(objective.getWeight());
        exist.setObjectiveType(objective.getObjectiveType());
        exist.setProjectId(objective.getProjectId());
        exist.setProjectNo(objective.getProjectNo());
        exist.setIsPublic(objective.getIsPublic());
        // 20261107-chenweihua：null = 旧客户端没带该字段，保持既有附件不动；
        // 空串或 "[]" 才是用户把附件全部删掉的显式清空。
        if (objective.getAttachJson() != null) {
            exist.setAttachJson(objective.getAttachJson());
        }
        // 20261107-chenweihua：参与人/抄送人与附件同一覆盖语义——null 表示未传，
        // "[]" 表示用户清空名单；直接置 null 会把编辑标题这类无关操作顺手清空名单。
        if (objective.getParticipantJson() != null) {
            exist.setParticipantJson(objective.getParticipantJson());
        }
        if (objective.getCcJson() != null) {
            exist.setCcJson(objective.getCcJson());
        }
        exist.setSortOrder(objective.getSortOrder());
        objectiveRepository.update(exist);
        // 20261107-chenweihua：协作人全量覆盖（编辑弹框总是提交完整名单）；
        // null 表示旧客户端未带该字段，保持既有协作人不动，避免「改标题顺手清空协作人」。
        if (objective.getCollaboratorIds() != null) {
            collaboratorRepository.replace(exist.getId(), objective.getCollaboratorIds());
        }
        changeRecorder.recordFieldChanges(OkrChangeRecorder.TYPE_OBJECTIVE, exist.getId(),
                exist.getCycleId(), before, exist, null);
    }

    /**
     * 放弃目标（方案 §4 M2：放弃必填原因）。
     *
     * @param id     目标主键
     * @param reason 放弃原因，空白则拒绝
     */
    @Transactional(rollbackFor = Exception.class)
    public void abandon(Long id, String reason) {
        FeOkrObjective exist = requireExists(id);
        assertCycleWritable(requireCycle(exist.getCycleId()));
        if (StringUtils.isBlank(reason)) {
            throw new ServiceException("放弃目标必须填写原因");
        }
        String beforeStatus = exist.getStatus();
        exist.setStatus(ObjectiveStatusEnum.ABANDONED.getCode());
        exist.setAbandonReason(reason);
        objectiveRepository.update(exist);
        // 放弃是「不产生新行、也不会走 update()」的操作，M7 的手动补记端点原本就是为它开的；
        // 服务内自动留痕之后，前端不再需要补记，留痕也不会漏
        changeRecorder.record(OkrChangeRecorder.TYPE_OBJECTIVE, exist.getId(), exist.getCycleId(),
                ChangeActionEnum.ABANDON, "status",
                changeRecorder.json(beforeStatus), changeRecorder.json(exist.getStatus()), reason);
    }

    /**
     * 查目标详情，越权访问抛异常（方案 §4 M10 数据权限）。
     *
     * <p>20261010-chenweihua：<b>这里必须抛异常而不是返回 null</b>。
     * 返回 null 会让调用方把「无权看」当成「不存在」，继续往下走变成空指针，
     * 把一个权限问题伪装成数据问题——排查成本天差地别。
     * 实际可读性按「部门命中 或 本人负责」判定：OKR 里本人负责的目标
     * 即便跨了部门也应当能看（例如借调期间），反之亦然。
     */
    public FeOkrObjective detail(Long id) {
        FeOkrObjective exist = requireExists(id);
        OkrDataScopeApplier scope = dataScopeResolver.applierDefault();
        // 公开墙的目标对全公司可见，这是方案 §4 M10 明确要求的例外。
        // ⚠️ 这里的判定必须与 listByCycle 完全一致：若列表放行、详情拦截，
        // 用户会看到一条点进去就报错的目标，且报错理由是「无权」——比看不到更令人困惑。
        boolean readable = isPublic(exist)
                || scope.allowsDept(exist.getDeptId())
                || scope.allowsOwner(exist.getOwnerId())
                // 20261107-chenweihua：协作人是第四类可见对象——只读参与，不承担 owner 责任
                || (scope.userId() != null && collaboratorRepository.exists(exist.getId(), scope.userId()));
        if (!readable) {
            throw new ServiceException("无权访问该目标：超出你的数据可见范围");
        }
        // 协作人名单随详情一次返回，前端直接展示，不必再打第二个接口
        exist.setCollaboratorIds(collaboratorRepository.selectUserIdsByObjectiveId(exist.getId()));
        return exist;
    }

    /**
     * 查对齐树（某周期全量目标，按父子装配）。
     * 20261010-chenweihua：一次取回整个周期再在内存装配，避免逐层查库的 N+1。
     *
     * <p>20261010-chenweihua（M10 接线）：取回后<b>在内存里按可见范围过滤</b>，
     * 而不是把范围下推到 SQL —— 对齐树必须保持父子完整，把子节点过滤掉会
     * 留下指向不可见父节点的悬空节点；先取全树再滤，可保证滤完的结构仍然是树。
     *
     * @param cycleId 周期主键
     * @return 可见的目标列表（平铺，含 parentId，由前端或上层装配树）
     */
    public List<FeOkrObjective> listByCycle(Long cycleId) {
        if (cycleId == null) {
            throw new ServiceException("周期 id 不能为空");
        }
        List<FeOkrObjective> all = objectiveRepository.selectByCycleId(cycleId);
        OkrDataScopeApplier scope = dataScopeResolver.applierDefault();
        // 20261107-chenweihua：可见性判定只认「当前用户是否在该目标的协作人名单里」，
        // 不能用「该目标有没有协作人」——后者会让所有带协作人的目标对全公司可见。
        // 展示用的协作人名单另用一次批量查询回填，避免逐条查询的 N+1。
        Set<Long> myCollaboratorObjectiveIds = new HashSet<>(
                scope.userId() == null ? List.of() : collaboratorRepository.selectObjectiveIdsByUserId(scope.userId()));
        Map<Long, List<Long>> collaboratorMap = collaboratorRepository.selectUserIdsByObjectiveIds(
                all.stream().map(FeOkrObjective::getId).toList());
        // 公开墙上的目标（is_public='1'）对全公司可见，这是方案 §4 M10 明确要求的例外，
        // 因此不能简单按部门一刀切——否则公开墙就永远看不到别的部门的目标
        return all.stream()
                .filter(o -> isPublic(o) || scope.allowsDept(o.getDeptId()) || scope.allowsOwner(o.getOwnerId())
                        || myCollaboratorObjectiveIds.contains(o.getId()))
                .peek(o -> o.setCollaboratorIds(collaboratorMap.getOrDefault(o.getId(), List.of())))
                .toList();
    }

    /**
     * 分页查目标（按当前登录人的数据范围收窄）。
     *
     * <p>20261010-chenweihua（M10 接线）：<b>三处同时下手，缺一不可</b>——
     * <ol>
     *   <li>未登录 / 账号无部门时直接返回空页，不能把空集合丢给 SQL；
     *       空 {@code IN ()} 会被 MyBatis-Plus 忽略，等于取消过滤、全公司可见；</li>
     *   <li>调用方指定的 deptId 与可见部门取交集，超范围的部分被剔除；</li>
     *   <li>调用方没指定 deptId 时用可见部门<b>全量收窄</b>——
     *       「不传 = 看我能看的全部」，不是「不传 = 看全部」。</li>
     * </ol>
     */
    public PageResult<FeOkrObjective> page(int pageNum, int pageSize, Long cycleId, Long ownerId,
                                            Long deptId, String status, String keyword) {
        OkrDataScopeApplier scope = dataScopeResolver.applierDefault();
        if (scope.deniesAll()) {
            // 明确「查不到」而不是「不过滤」——这两者在 SQL 层只差一个 if，风险却相反
            return PageResult.empty(pageNum, pageSize);
        }
        // 20261107-chenweihua：SELF 档位不再把 ownerId 强制成当前用户后直接下推 SQL，
        // 否则「我协作的目标」会被 owner_id 条件整条排除。改为传 scopeUserId，
        // 由仓储构造 (owner_id = 我 OR id IN 我的协作目标) 的嵌套 OR 组。
        Long scopeUserId = null;
        List<Long> myCollaboratorObjectiveIds = List.of();
        if (scope.scope() == OkrDataScopeEnum.SELF && scope.userId() != null) {
            scopeUserId = scope.userId();
            ownerId = null;
            myCollaboratorObjectiveIds = collaboratorRepository.selectObjectiveIdsByUserId(scope.userId());
        }
        // DEPT 档位：收窄部门。调用方没指定时用「我可见的全部部门」，
        // 这与「不传就不限」是两回事——后者会把跨部门数据一并返回
        Long effectiveDeptId = deptId;
        if (scope.scope() == OkrDataScopeEnum.DEPT) {
            if (deptId == null) {
                // 不传部门时无法用单个 deptId 表达「多个可见部门」，
                // 退化为按可见部门白名单在内存里过滤（见 listByCycle 同口径）
                List<Long> collaboratorIds = scope.userId() == null
                        ? List.of()
                        : collaboratorRepository.selectObjectiveIdsByUserId(scope.userId());
                return narrowPageByDepts(pageNum, pageSize, cycleId, ownerId, status, keyword, scope, collaboratorIds);
            }
            if (!scope.deptIds().contains(deptId)) {
                return PageResult.empty(pageNum, pageSize);
            }
        }
        PageResult<FeOkrObjective> result = objectiveRepository.selectPage(pageNum, pageSize, cycleId, ownerId,
                effectiveDeptId, status, keyword, scopeUserId, myCollaboratorObjectiveIds);
        fillCollaborators(result.getRows());
        return result;
    }

    /**
     * 批量回填协作人名单（仅内存字段），列表渲染不再逐条查询。
     * 20261107-chenweihua：分页 rows 通常几十条，一次 IN 查询即可。
     */
    private void fillCollaborators(List<FeOkrObjective> rows) {
        if (rows == null || rows.isEmpty()) {
            return;
        }
        Map<Long, List<Long>> map = collaboratorRepository.selectUserIdsByObjectiveIds(
                rows.stream().map(FeOkrObjective::getId).toList());
        for (FeOkrObjective row : rows) {
            row.setCollaboratorIds(map.getOrDefault(row.getId(), List.of()));
        }
    }

    /**
     * 按可见部门白名单在内存里分页。
     *
     * <p>20261010-chenweihua：只在「DEPT 档位且调用方没指定单个部门」时走这条路。
     * 为什么不下推成 SQL 的 {@code IN (多个部门)}：分页总数（total）必须与过滤后的
     * 结果集一致，而 selectPage 的 total 是按未过滤条件算的，两者会对不上，
     * 前端会看到「共 50 条但只有 3 行」。宁可多取一次内存分页，也不要一个自相矛盾的分页条。
     */
    private PageResult<FeOkrObjective> narrowPageByDepts(int pageNum, int pageSize, Long cycleId,
                                                          Long ownerId, String status, String keyword,
                                                          OkrDataScopeApplier scope,
                                                          Collection<Long> myCollaboratorObjectiveIds) {
        List<FeOkrObjective> visible = pageAllForScope(cycleId, ownerId, status, keyword).stream()
                // 20261107-chenweihua：协作人与「可见部门」是并列关系，任一命中即可见
                .filter(o -> scope.allowsDept(o.getDeptId()) || myCollaboratorObjectiveIds.contains(o.getId()))
                .toList();
        PageResult<FeOkrObjective> result = slice(visible, pageNum, pageSize);
        fillCollaborators(result.getRows());
        return result;
    }

    /** 取某周期内符合非部门条件的全部目标（供内存分页使用） */
    private List<FeOkrObjective> pageAllForScope(Long cycleId, Long ownerId, String status, String keyword) {
        if (cycleId == null) {
            return List.of();
        }
        return objectiveRepository.selectByCycleId(cycleId).stream()
                .filter(o -> ownerId == null || ownerId.equals(o.getOwnerId()))
                .filter(o -> org.flowengine.common.core.utils.StringUtils.isBlank(status)
                        || status.equals(o.getStatus()))
                .filter(o -> org.flowengine.common.core.utils.StringUtils.isBlank(keyword)
                        || (o.getTitle() != null && o.getTitle().contains(keyword)))
                .toList();
    }

    /** 内存分页（页码从 1 开始，越界返回空） */
    private <T> PageResult<T> slice(List<T> rows, int pageNum, int pageSize) {
        int page = Math.max(1, pageNum);
        int size = pageSize <= 0 ? 10 : pageSize;
        int from = (page - 1) * size;
        if (from >= rows.size()) {
            return PageResult.of(List.of(), rows.size(), page, size);
        }
        int to = Math.min(rows.size(), from + size);
        return PageResult.of(rows.subList(from, to), rows.size(), page, size);
    }

    /** 公开墙标记 */
    private boolean isPublic(FeOkrObjective o) {
        return "1".equals(o.getIsPublic());
    }

    /** 逻辑删除 */
    @Transactional(rollbackFor = Exception.class)
    public void remove(Long id) {
        FeOkrObjective exist = requireExists(id);
        assertCycleWritable(requireCycle(exist.getCycleId()));
        List<FeOkrKeyResult> children = keyResultRepository.selectByObjectiveId(id);
        if (!children.isEmpty()) {
            throw new ServiceException("该目标下还有 " + children.size() + " 条关键结果，请先处理后再删除");
        }
        objectiveRepository.deleteById(id);
        // 20261107-chenweihua：目标删除时级联软删两张附属表，避免留下指向已删目标的孤儿协作人/回复
        collaboratorRepository.replace(id, List.of());
        replyRepository.deleteByObjectiveId(id);
        changeRecorder.recordDelete(OkrChangeRecorder.TYPE_OBJECTIVE, id, exist.getCycleId(), exist, null);
    }

    /**
     * 修改对齐（换父目标）。
     *
     * <p>20261106-chenweihua：对齐树的「解除对齐 / 改对齐」原先<b>没有任何落库入口</b>——
     * {@link #update} 逐字段覆盖时刻意没带 parentId（前端传了也不生效），
     * 于是页面上的「解除对齐」按钮点完只弹一句成功，树在下次刷新后原样回来。
     * 补这个入口而不是把 update 改成顺带写 parentId，理由有两条：
     * ①换父不是「改一个字段」，它要连带重算整棵子树的 level、按新同级校验权重、
     * 还要防成环，塞进 update 会把一条普通编辑路径变成半条结构变更路径；
     * ②结构变更应当是显式动作，留痕的 action 与字段名要能和「改了标题」区分开。
     *
     * <p>四条硬规则，缺一条就会留下后端自己都不认的树：
     * <ol>
     *   <li><b>同周期</b>：跨周期对齐会让一条 KR 同时属于两个周期的汇总口径；</li>
     *   <li><b>不成环</b>：不能挂到自己或自己的下级下，否则下钻递归永不返回；</li>
     *   <li><b>子树 level 全部重算</b>：level 是冗余落库列（组织下钻靠它免递归），
     *       只改被移动节点的 parentId 而不动子树，下钻就会按旧层级漏掉整段分支；</li>
     *   <li><b>按新同级校验权重</b>：移入的兄弟组可能因此超过 100，
     *       不在这里拦住，加权汇总会系统性偏移，而且错误要到下次编辑才暴露。</li>
     * </ol>
     *
     * @param id       被移动的目标
     * @param parentId 新父目标；null 或 0 表示解除对齐（变顶层）
     */
    @Transactional(rollbackFor = Exception.class)
    public void updateParent(Long id, Long parentId) {
        FeOkrObjective exist = requireExists(id);
        assertCycleWritable(requireCycle(exist.getCycleId()));
        if (ObjectiveStatusEnum.ofCode(exist.getStatus()) == ObjectiveStatusEnum.ABANDONED) {
            throw new ServiceException("目标已放弃，不能再修改对齐");
        }
        long newParentId = parentId == null ? 0L : parentId;
        long oldParentId = exist.getParentId() == null ? 0L : exist.getParentId();
        if (newParentId == oldParentId) {
            // 幂等：对齐没变就不写库也不留痕，否则时间线会被一堆「从 5 改成 5」的空记录填满
            return;
        }

        int newLevel;
        if (newParentId == 0L) {
            newLevel = 1;
        } else {
            FeOkrObjective parent = objectiveRepository.selectById(newParentId);
            if (parent == null) {
                throw new ServiceException("父目标不存在或已删除");
            }
            if (!parent.getCycleId().equals(exist.getCycleId())) {
                throw new ServiceException("父目标与当前目标不属于同一周期，不能建立对齐关系");
            }
            assertNotDescendant(exist.getId(), newParentId);
            newLevel = parent.getLevel() == null ? 2 : parent.getLevel() + 1;
        }
        validateWeight(exist.getCycleId(), newParentId, exist.getWeight(), exist.getId());

        Map<String, Object> before = changeRecorder.trace(exist);
        exist.setParentId(newParentId);
        // 🔴 被移动节点自己的 level 也要一起改：level 是冗余落库列，
        // 只挪 parentId 不刷 level，树就出现「父在第 2 层、子也在第 2 层」的自欺结构
        exist.setLevel(newLevel);
        objectiveRepository.update(exist);
        changeRecorder.recordFieldChanges(OkrChangeRecorder.TYPE_OBJECTIVE, exist.getId(),
                exist.getCycleId(), before, exist, newParentId == 0L ? "解除对齐" : "修改对齐");

        // 子树层级跟着变：逐层下推，只更新 level 真的变了的行
        relayoutSubtree(exist.getId(), newLevel);
    }

    /**
     * 被移动节点的整棵子树重算 level。
     *
     * <p>20261106-chenweihua：用「当前层 + 直接子节点」的 BFS 而不是递归 CTE——
     * OKR 的对齐树实际深度不超过 4 层，而每层的直接子节点走 {@code selectByParentId}
     * 命中 (parent_id, del_flag) 索引，比一次性把整周期载入内存再装配更省。
     * 每个被改动的节点单独留痕：变更页要能回答「这条子目标为什么从第 3 层变成第 4 层」。
     */
    private void relayoutSubtree(Long parentId, int parentLevel) {
        List<FeOkrObjective> children = objectiveRepository.selectByParentId(parentId);
        for (FeOkrObjective child : children) {
            int childLevel = parentLevel + 1;
            if (Objects.equals(child.getLevel(), childLevel)) {
                // 层级没变（理论上只在数据本来就不自洽时出现），不写库也不留痕
                relayoutSubtree(child.getId(), childLevel);
                continue;
            }
            Map<String, Object> before = changeRecorder.trace(child);
            child.setLevel(childLevel);
            objectiveRepository.update(child);
            changeRecorder.recordFieldChanges(OkrChangeRecorder.TYPE_OBJECTIVE, child.getId(),
                    child.getCycleId(), before, child, "上级调整对齐，层级随之变化");
            relayoutSubtree(child.getId(), childLevel);
        }
    }

    /**
     * 断言 candidate 不是 target 的后代（含 target 自身），否则换父会成环。
     *
     * <p>20261106-chenweihua：判据取「candidate 的祖先链里有没有 target」，
     * 但沿祖先链往上要走 parent_id 的逐条查询且无法防住脏数据里已有的环，
     * 因此改为自 target 向下做一次带 visited 的 BFS：向下扫一遍既是后代集合，
     * 也天然对已存在的环免疫（visited 命中即停）。
     */
    private void assertNotDescendant(Long targetId, Long candidateParentId) {
        if (targetId.equals(candidateParentId)) {
            throw new ServiceException("不能把目标对齐到自己下面");
        }
        List<Long> frontier = new ArrayList<>();
        frontier.add(targetId);
        Set<Long> visited = new HashSet<>();
        visited.add(targetId);
        while (!frontier.isEmpty()) {
            List<Long> next = new ArrayList<>();
            for (Long node : frontier) {
                for (FeOkrObjective child : objectiveRepository.selectByParentId(node)) {
                    if (!visited.add(child.getId())) {
                        continue;
                    }
                    if (child.getId().equals(candidateParentId)) {
                        throw new ServiceException("不能把目标对齐到自己的下级，会形成环");
                    }
                    next.add(child.getId());
                }
            }
            frontier = next;
        }
    }

    /**
     * 数量建议（方案 §4 M2：数量建议，软约束）。
     * 20261010-chenweihua：返回 Optional 而非抛异常——建议是提示不是门禁，
     * 抛异常会让用户无法保存一个「不合理但确实需要」的目标。
     *
     * @param cycleId 周期
     * @param ownerId 负责人
     * @return 建议文案，无建议时为空
     */
    public Optional<String> countAdvice(Long cycleId, Long ownerId) {
        long count = objectiveRepository.countByCycleAndOwner(cycleId, ownerId);
        if (count > KR_COUNT_MAX) {
            return Optional.of("该周期下目标已有 " + count + " 个，建议控制在 " + KR_COUNT_MIN + "-" + KR_COUNT_MAX + " 个以内");
        }
        return Optional.empty();
    }

    /** KR 数量建议（3-5 条） */
    public Optional<String> krCountAdvice(Long objectiveId) {
        long count = keyResultRepository.countByObjectiveId(objectiveId);
        if (count > KR_COUNT_MAX) {
            return Optional.of("该目标下关键结果已有 " + count + " 条，建议控制在 " + KR_COUNT_MIN + "-" + KR_COUNT_MAX + " 条以内");
        }
        return Optional.empty();
    }

    /**
     * 按下属 KR 推算目标进度（纯展示，不落库）。
     * 20261010-chenweihua：用 KR 权重加权平均。KR 全部无有效三值时返回 0 而非抛错——
     * 新建目标还没填 KR 数值是最常见的状态，此时整个目标列表不该因此报错。
     *
     * @param objectiveId 目标主键
     * @return 0-100 进度
     */
    public int calcProgress(Long objectiveId) {
        return weightedProgress(keyResultRepository.selectByObjectiveId(objectiveId));
    }

    /**
     * 目标进度口径的<b>本体</b>：按 KR 权重加权求平均（20261110-chenweihua 从
     * {@link #calcProgress(Long)} 原样抽出，取数与算法分离，算法只留一份）。
     *
     * <p><b>为什么单独抽出这个方法</b>：「目标进度 = 其下 KR 按权重加权」这条口径同时被
     * 目标详情/列表（{@link #calcProgress(Long)}）与统计看板的「目标逐周进度曲线」
     * （{@code StatApplicationService#objectiveWeeklyTrend}）使用。各写一份的话，任何一次
     * 口径调整（比如「权重缺失改为忽略该条」）只会改到一处，症状是同一个目标在详情页显示
     * 62%、在趋势图最后一周显示 58%。使用者不会认为这是两个 bug，只会认为整个系统不算数。
     *
     * <p><b>形参语义刻意是「KR 列表」而不是「objectiveId」</b>：调用方自己决定列表里每条 KR
     * 的 currentValue 表示什么——今天的读数，还是「截至第 N 周」的读数。本方法不查库、
     * 不判数据权限，因此趋势曲线可以在同一份列表上逐周推进读数，不会每周多打一次查询。
     *
     * <p>边界沿用既有口径，不做任何新增规则：权重缺失（null）按 0 计入；权重合计为 0
     * 退化为等权平均（目标是「配置不全也能看到一个数」，而不是拒绝计算）；
     * 单条 KR 缺三值由 {@link ProgressCalculator#calcPercent} 折算为 0，永不抛异常。
     *
     * @param krs 参与加权的关键结果（可见性过滤由调用方负责）
     * @return 0-100 的整数进度；列表为空返回 0
     */
    public static int weightedProgress(List<FeOkrKeyResult> krs) {
        if (krs.isEmpty()) {
            return 0;
        }
        BigDecimal weightedSum = BigDecimal.ZERO;
        BigDecimal weightSum = BigDecimal.ZERO;
        for (FeOkrKeyResult kr : krs) {
            int p = ProgressCalculator.calcPercent(kr.getStartValue(), kr.getTargetValue(),
                    kr.getCurrentValue(), org.flowengine.okr.domain.enums.KrDirectionEnum.ofCode(kr.getDirection()));
            BigDecimal weight = kr.getWeight() == null ? BigDecimal.ZERO : kr.getWeight();
            weightedSum = weightedSum.add(BigDecimal.valueOf(p).multiply(weight));
            weightSum = weightSum.add(weight);
        }
        if (weightSum.compareTo(BigDecimal.ZERO) == 0) {
            // 权重全 0：退化为等权平均，不用直接除零
            int sum = krs.stream().mapToInt(kr -> ProgressCalculator.calcPercent(kr.getStartValue(),
                    kr.getTargetValue(), kr.getCurrentValue(),
                    org.flowengine.okr.domain.enums.KrDirectionEnum.ofCode(kr.getDirection()))).sum();
            return sum / krs.size();
        }
        return weightedSum.divide(weightSum, 0, java.math.RoundingMode.HALF_UP).intValue();
    }

    /**
     * 校验同级权重合计不超过 100。
     * 20261010-chenweihua：不校验则权重形同虚设——各目标权重随意填时，
     * 加权汇总会系统性偏移，且偏差随目标数增长而放大。
     *
     * @param cycleId  周期
     * @param parentId 父目标（同级 = 同周期同父）
     * @param weight   本次权重
     * @param selfId   当前目标 id（更新时排除自身），新建传 null
     */
    private void validateWeight(Long cycleId, Long parentId, BigDecimal weight, Long selfId) {
        BigDecimal current = weight == null ? BigDecimal.ZERO : weight;
        if (current.compareTo(BigDecimal.ZERO) < 0) {
            throw new ServiceException("权重不能为负数");
        }
        if (current.compareTo(MAX_WEIGHT) > 0) {
            throw new ServiceException("单个目标权重不能超过 " + MAX_WEIGHT.toPlainString());
        }
        List<FeOkrObjective> siblings = new ArrayList<>(objectiveRepository.selectByCycleId(cycleId));
        BigDecimal sum = current;
        for (FeOkrObjective s : siblings) {
            if (selfId != null && s.getId().equals(selfId)) {
                continue;
            }
            if (!java.util.Objects.equals(s.getParentId(), parentId)) {
                continue;
            }
            sum = sum.add(s.getWeight() == null ? BigDecimal.ZERO : s.getWeight());
        }
        if (sum.compareTo(MAX_WEIGHT) > 0) {
            throw new ServiceException("同级目标权重合计不能超过 " + MAX_WEIGHT.toPlainString()
                    + "，当前合计为 " + sum.stripTrailingZeros().toPlainString());
        }
    }

    private FeOkrCycle requireCycle(Long cycleId) {
        if (cycleId == null) {
            throw new ServiceException("周期 id 不能为空");
        }
        FeOkrCycle cycle = cycleRepository.selectById(cycleId);
        if (cycle == null) {
            throw new ServiceException("周期不存在或已删除");
        }
        return cycle;
    }

    /** 归档周期只读（方案 §4 M1） */
    private void assertCycleWritable(FeOkrCycle cycle) {
        if (CycleStatusEnum.ofCode(cycle.getStatus()) == CycleStatusEnum.ARCHIVED) {
            throw new ServiceException("周期已归档，归档后不可修改目标");
        }
    }

    private FeOkrObjective requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("目标 id 不能为空");
        }
        FeOkrObjective exist = objectiveRepository.selectById(id);
        if (exist == null) {
            throw new ServiceException("目标不存在或已删除");
        }
        return exist;
    }

    /** 供上层装配树用的父子分组（保留以便统计页复用） */
    public Map<Long, List<FeOkrObjective>> groupByParent(List<FeOkrObjective> objectives) {
        Map<Long, List<FeOkrObjective>> grouped = new HashMap<>();
        for (FeOkrObjective o : objectives) {
            grouped.computeIfAbsent(o.getParentId(), k -> new ArrayList<>()).add(o);
        }
        return grouped;
    }
}
