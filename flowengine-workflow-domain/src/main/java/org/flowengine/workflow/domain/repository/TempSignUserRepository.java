package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.user.TempSignUser;

/**
 * 临时会签人仓储接口（domain 端口）。
 *
 * <p>AD-002 第一批（TaskSignService 注入端口化）新增：把 TaskSignService 对
 * infrastructure TempSignUserMapper 的<b>可收敛部分</b>依赖换成领域语义。
 * 按绞杀者范式只放当前真正被调用的方法。
 *
 * <p><b>刻意未收敛的方法</b>：{@code selectByInstId / selectByInstIdAndStepId /
 * selectPendingByUserId} 三个读方法的结果以 {@code List<TempSignUserPO>} 经
 * TaskApplicationService 门面直达 api 层 JSON，收敛它们必须同时改门面返回类型
 * （本批不碰其他服务），故读侧暂留 Mapper 直连，待门面端口化批次一并收敛。
 */
public interface TempSignUserRepository {

    /**
     * 判断用户是否已是该任务的临时会签人。
     *
     * <p>口径逐字沿用 {@code TempSignUserMapper#isTempSignUser}：
     * user_id + parent_task_id + deal_status=0 + del_flag=0，
     * <b>不含 valid_status 过滤</b>（与待办列表口径刻意不同，原样保留）。
     *
     * @param userId 用户ID
     * @param taskId 原会签任务ID（parent_task_id）
     * @return 已存在未办临时会签行返回 true
     */
    boolean isTempSignUser(String userId, String taskId);

    /**
     * 插入临时会签人记录。
     *
     * <p><b>为什么委托 BaseMapper.insert 而不是 insertTempSignUser</b>：
     * 迁移前调用点走的是 MyBatis-Plus 自动 insert——id 按 ASSIGN_ID 生成、
     * update_time/remark 等全部非空字段都落列、del_flag 取对象值；
     * 自定义 insertTempSignUser 硬编码 del_flag=0 且不落 update_time，
     * 两者列集不同，不可互换。本方法保持自动 insert 口径逐字不变。
     *
     * @param tempSignUser 临时会签人记录
     * @return 影响行数
     */
    int insert(TempSignUser tempSignUser);

    /**
     * 统计用户的待处理临时会签数量。
     *
     * <p>口径逐字沿用 {@code TempSignUserMapper#countPendingByUserId}：
     * deal_status=0 AND valid_status=1 AND del_flag=0。
     *
     * @param userId 用户ID
     * @return 待处理数量
     */
    long countPendingByUserId(String userId);
}