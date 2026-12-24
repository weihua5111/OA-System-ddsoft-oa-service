package org.flowengine.okr.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.tenant.helper.TenantIsolationGuard;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.okr.domain.entity.FeOkrCycle;
import org.flowengine.okr.domain.entity.FeOkrKeyResult;
import org.flowengine.okr.domain.entity.FeOkrObjective;
import org.flowengine.okr.domain.enums.ChangeActionEnum;
import org.flowengine.okr.domain.enums.CycleStatusEnum;
import org.flowengine.okr.domain.enums.ObjectiveStatusEnum;
import org.flowengine.okr.domain.enums.ObjectiveVisibilityEnum;
import org.flowengine.okr.domain.enums.OkrDataScopeEnum;
import org.flowengine.okr.domain.repository.FeOkrCycleRepository;
import org.flowengine.okr.domain.repository.FeOkrKeyResultRepository;
import org.flowengine.okr.domain.repository.FeOkrObjectiveCollaboratorRepository;
import org.flowengine.okr.domain.repository.FeOkrObjectiveReplyRepository;
import org.flowengine.okr.domain.repository.FeOkrObjectiveRepository;
import org.flowengine.okr.domain.service.ProgressCalculator;
import org.flowengine.okr.application.support.OkrChangeRecorder;
import org.flowengine.okr.application.support.OkrPages;
import org.flowengine.okr.application.support.OkrDataScopeApplier;
import org.flowengine.okr.application.support.OkrDataScopeResolver;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * 目标应用服务（方案 §4 M2，8 项：对齐树、权重校验、唯一 owner、数量建议、放弃必填原因）。
 *
 * <p>：只注入 Repository 端口（规范 §5.4）。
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
     * 协作人与回复都挂在目标上，但都不属于目标表本身，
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
        // 身份校验归实体：创建与更新共用同一套不变量，不在两处各写一遍
        objective.requireIdentity();
        FeOkrCycle cycle = requireCycle(objective.getCycleId());
        assertCycleWritable(cycle);

        // 层级与同周期校验归实体；这里只负责把父目标查出来（需要仓储，不属实体职责）
        long parentId = objective.getParentId() == null ? 0L : objective.getParentId();
        FeOkrObjective parent = parentId == 0L ? null : objectiveRepository.selectById(parentId);
        objective.alignToParent(parent);
        validateWeight(objective.getCycleId(), parentId, objective.getWeight(), null);
        objective.initForCreate();
        // 8）：可见性档位。作者没选就是默认档 dept_sub，
        // 与既有「本部门及下级」的数据权限口径同形，新建目标的默认可见人群不因加这列而变。
        // 例外：旧客户端只传 is_public=1（加档位之前的「公开墙」开关），这里翻成 public_wall，
        // 否则反推会把 is_public 置 0，等于把这条目标从公开墙上摘下来——那是改坏既有功能。
        objective.applyVisibility(objective.getVisibility() != null
                ? ObjectiveVisibilityEnum.requireValid(objective.getVisibility())
                : objective.isPublicWall() ? ObjectiveVisibilityEnum.PUBLIC_WALL : ObjectiveVisibilityEnum.DEFAULT);
        Long id = objectiveRepository.insert(objective);
        // 协作人是目标的附属关系，必须与目标在同一事务内落库；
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
     * 放弃态是终态，不允许再改回进行中；归档周期整体只读。
     */
    @Transactional(rollbackFor = Exception.class)
    public void update(FeOkrObjective objective) {
        if (objective == null || objective.getId() == null) {
            throw new ServiceException("目标 id 不能为空");
        }
        FeOkrObjective exist = requireExists(objective.getId());
        assertCycleWritable(requireCycle(exist.getCycleId()));
        // 终态守卫与身份校验归实体，文案与判定口径与创建路径共用
        exist.requireMutable();
        objective.requireIdentity();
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
        // 8）：可见性与 is_public 一起按档位落，
        // null = 旧客户端没带档位字段，此时保持既有档位、is_public 沿用原来的逐字段覆盖语义。
        if (objective.getVisibility() != null) {
            ObjectiveVisibilityEnum requested = ObjectiveVisibilityEnum.requireValid(objective.getVisibility());
            // 档位表达的是「作者愿意共享到哪一层」，因此只有作者（负责人/创建人）或超管能改。
            // 只在档位真的变了时才校验：其余字段沿用 update 既有的权限口径，
            // 顺手把整条 update 收紧成「仅作者可编辑」会改坏别人正在用的协作编辑。
            if (!requested.getCode().equals(exist.getVisibility())
                    && !canEditVisibility(exist, dataScopeResolver.applierDefault())) {
                throw new ServiceException("只有目标的负责人或创建人可以修改可见性");
            }
            exist.applyVisibility(requested);
        } else {
            exist.setIsPublic(objective.getIsPublic());
        }
        // null = 旧客户端没带该字段，保持既有附件不动；
        // 空串或 "[]" 才是用户把附件全部删掉的显式清空。
        if (objective.getAttachJson() != null) {
            exist.setAttachJson(objective.getAttachJson());
        }
        // 参与人/抄送人与附件同一覆盖语义——null 表示未传，
        // "[]" 表示用户清空名单；直接置 null 会把编辑标题这类无关操作顺手清空名单。
        if (objective.getParticipantJson() != null) {
            exist.setParticipantJson(objective.getParticipantJson());
        }
        if (objective.getCcJson() != null) {
            exist.setCcJson(objective.getCcJson());
        }
        exist.setSortOrder(objective.getSortOrder());
        objectiveRepository.update(exist);
        // 协作人全量覆盖（编辑弹框总是提交完整名单）；
        // null 表示旧客户端未带该字段，保持既有协作人不动，避免「改标题顺手清空协作人」。
        if (objective.getCollaboratorIds() != null) {
            collaboratorRepository.replace(exist.getId(), objective.getCollaboratorIds());
        }
        changeRecorder.recordFieldChanges(OkrChangeRecorder.TYPE_OBJECTIVE, exist.getId(),
                exist.getCycleId(), before, exist, null);
    }

    /**
     * 修改目标可见性（需求 8：「后面也可以修改可见性」）。
     *
     * <p>：<b>为什么单独开一个端点，而不是让前端把整条目标再 update 一遍</b>——
     * 详情页上改档位是一个「只动这一项」的小动作。走整表 update 需要前端把标题、负责人、
     * 权重、附件、协作人全部原样回传，少传一个字段就被覆盖成空；而权限校验也会连带
     * 变成「能不能改标题」那一套。单端点只校验档位本身，改动面与回滚面都最小。
     *
     * <p><b>{@code specified} 档的名单不在这里改</b>：名单就是协作人，用既有的
     * 「编辑目标」弹框提交（update 已经按完整名单覆盖）。本方法只切档位。
     *
     * @param id         目标主键
     * @param visibility 目标档位码值，未知码直接拒绝（避免把界面上的拼写错误写成「未声明」）
     */
    @Transactional(rollbackFor = Exception.class)
    public void changeVisibility(Long id, String visibility) {
        FeOkrObjective exist = requireExists(id);
        assertCycleWritable(requireCycle(exist.getCycleId()));
        ObjectiveVisibilityEnum target = ObjectiveVisibilityEnum.requireValid(visibility);
        OkrDataScopeApplier scope = dataScopeResolver.applierDefault();
        if (!canEditVisibility(exist, scope)) {
            throw new ServiceException("只有目标的负责人或创建人可以修改可见性");
        }
        Map<String, Object> before = changeRecorder.trace(exist);
        exist.applyVisibility(target);
        objectiveRepository.update(exist);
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
        String beforeStatus = exist.getStatus();
        // 原因必填与「状态+原因一起落」归实体，避免出现已放弃但无原因的中间态
        exist.abandonWith(reason);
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
     * <p>：<b>这里必须抛异常而不是返回 null</b>。
     * 返回 null 会让调用方把「无权看」当成「不存在」，继续往下走变成空指针，
     * 把一个权限问题伪装成数据问题——排查成本天差地别。
     * 实际可读性按「部门命中 或 本人负责」判定：OKR 里本人负责的目标
     * 即便跨了部门也应当能看（例如借调期间），反之亦然。
     */
    public FeOkrObjective detail(Long id) {
        FeOkrObjective exist = requireExists(id);
        OkrDataScopeApplier scope = dataScopeResolver.applierDefault();
        // 公开墙的目标对全公司可见，这是方案 §4 M10 明确要求的例外。
        // 这里的判定必须与 listByCycle / page 完全一致：若列表放行、详情拦截，
        // 用户会看到一条点进去就报错的目标，且报错理由是「无权」——比看不到更令人困惑。
        // 8）：口径收进 readableBy，三条读路径共用同一个谓词。
        boolean collaborator = scope.userId() != null
                && collaboratorRepository.exists(exist.getId(), scope.userId());
        if (!readableBy(exist, scope, collaborator, new HashMap<>())) {
            throw new ServiceException("无权访问该目标：超出你的数据可见范围");
        }
        // 协作人名单随详情一次返回，前端直接展示，不必再打第二个接口
        exist.setCollaboratorIds(collaboratorRepository.selectUserIdsByObjectiveId(exist.getId()));
        return exist;
    }

    /**
     * 单个目标在当前登录人可见范围内吗——{@link #detail} 那道拦截的谓词版，只给布尔、不抛异常。
     *
     * <p>：计划层（{@code PlanApplicationService}）按 KR 反查「所属目标可不可见」
     * 时需要这个答案。六档可见性只应有一处实现，所以这里只是把已有的私有谓词 {@code readableBy}
     * 开一个只读入口，而不是在别的服务里再抄一份判定。
     *
     * <p>{@code subtreeCache} 传空表：单条目标最多一次部门子树递归，而这个入口只在
     * 计划的写路径（新建/编辑/删除）上被调用，不是列表热路径。
     */
    public boolean readable(FeOkrObjective objective, OkrDataScopeApplier scope) {
        if (objective == null) {
            return false;
        }
        boolean collaborator = scope.userId() != null
                && collaboratorRepository.exists(objective.getId(), scope.userId());
        return readableBy(objective, scope, collaborator, new HashMap<>());
    }

    /**
     * 批量版可读判定：返回入参目标中当前用户可读的那部分 id。
     *
     * <p> C5）：打卡列表/统计侧要复用六档可见性，但逐条走
     * {@link #readable} 会把「我是不是协作人」查 N 遍、部门子树递归也算 N 遍。
     * 这里把两次共享取数提出来（协作人名单一次 IN、部门子树一份缓存），判据本身
     * 仍是同一个 {@link #readableBy}，不存在两套口径漂移。
     *
     * @param objectives 已在手的目标集合（调用方自己批量取回，本方法不再查目标表）
     * @param scope      当前用户的数据范围
     * @return 可读的目标 id 集合；入参为空或范围拒绝一切时返回空集
     */
    public Set<Long> readableObjectiveIds(Collection<FeOkrObjective> objectives, OkrDataScopeApplier scope) {
        if (objectives == null || objectives.isEmpty() || scope.deniesAll()) {
            return Set.of();
        }
        // ALL 范围不需要协作人名单：readableBy 的第一条判据已放行，省掉一次查询
        Set<Long> myCollaboratorObjectiveIds = scope.unlimited() || scope.userId() == null
                ? Set.of()
                : new HashSet<>(collaboratorRepository.selectObjectiveIdsByUserId(scope.userId()));
        Map<Long, List<Long>> subtreeCache = new HashMap<>();
        Set<Long> readable = new HashSet<>();
        for (FeOkrObjective objective : objectives) {
            if (objective != null
                    && readableBy(objective, scope, myCollaboratorObjectiveIds.contains(objective.getId()), subtreeCache)) {
                readable.add(objective.getId());
            }
        }
        return readable;
    }

    /**
     * 查对齐树（某周期全量目标，按父子装配）。
     * 一次取回整个周期再在内存装配，避免逐层查库的 N+1。
     *
     * <p> 接线）：取回后<b>在内存里按可见范围过滤</b>，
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
        // 可见性判定只认「当前用户是否在该目标的协作人名单里」，
        // 不能用「该目标有没有协作人」——后者会让所有带协作人的目标对全公司可见。
        // 展示用的协作人名单另用一次批量查询回填，避免逐条查询的 N+1。
        Set<Long> myCollaboratorObjectiveIds = new HashSet<>(
                scope.userId() == null ? List.of() : collaboratorRepository.selectObjectiveIdsByUserId(scope.userId()));
        Map<Long, List<Long>> collaboratorMap = collaboratorRepository.selectUserIdsByObjectiveIds(
                all.stream().map(FeOkrObjective::getId).toList());
        // 公开墙上的目标（is_public='1'）对全公司可见，这是方案 §4 M10 明确要求的例外，
        // 因此不能简单按部门一刀切——否则公开墙就永远看不到别的部门的目标。
        // 8）：换成与 detail 同一个谓词，一个周期里
        // 按 distinct 归属部门缓存部门子树，避免逐行递归查库（同周期通常只有几个部门）。
        Map<Long, List<Long>> subtreeCache = new HashMap<>();
        return all.stream()
                .filter(o -> readableBy(o, scope, myCollaboratorObjectiveIds.contains(o.getId()), subtreeCache))
                .peek(o -> o.setCollaboratorIds(collaboratorMap.getOrDefault(o.getId(), List.of())))
                .toList();
    }

    /**
     * 分页查目标（按当前登录人的数据范围收窄）。
     *
     * <p> 接线）：<b>三处同时下手，缺一不可</b>——
     * <ol>
     *   <li>未登录 / 账号无部门时直接返回空页，不能把空集合丢给 SQL；
     *       空 {@code IN ()} 会被 MyBatis-Plus 忽略，等于取消过滤、全公司可见；</li>
     *   <li>调用方指定的 deptId 与可见部门取交集，超范围的部分被剔除；</li>
     *   <li>调用方没指定 deptId 时用可见部门<b>全量收窄</b>——
     *       「不传 = 看我能看的全部」，不是「不传 = 看全部」。</li>
     * </ol>
     *
     * <p> 8）：<b>可见性档位的判定放在内存里，与 detail / listByCycle
     * 共用 {@link #readableBy}，没有下推 SQL</b>。三条读路径口径一致是分页能不能信的前提；
     * 下推之后 total 由「部门条件」算、行数由「部门条件 ∪ 可见性条件」筛，
     * 前端会看到自相矛盾的分页条，而且列表放行、详情拦截是最糟的体验。
     * 代价是 DEPT 档位要一次取回整周期再筛——与 listByCycle 同量级，周期内目标数本就有限。
     */
    public PageResult<FeOkrObjective> page(int pageNum, int pageSize, Long cycleId, Long ownerId,
                                            Long deptId, String status, String keyword) {
        OkrDataScopeApplier scope = dataScopeResolver.applierDefault();
        if (scope.deniesAll()) {
            // 明确「查不到」而不是「不过滤」——这两者在 SQL 层只差一个 if，风险却相反
            return PageResult.empty(pageNum, pageSize);
        }
        // SELF 档位不再把 ownerId 强制成当前用户后直接下推 SQL，
        // 否则「我协作的目标」会被 owner_id 条件整条排除。改为传 scopeUserId，
        // 由仓储构造 (owner_id = 我 OR id IN 我的协作目标) 的嵌套 OR 组。
        Long scopeUserId = null;
        List<Long> myCollaboratorObjectiveIds = List.of();
        if (scope.scope() == OkrDataScopeEnum.SELF && scope.userId() != null) {
            scopeUserId = scope.userId();
            ownerId = null;
            myCollaboratorObjectiveIds = collaboratorRepository.selectObjectiveIdsByUserId(scope.userId());
        }
        if (scope.scope() == OkrDataScopeEnum.DEPT && cycleId != null) {
            // 8）：DEPT 档位且带了周期 → 一律走内存统一谓词。
            // 原先按「有没有传 deptId」分成 SQL 直查与内存过滤两条路，而这两条路的
            // 可见性口径不可能一致：SQL 直查那条既拦不住 private/specified 的收窄，
            // 也拿不到跨部门的共享放大，total 还会与行数对不上。
            // deptId 现在只是「在可见集合里再按一个部门筛」的普通条件，
            // 不再前置判断「这个部门我不管辖就直接空页」——指定成员/全公司可见的
            // 跨部门目标本来就该在选了那个部门时出现，它们对当前用户已经是被显式共享的。
            // 前端每个列表页都先解析当前周期再带 cycleId 取数（见 regressions/pages spec），
            // 所以这条路覆盖了普通账号的全部真实流量。
            List<Long> collaboratorIds = scope.userId() == null
                    ? List.of()
                    : collaboratorRepository.selectObjectiveIdsByUserId(scope.userId());
            return pageByReadability(pageNum, pageSize, cycleId, ownerId, deptId, status, keyword,
                    scope, collaboratorIds);
        }
        // 走到这里只剩两种情况：ALL 档位（超管，全量直查，可见性档位对它不构成限制），
        // 以及 SELF / 「DEPT 但未选周期」——这两条继续走 SQL 收窄（见 selectPage 注释）。
        PageResult<FeOkrObjective> result = objectiveRepository.selectPage(pageNum, pageSize, cycleId, ownerId,
                deptId, status, keyword, scopeUserId, myCollaboratorObjectiveIds);
        fillCollaborators(result.getRows());
        return result;
    }

    /**
     * 批量回填协作人名单（仅内存字段），列表渲染不再逐条查询。
     * 分页 rows 通常几十条，一次 IN 查询即可。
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
     * 按统一可读性谓词在内存里分页（DEPT 档位 + 带周期时的默认路径）。
     *
     * <p>：为什么不下推成 SQL 的 {@code IN (多个部门)}：分页总数（total）
     * 必须与过滤后的结果集一致，而 selectPage 的 total 是按未过滤条件算的，两者会对不上，
     * 前端会看到「共 50 条但只有 3 行」。宁可多取一次内存分页，也不要一个自相矛盾的分页条。
     *
     * <p> 8）：可见性同理，而且更要命——它是一条 OR 上去的叠加条件
     * （跨部门的共享）外加一条会盖掉部门放行的收窄条件，下推 SQL 就等于把 {@link #readableBy}
     * 复制一遍到 Wrapper 里，两份判定必然漂移。
     */
    private PageResult<FeOkrObjective> pageByReadability(int pageNum, int pageSize, Long cycleId,
                                                          Long ownerId, Long deptId, String status, String keyword,
                                                          OkrDataScopeApplier scope,
                                                          Collection<Long> myCollaboratorObjectiveIds) {
        Map<Long, List<Long>> subtreeCache = new HashMap<>();
        List<FeOkrObjective> visible = pageAllForScope(cycleId, ownerId, status, keyword).stream()
                // deptId 在这里是普通筛选条件（在已经可读的集合里再按部门筛），不是权限条件：
                // 权限判定全部交给 readableBy。把它当权限条件重复判一次，
                // 会让「指定成员可见 / 全公司可见」的跨部门目标在选了目标所属部门时反而消失。
                .filter(o -> deptId == null || deptId.equals(o.getDeptId()))
                .filter(o -> readableBy(o, scope, myCollaboratorObjectiveIds.contains(o.getId()), subtreeCache))
                .toList();
        PageResult<FeOkrObjective> result = OkrPages.slice(visible, pageNum, pageSize);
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

    /** 档位只能由作者（负责人或创建人）改，超管例外 */
    private boolean canEditVisibility(FeOkrObjective objective, OkrDataScopeApplier scope) {
        return scope.unlimited() || objective.isAuthor(scope.userId());
    }

    /**
     * 目标可读性<b>统一谓词</b>：M10 数据权限 ∪ 需求 8 可见性档位。
     *
     * <p>：<b>detail / listByCycle / page 三条读路径必须都走这里</b>。
     * 三条路径各写一遍条件是数据权限最常见的失效方式——改了一处忘两处时，
     * 表现为「列表里能看见、点进去报无权」，比看不见更让人困惑（既有注释也这么警告过）。
     *
     * <p><b>判定顺序（顺序本身就是结论，别调整）</b>：
     * <ol>
     *   <li><b>作者本人与超管恒可读</b>——放在最前面，且必须放在收窄档判定之前，
     *       否则「仅自己可见」会把创建人自己挡在外面，他连「把档位改宽」这个入口都没了；</li>
     *   <li><b>未声明档位（null / 未知码）走既有口径</b>，一条都不多放行、一条都不多屏蔽，
     *       存量数据与既有单测行为保持原样；</li>
     *   <li><b>收窄档</b>（private / specified）直接给出结论，不再叠加部门放行——
     *       作者说「只给这几个人看」，被部门关系绕过就等于这个选项不存在；</li>
     *   <li><b>叠加档</b>（dept / dept_sub / company / public_wall）是「既有口径 OR 本档受众」，
     *       不关掉管辖关系：上级部门经理看下属部门的目标本来就天经地义，
     *       不该被下属的一条设置屏蔽掉。</li>
     * </ol>
     *
     * @param collaborator   当前用户是否在该目标的协作人/可见成员名单里
     *                       （调用方按用户一次性取回集合，<b>不要逐行查库</b>）
     * @param subtreeCache   「部门 → 本部门及下级」的请求内缓存，key 用目标归属部门；
     *                       只有 dept_sub 档会用到它，一次请求内按 distinct 部门递归，勿逐行查库
     */
    private boolean readableBy(FeOkrObjective o, OkrDataScopeApplier scope, boolean collaborator,
                               Map<Long, List<Long>> subtreeCache) {
        if (o.isAuthor(scope.userId()) || scope.unlimited()) {
            return true;
        }
        ObjectiveVisibilityEnum visibility = ObjectiveVisibilityEnum.ofCode(o.getVisibility());
        if (visibility == null) {
            return baseReadable(o, scope, collaborator);
        }
        return switch (visibility) {
            case PRIVATE -> false;
            // 指定成员：名单就是协作人，命中即可读；部门、公开墙一律不再绕过它
            case SPECIFIED -> collaborator;
            case DEPT -> baseReadable(o, scope, collaborator) || sameDept(o, scope);
            case DEPT_SUB -> baseReadable(o, scope, collaborator)
                    || visibleToMyDeptBranch(o, scope, subtreeCache);
            // 全公司可见：任何登录用户可读。要求 userId 非空，是因为拿不到会话时
            // 「全公司」没有意义，与 OkrDataScopeResolver 全线 fail-closed 的取向一致
            case COMPANY, PUBLIC_WALL -> scope.userId() != null;
        };
    }

    /**
     * 既有口径（需求 8 之前的判定，一字不动地保留）：
     * 公开墙 OR 部门命中数据权限 OR 负责人命中 OR 协作人命中。
     */
    private boolean baseReadable(FeOkrObjective o, OkrDataScopeApplier scope, boolean collaborator) {
        return o.isPublicWall()
                || scope.allowsDept(o.getDeptId())
                || scope.allowsOwner(o.getOwnerId())
                || collaborator;
    }

    /** dept 档：我是不是目标所在部门的人（按「点」判，不是按子树判） */
    private boolean sameDept(FeOkrObjective o, OkrDataScopeApplier scope) {
        Long loginDeptId = scope.loginDeptId();
        return loginDeptId != null && loginDeptId.equals(o.getDeptId());
    }

    /**
     * dept_sub 档：我的部门在不在目标所属部门的子树里
     * （等价于「目标所在部门及其下级」这个受众集合包含我）。
     */
    private boolean visibleToMyDeptBranch(FeOkrObjective o, OkrDataScopeApplier scope,
                                          Map<Long, List<Long>> subtreeCache) {
        Long loginDeptId = scope.loginDeptId();
        Long rowDeptId = o.getDeptId();
        if (loginDeptId == null || rowDeptId == null) {
            return false;
        }
        // 按 distinct 归属部门缓存子树：一个周期里通常只有几个部门，逐行递归查库就是 N+1
        return subtreeCache.computeIfAbsent(rowDeptId, dataScopeResolver::resolveDeptSubtree)
                .contains(loginDeptId);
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
        // 目标删除时级联软删两张附属表，避免留下指向已删目标的孤儿协作人/回复
        collaboratorRepository.replace(id, List.of());
        replyRepository.deleteByObjectiveId(id);
        changeRecorder.recordDelete(OkrChangeRecorder.TYPE_OBJECTIVE, id, exist.getCycleId(), exist, null);
    }

    /**
     * AI 能力入口（OKR 域 G3）：新建目标（等价 okr.objective.create 直写语义）。
     *
     * <p>身份与归属全部走显式入参（tenantId / userId / deptId），不依赖登录态：
     * 以当前员工作为目标唯一负责人与创建人，落草稿态顶层目标（parent_id=0、level=1）。
     * <p>周期：未传则按原直写 SQL 同口径取「进行中」周期（is_current='1' 优先，其次开始日期最新）；
     * 显式传入则必须是存在且未删除的周期。
     * <p>相对原直写的收紧（按领域不变式走，不放宽领域门禁）：
     * <ul>
     *   <li>归档周期拒绝新建（原直写传了 cycleId 时不校验周期状态）；</li>
     *   <li>同级（同周期同父=顶层）权重合计不得超过 100（原直写只限制单条 0-100）；</li>
     *   <li>weight 超出 0-100 直接拒绝（原直写静默钳到边界）。</li>
     * </ul>
     * <p>落库列：原直写未写 visibility，由列默认值 'dept_sub' 兜底；这里显式取默认档
     * {@link ObjectiveVisibilityEnum#DEFAULT}，is_public 随之反推为 '0'，落库结果一致。
     */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> createFromCapability(String tenantId, Long userId, Long deptId,
                                                    Long cycleId, String title, String description,
                                                    BigDecimal weight) {
        TenantIsolationGuard.requireTenantForRequest(tenantId, "ObjectiveApplicationService.create");
        if (userId == null) {
            throw new ServiceException("未登录或登录已过期");
        }
        String normalizedTitle = normalizeCapabilityText(title, "title", 500);
        if (normalizedTitle == null) {
            throw new ServiceException("目标标题不能为空");
        }
        String normalizedDescription = normalizeCapabilityText(description, "description", 5000);
        BigDecimal normalizedWeight = weight == null ? BigDecimal.ZERO : weight;
        if (normalizedWeight.compareTo(BigDecimal.ZERO) < 0 || normalizedWeight.compareTo(MAX_WEIGHT) > 0) {
            throw new ServiceException("weight 必须在 0-100 之间");
        }
        Long resolvedCycleId = resolveCycleIdForCapability(cycleId);

        FeOkrObjective objective = new FeOkrObjective();
        objective.setCycleId(resolvedCycleId);
        objective.setParentId(0L);
        objective.setTitle(normalizedTitle);
        objective.setDescription(normalizedDescription);
        objective.setOwnerId(userId);
        objective.setDeptId(deptId);
        objective.setWeight(normalizedWeight);
        // 原直写显式落 draft / committed / 顶层 / 不公开；
        // initForCreate 只补空值，故状态在这里显式给定（否则会被补成 active）
        objective.setStatus(ObjectiveStatusEnum.DRAFT.getCode());
        objective.setObjectiveType("committed");
        objective.setSortOrder(0);
        objective.setVisibility(ObjectiveVisibilityEnum.DEFAULT.getCode());
        // 能力路径可能无登录态，且 MyBatis-Plus 对 PO 无自动填充：租户、创建人、创建时间显式落库
        objective.setTenantId(tenantId);
        objective.setCreateBy(userId);
        objective.setCreateTime(LocalDateTime.now());
        Long id = create(objective);
        // 领域新建不生成 objective_no（界面可后补），这里按原直写口径回填 "O"+id
        if (StringUtils.isBlank(objective.getObjectiveNo())) {
            objective.setObjectiveNo("O" + id);
            objectiveRepository.update(objective);
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("objectiveId", String.valueOf(id));
        out.put("cycleId", String.valueOf(resolvedCycleId));
        out.put("title", normalizedTitle);
        out.put("created", true);
        return out;
    }

    /**
     * AI 能力入口（OKR 域 G3）：更新目标基本信息（等价 okr.update 直写语义）。
     *
     * <p>仅目标负责人/创建人可改；title/description/status 为空表示不改，progress 为 null 表示不改。
     * <p>相对原直写的收紧（已在 ADR-002 领域侧差异登记）：
     * 归档周期拒绝修改；已放弃目标拒绝修改；status 只接受 draft/active/completed，
     * abandoned 必须走 {@link #abandon(Long, String)} 并填写原因。
     */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> updateFromCapability(String tenantId, Long userId, Long id,
                                                    String title, String description,
                                                    String status, Integer progress) {
        TenantIsolationGuard.requireTenantForRequest(tenantId, "ObjectiveApplicationService.update");
        if (userId == null) {
            throw new ServiceException("未登录或登录已过期");
        }
        FeOkrObjective exist = requireExists(id);
        if (!exist.isAuthor(userId)) {
            throw new ServiceException("目标不存在或仅负责人可更新: id=" + id);
        }
        assertCycleWritable(requireCycle(exist.getCycleId()));
        exist.requireMutable();
        String newTitle = normalizeCapabilityText(title, "title", 300);
        String newDescription = normalizeCapabilityText(description, "description", 5000);
        String newStatus = validateCapabilityStatus(status);
        if (progress != null && (progress < 0 || progress > 100)) {
            throw new ServiceException("progress 必须在 0-100 之间");
        }
        Map<String, Object> before = changeRecorder.trace(exist);
        if (newTitle != null) {
            exist.setTitle(newTitle);
        }
        if (newDescription != null) {
            exist.setDescription(newDescription);
        }
        if (newStatus != null) {
            exist.setStatus(newStatus);
        }
        if (progress != null) {
            exist.setProgress(progress);
        }
        exist.setUpdateBy(userId);
        objectiveRepository.update(exist);
        changeRecorder.recordFieldChanges(OkrChangeRecorder.TYPE_OBJECTIVE, exist.getId(),
                exist.getCycleId(), before, exist, null);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("objectiveId", String.valueOf(exist.getId()));
        out.put("updated", true);
        return out;
    }

    /**
     * AI 能力入口（OKR 域 G3）：删除目标（等价 okr.delete 直写语义）。
     *
     * <p>仅目标负责人/创建人可删；复用 {@link #remove(Long)} 的级联软删协作人/回复与留痕。
     * <p>相对原直写的收紧：目标下仍有 KR 时拒绝删除（原直写会留下孤儿 KR）。
     */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> deleteFromCapability(String tenantId, Long userId, Long id) {
        TenantIsolationGuard.requireTenantForRequest(tenantId, "ObjectiveApplicationService.delete");
        if (userId == null) {
            throw new ServiceException("未登录或登录已过期");
        }
        FeOkrObjective exist = requireExists(id);
        if (!exist.isAuthor(userId)) {
            throw new ServiceException("目标不存在或仅负责人可删除: id=" + id);
        }
        remove(id);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("objectiveId", String.valueOf(id));
        out.put("deleted", true);
        return out;
    }

    /** 能力入参文本归一：空白视为「未传不改」，否则按上限校验后返回 trim 结果。 */
    private static String normalizeCapabilityText(String raw, String field, int maxLength) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String trimmed = raw.trim();
        if (trimmed.length() > maxLength) {
            throw new ServiceException(field + " 长度不能超过 " + maxLength);
        }
        return trimmed;
    }

    /** 能力入参状态校验：只接受领域枚举合法码，abandoned 必须走放弃入口（需原因）。 */
    private static String validateCapabilityStatus(String status) {
        if (status == null || status.isBlank()) {
            return null;
        }
        String code = status.trim();
        for (ObjectiveStatusEnum item : ObjectiveStatusEnum.values()) {
            if (item.getCode().equals(code)) {
                if (item == ObjectiveStatusEnum.ABANDONED) {
                    throw new ServiceException("放弃目标必须填写原因，请使用放弃入口");
                }
                return item.getCode();
            }
        }
        throw new ServiceException("不支持的目标状态: " + code + "，可选 draft/active/completed");
    }

    /**
     * 能力入口的周期解析：显式传入走 {@link #requireCycle(Long)}（存在且未删除，
     * 归档只读由 {@link #create(FeOkrObjective)} 内的 assertCycleWritable 再判）；
     * 未传则按原直写 SQL 同口径取进行中周期——is_current='1' 优先，其次开始日期最新
     * （selectAll 已按 start_date 倒序，稳定流下先筛当前再取第一条即可）。
     */
    private Long resolveCycleIdForCapability(Long cycleId) {
        if (cycleId != null) {
            requireCycle(cycleId);
            return cycleId;
        }
        List<FeOkrCycle> cycles = cycleRepository.selectAll();
        FeOkrCycle resolved = cycles.stream()
                .filter(c -> CycleStatusEnum.ofCode(c.getStatus()) == CycleStatusEnum.ACTIVE)
                .filter(c -> "1".equals(c.getIsCurrent()))
                .findFirst()
                .orElseGet(() -> cycles.stream()
                        .filter(c -> CycleStatusEnum.ofCode(c.getStatus()) == CycleStatusEnum.ACTIVE)
                        .findFirst()
                        .orElse(null));
        if (resolved == null) {
            throw new ServiceException("未找到进行中的 OKR 周期，请先创建或传入 cycleId");
        }
        return resolved.getId();
    }

    /**
     * 修改对齐（换父目标）。
     *
     * <p>：对齐树的「解除对齐 / 改对齐」原先<b>没有任何落库入口</b>——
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
        // 被移动节点自己的 level 也要一起改：level 是冗余落库列，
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
     * <p>：用「当前层 + 直接子节点」的 BFS 而不是递归 CTE——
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
     * <p>：判据取「candidate 的祖先链里有没有 target」，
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
     * 返回 Optional 而非抛异常——建议是提示不是门禁，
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
     * 用 KR 权重加权平均。KR 全部无有效三值时返回 0 而非抛错——
     * 新建目标还没填 KR 数值是最常见的状态，此时整个目标列表不该因此报错。
     *
     * @param objectiveId 目标主键
     * @return 0-100 进度
     */
    public int calcProgress(Long objectiveId) {
        return ProgressCalculator.weightedPercent(keyResultRepository.selectByObjectiveId(objectiveId));
    }

    /**
     * 校验同级权重合计不超过 100。
     * 不校验则权重形同虚设——各目标权重随意填时，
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
        if (cycle.isArchived()) {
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
