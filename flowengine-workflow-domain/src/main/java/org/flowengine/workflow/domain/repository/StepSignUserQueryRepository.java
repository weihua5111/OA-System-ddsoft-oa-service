package org.flowengine.workflow.domain.repository;

/**
 * 步骤签字用户查询端口（读侧，DDD 端口）。
 *
 * <p><b>为什么单独建端口</b>：{@code fe_wf_step_sign_user} 的读写此前散落在
 * application 层的 {@code TaskQueryService} / {@code AdvancedStatisticsService} 与
 * {@code WorkflowTaskFrontendCompatController} 三处，都直接注入 infrastructure 的
 * {@code StepSignUserMapper}。本端口先收敛「计数」这一类纯读动作——它是前端角标的
 * 高频调用（approval 页 onMounted 即触发），也是最容易被顺手加条件改出口径的地方，
 * 因此口径必须固定在端口注释里，改动要显式review。
 *
 * <p><b>为什么不复用 {@link InstStepQueryRepository}</b>：后者落 {@code fe_wf_inst_step}
 * （流程步骤表），本端口落 {@code fe_wf_step_sign_user}（步骤签字人表），是两张表、
 * 两种语义，混在一个接口里会让调用方误以为同一数据源。
 *
 * <p>新增查询方法时，SQL 的过滤条件必须与迁移前的调用点逐字一致，不得「顺手」追加条件，
 * 以保证行为等价。
 *
 * @author chenweihua
 * @since JDK 25
 */
public interface StepSignUserQueryRepository {

    /**
     * 20261126-chenweihua 按实例+步骤读全部签字人行（含已办/未办）。
     * 为什么新增：步骤跳过判定（历史处理过/上一步主办/经办）与条件用户
     * 「步骤审批人」比较都需要这份数据，此前应用层无端口可用只能直连 Mapper。
     * 口径：del_flag 正常行，不去重（主办+经办双写是两条不同 userType 语义）。
     */
    java.util.List<org.flowengine.workflow.domain.model.user.StepSignUserRow> listByInstIdAndStepId(String instId, String stepId);

    /**
     * 统计某用户的待办数量（已按 (inst_id, step_id, user_id) 去重）。
     * <p>
     * 去重是必须的：同人作为主办人(user_type=1) + 经办人(user_type=2) 在表里会写 2 行，
     * 不区分会重复计数，前端 badge 数字与列表行数对不上。
     *
     * @param userId 用户ID
     * @return 待办数量
     */
    long countTodoByUserId(String userId);

    /**
     * 统计某用户已办理中、对应流程 status===1（进行中）的实例数。
     * <p>
     * 与「已办总数」的差别：本方法精确 status=1，且用 DISTINCT 去重
     * （同人同一实例可能因多次会签产生多条 deal_status=1 记录）。
     *
     * @param userId 用户ID
     * @return 实例数
     */
    long countDoneByUserIdStatus1(String userId);

    /**
     * 20261127-chenweihua（收回规则变更）：批量取每个实例「实际下推人」。
     *
     * <p>口径见 {@code StepSignUserMapper#selectLastPusherByInstIds}：已办行中
     * 步骤不等于当前步骤、办理时间最晚的那位，就是把流程推进到当前环节的人。
     * 只返回流程未结束（status 非 3/9/99）的实例。
     *
     * @param instIds 实例ID列表，允许为 null / 空
     * @return instId → 下推人 userId；没有可收回上一步的实例不包含在内
     */
    java.util.Map<String, String> lastPusherUserIds(java.util.List<String> instIds);

    /**
     * 20261127-chenweihua（收回规则变更）：批量取「当前步骤已有人阅读」的实例。
     *
     * <p>已读口径为 {@code fe_wf_step_sign_user.read_time} 非空：当前步骤（收回要退掉的那个
     * 下一步骤）只要有一个主办人/经办人打开过流程详情，就一定不能收回。
     *
     * @param instIds 实例ID列表，允许为 null / 空
     * @return 已读实例ID集合（不会为 null）
     */
    java.util.Set<String> listReadInstIdsAtCurrentStep(java.util.List<String> instIds);
}
