package org.flowengine.workflow.domain.service;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.domain.model.user.StepUserType;
import org.flowengine.workflow.domain.model.user.StepUserType.ResolutionKind;
import org.flowengine.workflow.domain.model.user.UserResolveContext;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 用户解析领域服务 —— 20260805-P0-fix (#20) 重写完整版。
 *
 * <p>原重写：只有 15 种枚举 + 大量空实现（Facade adapter 全部返回 null/empty）。
 * 新版本：
 * <ul>
 *   <li>支持 18 种用户类型 + 历史兼容别名（参考 StepUserType）</li>
 *   <li>通过 {@link StepUserType#kind()} 路由到对应解析策略</li>
 *   <li>每种类型独立 fallback 失败不影响其他类型</li>
 *   <li>异常被 try-catch 兜底，绝不抛到调用方</li>
 *   <li>新增 SysCcFacade 用于抄送人解析（ccUser / ccSuperior）</li>
 *   <li>新增 SysUserFacade.getUserDeptId 用于启动人部门负责人/副负责人/文员</li>
 * </ul>
 *
 * <p>本服务是"纯领域逻辑"，所有 SQL 都委派给 Facade 适配器，避免污染 Domain 层。
 *
 * @author weihua
 * @since 2026-08-05
 */
@Slf4j
public class UserResolveDomainService {

    private final SysUserFacade sysUserFacade;
    private final SysDeptFacade sysDeptFacade;
    private final SysRoleFacade sysRoleFacade;
    /** 20260805-P0-fix (#20)：抄送查询 facade（ccUser/ccSuperior 依赖） */
    private final SysCcFacade sysCcFacade;

    public UserResolveDomainService(SysUserFacade sysUserFacade,
                                    SysDeptFacade sysDeptFacade,
                                    SysRoleFacade sysRoleFacade,
                                    SysCcFacade sysCcFacade) {
        this.sysUserFacade = sysUserFacade;
        this.sysDeptFacade = sysDeptFacade;
        this.sysRoleFacade = sysRoleFacade;
        this.sysCcFacade = sysCcFacade;
    }

    /** 20260805-P0-fix (#20)：构造器兼容旧版（不传入 SysCcFacade 时回退到空实现）。
     * <p>避免调用方（UserResolveAppService 等）漏传 SysCcFacade 立即报"未实现"。
     * <p>原则上：所有新代码请用 4 参构造器。
     */
    public UserResolveDomainService(SysUserFacade sysUserFacade,
                                    SysDeptFacade sysDeptFacade,
                                    SysRoleFacade sysRoleFacade) {
        this(sysUserFacade, sysDeptFacade, sysRoleFacade, (instId, stepId) -> {
            log.warn("[UserResolve] SysCcFacade 未注入（构造器未传），ccUser 解析返回空");
            return Collections.emptyList();
        });
    }

    // ============================================================
    // 主入口
    // ============================================================

    /**
     * 根据用户类型解析用户列表。
     *
     * @param type 用户类型枚举
     * @param ctx  解析上下文
     * @return 用户ID列表（去重）
     */
    public List<String> resolve(StepUserType type, UserResolveContext ctx) {
        if (type == null || ctx == null) {
            log.warn("[UserResolve] type或ctx为空");
            return Collections.emptyList();
        }
        try {
            return dispatch(type, ctx);
        } catch (Exception e) {
            log.warn("[UserResolve] 解析异常: type={}, err={}", type.getCode(), e.getMessage(), e);
            return Collections.emptyList();
        }
    }

    /**
     * 根据 code 解析（找不到 enum 走 null 兜底）。
     */
    public List<String> resolve(String typeCode, UserResolveContext ctx) {
        StepUserType type = StepUserType.fromCode(typeCode);
        if (type == null) {
            log.warn("[UserResolve] 未知类型代码: {}", typeCode);
            return Collections.emptyList();
        }
        return resolve(type, ctx);
    }

    /**
     * 合并主办人和经办人列表（去重）。
     */
    public List<String> mergeParticipantUsers(List<String> sponsorUsers, List<String> participantUsers) {
        Set<String> merged = new LinkedHashSet<>();
        if (sponsorUsers != null) merged.addAll(sponsorUsers);
        if (participantUsers != null) merged.addAll(participantUsers);
        return new ArrayList<>(merged);
    }

    // ============================================================
    // 解析分派
    // ============================================================

    private List<String> dispatch(StepUserType type, UserResolveContext ctx) {
        ResolutionKind kind = type.kind();
        List<String> ids = switch (kind) {
            case USER_IDS -> resolveUserIds(ctx);
            case DEPT_IDS -> resolveDeptIds(ctx);
            case ROLE_IDS -> resolveRoleIds(ctx);
            case POSITION_IDS -> resolvePositionIds(ctx);
            case DEPT_LEADER -> resolveDeptLeader(ctx);
            case DEPT_LEADER_PARENT -> resolveDeptLeaderParent(ctx);
            case DEPT_DEPUTY -> resolveDeptDeputy(ctx);
            case DEPT_CLERK -> resolveDeptClerk(ctx);
            case FLOW_STARTER -> resolveFlowStarter(ctx);
            case STARTER_SUPERIOR -> resolveStarterSuperior(ctx);
            case STARTER_DEPT_LEADER -> resolveStarterDeptLeader(ctx);
            case STARTER_DEPT_DEPUTY -> resolveStarterDeptDeputy(ctx);
            case STARTER_DEPT_CLERK -> resolveStarterDeptClerk(ctx);
            case STEP_FORM_USER -> resolveStepFormUser(ctx);
            case STEP_SPONSOR -> resolveStepSignUser(ctx, /*sponsorOnly*/ true);
            case STEP_PARTICIPANT -> resolveStepSignUser(ctx, /*sponsorOnly*/ false);
            case CC_USER -> resolveCcUser(ctx);
            case STEP_SPONSOR_SUPERIOR -> resolveStepSponsorSuperior(ctx);
            case CC_USER_SUPERIOR -> resolveCcUserSuperior(ctx);
            case CONDITION_USER -> Collections.emptyList(); // 由 ConditionUserAppService 单独处理
        };
        if (ids == null) return Collections.emptyList();
        return ids.stream().distinct().collect(Collectors.toList());
    }

    // ============================================================
    // 各类解析
    // ============================================================

    private List<String> resolveUserIds(UserResolveContext ctx) {
        List<String> userIds = ctx.getUserIds();
        if (userIds == null || userIds.isEmpty()) {
            return Collections.emptyList();
        }
        // 直接校验存在，过滤掉无效 ID
        List<String> valid = sysUserFacade.validateAndGetUsers(userIds);
        return valid.isEmpty() ? userIds : valid;
    }

    private List<String> resolveDeptIds(UserResolveContext ctx) {
        // 部门 ID 列表 → 部门下所有用户
        List<String> deptIds = ctx.getDeptIds();
        if (deptIds == null || deptIds.isEmpty()) {
            return Collections.emptyList();
        }
        Set<String> allUsers = new LinkedHashSet<>();
        for (String deptId : deptIds) {
            List<String> users = sysDeptFacade.getUsersByDeptId(deptId);
            if (users != null) allUsers.addAll(users);
        }
        return new ArrayList<>(allUsers);
    }

    private List<String> resolveRoleIds(UserResolveContext ctx) {
        List<String> roleIds = ctx.getRoleIds();
        if (roleIds == null || roleIds.isEmpty()) {
            return Collections.emptyList();
        }
        Set<String> allUsers = new LinkedHashSet<>();
        for (String roleId : roleIds) {
            List<String> users = sysRoleFacade.getUsersByRoleId(roleId);
            if (users != null) allUsers.addAll(users);
        }
        return new ArrayList<>(allUsers);
    }

    private List<String> resolvePositionIds(UserResolveContext ctx) {
        List<String> positionIds = ctx.getPositionIds();
        if (positionIds == null || positionIds.isEmpty()) {
            return Collections.emptyList();
        }
        Set<String> allUsers = new LinkedHashSet<>();
        for (String positionId : positionIds) {
            List<String> users = sysUserFacade.getUsersByPositionId(positionId);
            if (users != null) allUsers.addAll(users);
        }
        return new ArrayList<>(allUsers);
    }

    private List<String> resolveDeptLeader(UserResolveContext ctx) {
        List<String> deptIds = ctx.getDeptIds();
        if (deptIds == null || deptIds.isEmpty()) return Collections.emptyList();
        Set<String> leaders = new LinkedHashSet<>();
        for (String deptId : deptIds) {
            String leader = sysDeptFacade.getPrimaryPerson(deptId);
            if (leader != null && !leader.isBlank()) leaders.add(leader);
        }
        return new ArrayList<>(leaders);
    }

    private List<String> resolveDeptLeaderParent(UserResolveContext ctx) {
        List<String> deptIds = ctx.getDeptIds();
        if (deptIds == null || deptIds.isEmpty()) return Collections.emptyList();
        Set<String> leaders = new LinkedHashSet<>();
        for (String deptId : deptIds) {
            String parentDeptId = sysDeptFacade.getParentDeptId(deptId);
            if (parentDeptId != null && !parentDeptId.isBlank()) {
                String leader = sysDeptFacade.getPrimaryPerson(parentDeptId);
                if (leader != null && !leader.isBlank()) leaders.add(leader);
            }
        }
        return new ArrayList<>(leaders);
    }

    private List<String> resolveDeptDeputy(UserResolveContext ctx) {
        List<String> deptIds = ctx.getDeptIds();
        if (deptIds == null || deptIds.isEmpty()) return Collections.emptyList();
        Set<String> deputies = new LinkedHashSet<>();
        for (String deptId : deptIds) {
            List<String> ds = sysDeptFacade.getDeputyPersons(deptId);
            if (ds != null) deputies.addAll(ds);
        }
        return new ArrayList<>(deputies);
    }

    private List<String> resolveDeptClerk(UserResolveContext ctx) {
        List<String> deptIds = ctx.getDeptIds();
        if (deptIds == null || deptIds.isEmpty()) return Collections.emptyList();
        Set<String> clerks = new LinkedHashSet<>();
        for (String deptId : deptIds) {
            List<String> cs = sysDeptFacade.getReceivers(deptId);
            if (cs != null) clerks.addAll(cs);
        }
        return new ArrayList<>(clerks);
    }

    private List<String> resolveFlowStarter(UserResolveContext ctx) {
        String starterId = resolveStarterId(ctx);
        if (starterId == null || starterId.isBlank()) return Collections.emptyList();
        return Collections.singletonList(starterId);
    }

    private List<String> resolveStarterSuperior(UserResolveContext ctx) {
        String starterId = resolveStarterId(ctx);
        if (starterId == null || starterId.isBlank()) return Collections.emptyList();
        String leader = sysUserFacade.getLeaderId(starterId);
        if (leader == null || leader.isBlank()) return Collections.emptyList();
        return Collections.singletonList(leader);
    }

    private List<String> resolveStarterDeptLeader(UserResolveContext ctx) {
        return resolveStarterDept(ctx, true);
    }

    private List<String> resolveStarterDeptDeputy(UserResolveContext ctx) {
        return resolveStarterDept(ctx, false);
    }

    private List<String> resolveStarterDeptClerk(UserResolveContext ctx) {
        return resolveStarterDeptClerkImpl(ctx);
    }

    /**
     * 启动人部门负责人解析。
     * <p>流程：启动人 → sysUser（deptId）→ dept.leader。
     * <p>实现：通过 ctx.getStarterId() / InstCC 推导 starter，转 deptId，再调用 DeptFacade。
     */
    private List<String> resolveStarterDept(UserResolveContext ctx, boolean leader) {
        String starterId = resolveStarterId(ctx);
        if (starterId == null || starterId.isBlank()) {
            log.debug("[UserResolve] 启动人部门负责人: 缺 starterId");
            return Collections.emptyList();
        }
        // 启动人 → deptId
        String deptId = sysUserFacade.getUserDeptId(starterId);
        if (deptId == null || deptId.isBlank()) {
            log.debug("[UserResolve] 启动人部门负责人: starter={} 未指派部门", starterId);
            return Collections.emptyList();
        }
        if (leader) {
            String p = sysDeptFacade.getPrimaryPerson(deptId);
            return p == null || p.isBlank() ? Collections.emptyList() : Collections.singletonList(p);
        }
        // 副负责人
        List<String> ds = sysDeptFacade.getDeputyPersons(deptId);
        return ds == null ? Collections.emptyList() : new ArrayList<>(new LinkedHashSet<>(ds));
    }

    private List<String> resolveStarterDeptClerkImpl(UserResolveContext ctx) {
        String starterId = resolveStarterId(ctx);
        if (starterId == null || starterId.isBlank()) return Collections.emptyList();
        String deptId = sysUserFacade.getUserDeptId(starterId);
        if (deptId == null || deptId.isBlank()) return Collections.emptyList();
        List<String> cs = sysDeptFacade.getReceivers(deptId);
        return cs == null ? Collections.emptyList() : new ArrayList<>(new LinkedHashSet<>(cs));
    }

    /**
     * 工具：从 ctx 多种来源解析启动人（ctx.starterId → 缺失则 InstCC 推导）。
     * <p>抽出此方法是为了让所有 starter-relative 解析共用，避免逻辑漂移。
     */
    private String resolveStarterId(UserResolveContext ctx) {
        String starterId = ctx.getStarterId();
        if (starterId != null && !starterId.isBlank()) {
            return starterId;
        }
        if (ctx.getInstId() != null) {
            return sysUserFacade.getFlowStarterByInstId(ctx.getInstId());
        }
        return null;
    }

    private List<String> resolveStepFormUser(UserResolveContext ctx) {
        Map<String, Object> formData = ctx.getFormData();
        String fieldId = ctx.getFieldId();
        if (formData == null || fieldId == null || fieldId.isBlank()) {
            log.warn("[UserResolve] 表单字段用户解析失败: formData或fieldId为空");
            return Collections.emptyList();
        }
        Object fieldValue = formData.get(fieldId);
        if (fieldValue == null) {
            log.warn("[UserResolve] 表单字段用户解析失败: 字段值为空, fieldId={}", fieldId);
            return Collections.emptyList();
        }
        // 20261126-chenweihua 表单人员控件存 {id,name} 对象（数组），直接 String.valueOf
        // 会得到 "{id=..}" 脏串永远匹配不上，故拆出 id/name 逐个候选匹配
        List<String> candidates = new ArrayList<>();
        if (fieldValue instanceof List<?> list) {
            for (Object item : list) collectFormUserCandidates(item, candidates);
        } else {
            collectFormUserCandidates(fieldValue, candidates);
        }
        List<String> result = new ArrayList<>();
        for (String value : candidates) {
            if (value == null || value.isBlank()) continue;
            // 1) 试 userId
            if (sysUserFacade.userExists(value)) {
                if (!result.contains(value)) result.add(value);
                continue;
            }
            // 2) 试用户名
            List<String> usersByName = sysUserFacade.getUsersByName(value);
            for (String uid : usersByName) if (!result.contains(uid)) result.add(uid);
            if (!usersByName.isEmpty()) continue;
            // 3) 试部门ID
            if (sysDeptFacade.deptExists(value)) {
                for (String uid : sysDeptFacade.getUsersByDeptId(value)) if (!result.contains(uid)) result.add(uid);
            }
        }
        return result;
    }

    /** 20261126-chenweihua 从表单字段值元素拆出可匹配用户的候选串（id/name/原值） */
    private void collectFormUserCandidates(Object item, List<String> candidates) {
        if (item instanceof Map<?, ?> m) {
            Object id = m.get("id");
            Object name = m.get("name");
            if (id != null) candidates.add(String.valueOf(id));
            if (name != null) candidates.add(String.valueOf(name));
        } else if (item != null) {
            candidates.add(String.valueOf(item));
        }
    }

    /**
     * 当前步骤的签字用户：true=仅主办人 (user_type=1)，false=仅经办人 (user_type=2)。
     *
     * <p>20260805-P0-fix (#20)：按 userType 精确过滤（之前是"全部返回"，stepSponsor/stepParticipant 语义错误）。
     *
     * <p>20260807-fix (#6)：修复启动阶段错误 fallback 问题。
     * <p>根因：
     * <ul>
     *   <li>启动阶段 instId 已分配但 fe_wf_step_sign_user 表尚未写入任何记录</li>
     *   <li>getStepSignUserIdsByType 返回空 → fallback 到 getStepSignUserIds 仍返回空（表本就没数据）</li>
     *   <li>真正风险：运行中实例 step_sign_user 表有 user_type=1 和 user_type=2 记录时，
     *       若 user_type=1 为空但 user_type=2 有记录，fallback 取全部会导致 sponsor 列表错误包含 participant 用户</li>
     * </ul>
     * <p>修复方案：
     * <ul>
     *   <li>仅当 getStepSignUserIdsByType 返回空时才进入 fallback 逻辑</li>
     *   <li>fallback 前检查是否为"旧数据"特征：全部 user_type=1</li>
     *   <li>若存在 user_type=2 记录（新数据），禁止 fallback，直接返回空</li>
     * </ul>
     */
    private List<String> resolveStepSignUser(UserResolveContext ctx, boolean sponsorOnly) {
        String instId = ctx.getInstId();
        String stepId = ctx.getStepId();
        if (instId == null || stepId == null) {
            log.debug("[resolveStepSignUser] instId 或 stepId 为空，直接返回空列表");
            return Collections.emptyList();
        }
        Integer userType = sponsorOnly ? 1 : 2;
        List<String> result = sysRoleFacade.getStepSignUserIdsByType(instId, stepId, userType);
        if (result != null && !result.isEmpty()) {
            // 精确查询命中，直接返回
            return result;
        }

        // 精确查询为空，进入 fallback 逻辑
        // 仅 sponsorOnly=true 时允许 fallback（participant 类型不应 fallback）
        if (sponsorOnly) {
            return fallbackForSponsor(instId, stepId);
        }
        return Collections.emptyList();
    }

    /**
     * sponsor 类型的 fallback 逻辑。
     *
     * <p>20260807-fix (#6)：仅当确认"旧数据双写未启用"场景才允许 fallback。
     * <p>判据：getStepSignUserTypes 返回的记录中 user_type 字段全部为 1（旧数据特征）。
     * <p>若存在 user_type=2 的记录，说明已启用新逻辑，禁止 fallback。
     *
     * @param instId 实例ID
     * @param stepId 步骤ID
     * @return 用户ID列表
     */
    private List<String> fallbackForSponsor(String instId, String stepId) {
        // 查询所有用户
        List<String> allUsers = sysRoleFacade.getStepSignUserIds(instId, stepId);
        if (allUsers == null || allUsers.isEmpty()) {
            // 无任何记录，启动阶段正常场景，返回空
            log.debug("[fallbackForSponsor] 无 step_sign_user 记录（启动阶段），返回空列表: instId={}, stepId={}", instId, stepId);
            return Collections.emptyList();
        }

        // 检查是否为旧数据：全部 user_type=1
        java.util.Set<Integer> types = sysRoleFacade.getStepSignUserTypes(instId, stepId);
        if (types == null || types.isEmpty()) {
            // 无记录特征，保守处理返回空
            log.debug("[fallbackForSponsor] 无法获取 user_type 集合，返回空列表: instId={}, stepId={}", instId, stepId);
            return Collections.emptyList();
        }

        if (types.size() == 1 && types.contains(1)) {
            // 旧数据特征：全部 user_type=1，允许 fallback
            log.info("[fallbackForSponsor] 旧数据（全部 user_type=1），允许 fallback: instId={}, stepId={}, users={}",
                    instId, stepId, allUsers);
            return allUsers;
        }

        // 新数据（存在 user_type=2），禁止 fallback
        log.info("[fallbackForSponsor] 新数据（存在 user_type=2），禁止 fallback，返回空: instId={}, stepId={}, types={}",
                instId, stepId, types);
        return Collections.emptyList();
    }

    /**
     * 20260805-P0-fix (#20)：本步骤抄送人查询。
     * <p>之前是 placeholder 返回空 → ccUser / ccSuperior 在运行时永远空。
     */
    private List<String> resolveCcUser(UserResolveContext ctx) {
        String instId = ctx.getInstId();
        String stepId = ctx.getStepId();
        if (instId == null || stepId == null) return Collections.emptyList();
        return sysCcFacade.getCcUserIds(instId, stepId);
    }

    private List<String> resolveStepSponsorSuperior(UserResolveContext ctx) {
        // 步骤主办人的上级：先取主办人，再 sysUserFacade.getLeaderId
        List<String> sponsors = resolveStepSignUser(ctx, true);
        if (sponsors.isEmpty()) return Collections.emptyList();
        Set<String> superiors = new LinkedHashSet<>();
        for (String sponsor : sponsors) {
            String leader = sysUserFacade.getLeaderId(sponsor);
            if (leader != null && !leader.isBlank()) superiors.add(leader);
        }
        return new ArrayList<>(superiors);
    }

    private List<String> resolveCcUserSuperior(UserResolveContext ctx) {
        // 步骤抄送人的上级
        List<String> ccUsers = resolveCcUser(ctx);
        if (ccUsers.isEmpty()) return Collections.emptyList();
        Set<String> superiors = new LinkedHashSet<>();
        for (String u : ccUsers) {
            String leader = sysUserFacade.getLeaderId(u);
            if (leader != null && !leader.isBlank()) superiors.add(leader);
        }
        return new ArrayList<>(superiors);
    }

    // ============================================================
    // 内部门面接口（保持原 API）
    // ============================================================

    public interface SysUserFacade {
        List<String> validateAndGetUsers(List<String> userIds);
        List<String> getUsersByPositionId(String positionId);
        String getLeaderId(String userId);
        boolean userExists(String userId);
        List<String> getUsersByName(String name);
        String getFlowStarterByInstId(String instId);
        /**
         * 20260805-P0-fix (#20)：按 userId 查其所属 deptId。
         * <p>用于 resolveStarterDept（启动人部门负责人 / 副负责人 / 文员）。
         * <p>返回 null 表示用户不存在或未指派部门。
         */
        String getUserDeptId(String userId);
    }

    public interface SysDeptFacade {
        List<String> getUsersByDeptId(String deptId);
        List<String> getChildDeptIds(String deptId);
        String getPrimaryPerson(String deptId);
        List<String> getDeputyPersons(String deptId);
        List<String> getReceivers(String deptId);
        String getParentDeptId(String deptId);
        boolean deptExists(String deptId);
    }

    public interface SysRoleFacade {
        List<String> getUsersByRoleId(String roleId);
        /**
         * 20260805-P0-fix (#20)：默认按 (instId, stepId) 拉所有 step_sign_user（user_type 1+2）。
         * <p>为何不分 user_type：原 SysRoleFacade 接口尽量稳定；user_type 维度过滤改由
         * StepSignUserMapper.selectByInstIdAndStepIdAndUserType 在 adapter 层自适应。
         */
        List<String> getStepSignUserIds(String instId, String stepId);
        /**
         * 20260805-P0-fix (#20)：按 (instId, stepId, userType) 精确查询。
         * <p>userType 语义：1=主办人(sponsor)、2=经办人(participant)。
         * <p>这是 resolveStepSignUser 区分 sponsor/participant 的关键。
         */
        List<String> getStepSignUserIdsByType(String instId, String stepId, Integer userType);

        /**
         * 20260807-fix (#6)：查询某 instId+stepId 下的所有 user_type 集合。
         * <p>用于 resolveStepSignUser 判断是否为旧数据（全部 user_type=1）。
         * <p>返回 Set<Integer>，包含该步骤下所有记录对应的 user_type 值。
         *
         * @param instId 实例ID
         * @param stepId 步骤ID
         * @return user_type 的去重集合，如果无记录则返回空 Set
         */
        java.util.Set<Integer> getStepSignUserTypes(String instId, String stepId);
    }

    /**
     * 20260805-P0-fix (#20)：抄送查询（ccUser/ccSuperior 依赖）。
     * <p>独立成 SysCcFacade 接口，避免 SysUserFacade 过度膨胀。
     */
    public interface SysCcFacade {
        /**
         * 按 (instId, stepId) 查本步骤的抄送人列表（distinct）。
         * <p>返回 cc_to_user_id 列表（步骤抄送接收人）。
         */
        List<String> getCcUserIds(String instId, String stepId);
    }
}
