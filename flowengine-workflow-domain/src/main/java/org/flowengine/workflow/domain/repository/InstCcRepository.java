package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.instance.InstCc;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 流程实例抄送仓储接口（domain 端口）。
 *
 * <p> 第 6 批新增：把 InstCcApplicationService 对 infrastructure
 * InstCCMapper/InstCCPO 的依赖收敛为领域语义，出参统一复用领域模型 {@link InstCc}。
 * 只放当前真正被调用的方法（绞杀者模式），后续调用点迁移时按需追加到接口末尾。
 *
 * <p>删除可见性（{@code del_flag = 0 OR del_flag IS NULL}）、
 * BaseMapper 的 id 生成/逻辑删除语义全部由 infrastructure 侧适配器决定，端口不再重复表达。
 *
 */
public interface InstCcRepository {

    /**
     * 根据实例ID查询抄送记录。
     *
     * @param instId 流程实例ID
     * @return 抄送记录列表，未命中时返回空列表
     */
    List<InstCc> findByInstId(String instId);

    /**
     * 根据被抄送人ID查询抄送记录（抄送时间倒序）。
     *
     * @param userId 被抄送人ID
     * @return 抄送记录列表，未命中时返回空列表
     */
    List<InstCc> findByUserId(String userId);

    /**
     * 查某用户作为抄送发起人（cc_form_user_id = 我）的全部抄送记录，抄送时间倒序。
     * <p>与 {@link #findByUserId(String)} 对称：一个按接收人查，一个按发起人查，
     * 【我抄送的】列表必须用本方法取数，不能拿接收人结果再按发起人过滤。
     *
     * 开发时间：2026-12-04
     * 作者：chenweihua
     *
     * @param userId 抄送发起人ID
     * @return 抄送记录列表，未命中时返回空列表
     */
    List<InstCc> findByCcFormUserId(String userId);

    /**
     * 根据实例ID + 被抄送人ID查询抄送记录。
     *
     * @param instId 流程实例ID
     * @param userId 被抄送人ID
     * @return 抄送记录列表，未命中时返回空列表
     */
    List<InstCc> findByInstIdAndUserId(String instId, String userId);

    /**
     * 按主键查询抄送记录（等价 MyBatis-Plus BaseMapper.selectById，带逻辑删除过滤）。
     *
     * @param id 抄送记录主键
     * @return 抄送记录，不存在时返回 null
     */
    InstCc findById(Long id);

    /**
     * 新增一条抄送记录。
     * <p>
     * 等价替换原 {@code InstCCMapper.insert}：id 由 MyBatis-Plus ASSIGN_ID 生成后
     * 回写到传入的领域对象 {@code cc}，保持调用方 insert 后立即使用 {@code cc.getId()} 的语义不变。
     *
     * @param cc 待写入的抄送记录（id 允许为 null）
     * @return 受影响行数
     */
    int insert(InstCc cc);

    /**
     * 按实例ID + 被抄送人ID 将该实例下未读抄送置为已读。
     *
     * @param instId   流程实例ID
     * @param userId   被抄送人ID
     * @param readTime 阅读时间
     * @return 受影响行数
     */
    int updateReadTimeByInstIdAndUserId(String instId, String userId, LocalDateTime readTime);

    /**
     * 按抄送记录ID置为已读。
     *
     * @param ccId     抄送记录ID
     * @param readTime 阅读时间
     * @return 受影响行数
     */
    int updateReadTimeByCcId(Long ccId, LocalDateTime readTime);

    /**
     * 批量把某用户全部未读抄送置为已读。
     *
     * @param userId   被抄送人ID
     * @param readTime 阅读时间
     * @return 受影响行数
     */
    int batchMarkAsReadByUserId(String userId, LocalDateTime readTime);

    /**
     * 统计某用户未读抄送数量。
     *
     * @param userId 被抄送人ID
     * @return 未读数量
     */
    long countUnreadByCcUserId(String userId);

    /**
     * 统计某用户抄送出去、但接收人仍未阅读的记录数。
     * <p>与 {@link #countUnreadByCcUserId(String)} 对称：一个看「抄送我的」的未读，
     * 一个看「我抄送的」的未读，均按 read_status 维度统计。
     *
     * 开发时间：2026-12-04
     * 作者：chenweihua
     *
     * @param userId 抄送发起人ID
     * @return 接收人未读的记录数
     */
    long countUnreadByCcFormUserId(String userId);

    /**
     * 批量去重：一次取回「该实例下已抄送过的目标用户」。
     *
     * @param instId  流程实例ID
     * @param userIds 目标用户ID（调用方负责分批）
     * @return 已抄送过的目标用户ID列表，未命中时返回空列表
     */
    List<String> findCcToUserIds(String instId, List<String> userIds);

    /**
     * 分页查询某用户作为被抄送人的记录（关联实例表补流程信息，抄送时间倒序）。
     *
     * @param userId 被抄送人ID
     * @param limit  每页数量
     * @param offset 偏移量
     * @return 抄送记录列表，未命中时返回空列表
     */
    List<InstCc> findByUserIdWithPage(String userId, int limit, int offset);

    /**
     * 统计某用户作为被抄送人的记录总数。
     *
     * @param userId 被抄送人ID
     * @return 记录总数
     */
    long countByUserId(String userId);

    /**
     * 分页查询某用户作为抄送发起人的记录（关联实例表补流程信息，抄送时间倒序）。
     *
     * @param userId 抄送发起人ID
     * @param limit  每页数量
     * @param offset 偏移量
     * @return 抄送记录列表，未命中时返回空列表
     */
    List<InstCc> findByCcFormUserIdWithPage(String userId, int limit, int offset);

    /**
     * 统计某用户作为抄送发起人的有效记录数（仅未删除）。
     *
     * @param userId 抄送发起人ID
     * @return 记录总数
     */
    long countCcFromUserActive(String userId);

    /**
     * 逻辑删除抄送记录。
     *
     * @param ccId 抄送记录ID
     * @return 受影响行数
     */
    int deleteByCcId(Long ccId);

    /**
     * 统计某用户作为抄送接收人的有效记录数（仅未删除），供门户抄送角标使用。
     * <p>
     * 2 第 6 批追加：WorkflowBadgeApplicationService 原直连
     * {@code InstCCMapper.countCcToUserActive}，收敛到本端口，SQL 口径原样转发。
     *
     * @param userId 被抄送人ID
     * @return 有效抄送记录数
     */
    long countCcToUserActive(String userId);

    // ==================== ：前端任务兼容接口下沉 ====================
    // WorkflowTaskFrontendCompatController 的 /task/counts 原直连 InstCCMapper 的 4 个计数。
    // 四个口径两两配对：status NOT IN (3,9,99)（含挂起）与 status = 1（精确进行中），
    // cc_to_user_id（抄送我的）与 cc_form_user_id（我抄送的）。SQL 逐字转发，不改口径。

    /**
     * 统计抄送给我的、对应流程仍在运行中的实例数（status NOT IN (3,9,99)，含挂起）。
     */
    long countCcToUserRunning(String userId);

    /**
     * 统计抄送给我的、对应流程 status===1（进行中）的实例数。
     * <p>与 {@link #countCcToUserRunning(String)} 的差别：后者含挂起（status=2），本方法精确 status=1。
     */
    long countCcToUserRunningStatus1(String userId);

    /**
     * 统计我发起的抄送、对应流程仍在运行中的实例数（status NOT IN (3,9,99)，含挂起）。
     */
    long countCcFromUserRunning(String userId);

    /**
     * 统计我发起的抄送、对应流程 status===1（进行中）的实例数。
     * <p>与 {@link #countCcFromUserRunning(String)} 的差别：后者含挂起（status=2），本方法精确 status=1。
     */
    long countCcFromUserRunningStatus1(String userId);

    // ==================== AD-002 第五批新增（ProcessInstancePurgeService 注入端口化） ====================

    /**
     * 按流程实例 ID 物理删除抄送行（彻底删除专用）。
     *
     * <p>口径逐字沿用 {@code InstCCMapper#deleteByInstId}，本端口不做加工。
     *
     * @param instId 流程实例ID
     * @return 删除行数（Mapper 返回值原样透传）
     */
    int deleteByInstId(String instId);

    // ==================== AD-002 第六批新增（ProcessInfoApplicationService 注入端口化） ====================

    /**
     * 按模型 + 抄送时间区间统计抄送数（首页月度已读数用）。
     *
     * <p>口径逐字沿用 {@code InstCCMapper#countByModelIdAndCcTimeRange} 自定义 SQL
     * （联 inst_info 过滤 del_flag / delete_status），三参原样转交，返回值不做加工。
     *
     * @param modelId 模型ID
     * @param start   抄送时间下界
     * @param end     抄送时间上界
     * @return 命中数量
     */
    long countByModelIdAndCcTimeRange(String modelId, java.time.LocalDateTime start, java.time.LocalDateTime end);

    /**
     * 统计实例下某用户的抄送记录数（订阅判定用）。
     *
     * <p>口径逐字沿用 {@code InstCCMapper#countByInstIdAndUserId}
     * （inst_id + cc_to_user_id + del_flag 正常），返回值原样透传。
     *
     * @param instId 流程实例ID
     * @param userId 用户ID
     * @return 命中数量
     */
    int countByInstIdAndUserId(String instId, String userId);

    // ==================== AD-002 第十三批新增（ProcessOperationService 注入端口化） ====================
    // 未收口：getMyCC / getUnreadCC / getCCHistory 三个读侧仍留 Mapper 直连——
    // WorkflowPOConverter#toInstCCVOList 只接 InstCCPO（api 兼容红线文件，本波禁加 FromDomain 重载），
    // 故本端口刻意不追加 findByUserIdWithUnread 等查询方法（绞杀者：只放真正被调用的方法）。

    /**
     * 批量插入抄送记录（MyBatis-Plus BaseMapper insert(Collection) 语义原样转发）。
     *
     * <p>第十三批：等价替换 ProcessOperationService.ccProcess 的
     * {@code instCCMapper.insert(ccList)} 批量直连——每条各自取 ccTime 的既有写法保留在调用方，
     * 适配器只负责领域模型逐字段转 PO 后一次批量提交，不拆条、不改列集。
     *
     * @param ccList 抄送领域模型列表
     */
    void insertBatch(List<InstCc> ccList);

    /**
     * 按抄送ID标记已读（BaseMapper XML SQL 原样转发，无 readTime 入参的旧口径）。
     *
     * <p>第十三批：等价替换 ProcessOperationService.markCCAsRead 的
     * {@code instCCMapper.markAsRead} 直连；与 {@link #updateReadTimeByCcId(Long, LocalDateTime)}
     * 是 Mapper 上两个不同方法，口径刻意不同源，不合并。
     */
    int markAsReadByCcId(Long ccId);

    /**
     * 查某用户全部「未读且未删除、实例未软删」抄送记录（抄送时间倒序）。
     *
     * <p>AD-002 第十五批：等价替换 ProcessOperationService.getUnreadCC 的
     * {@code instCCMapper.selectUnreadByUserId} 直连。与 {@link #findByUserId(String)}
     * 是 Mapper 上两条不同 SQL（本方法多 read_status 未读条件），口径刻意不同源，不合并；
     * SELECT 同为 {@code SELECT *}（含 exist=false 的联表兼容列），
     * 适配器逐字段转领域模型，SQL 原样转发。
     *
     * @param userId 被抄送人ID
     * @return 未读抄送记录列表，未命中时返回空列表
     */
    List<InstCc> findUnreadByUserId(String userId);
}
