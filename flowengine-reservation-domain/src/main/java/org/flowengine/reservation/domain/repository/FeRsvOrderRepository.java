package org.flowengine.reservation.domain.repository;

import org.flowengine.reservation.domain.common.PageResult;
import org.flowengine.reservation.domain.entity.FeRsvOrder;
import org.flowengine.reservation.domain.entity.FeRsvOrderResource;
import org.flowengine.reservation.domain.entity.FeRsvOrderSlot;
import org.flowengine.reservation.domain.valueobject.OrderPageQuery;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 预约单仓储（订单聚合的唯一出口）。
 * 20261007-chenweihua：order / order_slot / order_resource 三张表同属一个聚合，
 * 所以收在同一个仓储里——改约要「先删旧时段再插新时段」，拆成三个仓储就得在应用层
 * 手工保证这三步的原子性，而应用层本不该知道订单内部有几张子表。
 *
 * <p>所有列表查询都强制传 {@link OrderPageQuery#getDataScope()}：
 * 数据权限必须在查询层注入，不能等查回来再在内存里过滤——
 * 后者在分页场景下会出现「第一页只有 3 条」这种看起来像 bug 的表现。
 */
public interface FeRsvOrderRepository {

    /**
     * 按主键查订单（只查未删除）。
     *
     * @param id 订单主键
     * @return 订单，不存在返回 null
     */
    FeRsvOrder selectById(Long id);

    /**
     * 按主键批量查订单（只查未删除）。
     * 20261007-chenweihua：列表型场景（抢单池、批量看板）禁止逐条 {@code selectById}——
     * 那会退化成 N+1，50 条池子就是 51 次往返。调用方拿到后用 {@code Map} 按 ID 索引。
     *
     * @param ids 订单主键集合，为空返回空列表
     * @return 订单列表（不含已删除、不含不存在的 ID）
     */
    List<FeRsvOrder> selectByIds(List<Long> ids);

    /**
     * 按主键加锁查订单（{@code SELECT ... FOR UPDATE}）。
     * 状态流转必须在锁内做「读状态 → 算目标态 → 条件更新」，
     * 否则两个人同时点受理时，两个请求都读到 submitted、都算出 accepted、
     * 都写成功，轨迹里会出现两条受理记录。
     *
     * @param id 订单主键
     * @return 订单，不存在返回 null
     */
    FeRsvOrder selectForUpdate(Long id);

    /**
     * 按单号查订单。
     *
     * @param orderNo 单号
     * @return 订单，不存在返回 null
     */
    FeRsvOrder selectByOrderNo(String orderNo);

    /**
     * 分页查订单（台账与我的单据共用）。
     *
     * @param query  查询条件，含数据权限
     * @param pageNum  页码，从 1 开始
     * @param pageSize 每页条数
     * @return 分页结果
     */
    PageResult<FeRsvOrder> selectPage(OrderPageQuery query, int pageNum, int pageSize);

    /**
     * 条件更新状态（乐观锁 + 状态双谓词）。
     *
     * @param id          订单主键
     * @param expectStatus 期望的当前状态，与实际不符则影响行数 0
     * @param expectVersion 期望的当前版本号
     * @param newStatus   新状态
     * @param newStep     新步骤号
     * @return 影响行数，0 表示状态或版本已被他人改动
     */
    int updateStatus(Long id, String expectStatus, int expectVersion, String newStatus, int newStep);

    /**
     * 整行更新订单（不含状态字段，状态一律走 {@link #updateStatus}）。
     *
     * @param order 订单，必须带 id
     * @return 影响行数
     */
    int update(FeRsvOrder order);

    /**
     * 新增订单。
     *
     * @param order 订单
     * @return 影响行数
     */
    int insert(FeRsvOrder order);

    // ===== 子表：占用时段 =====

    /**
     * 列出订单占用的时段。
     *
     * @param orderId 订单主键
     * @return 占用时段列表
     */
    List<FeRsvOrderSlot> listSlots(Long orderId);

    /**
     * 批量写入占用时段。
     *
     * @param slots 占用时段
     * @return 影响行数
     */
    int insertSlots(List<FeRsvOrderSlot> slots);

    /**
     * 删除订单的全部占用时段（改约时先清再插）。
     *
     * @param orderId 订单主键
     * @return 影响行数
     */
    int deleteSlots(Long orderId);

    // ===== 子表：资源关联 =====

    /**
     * 列出订单关联的资源。
     *
     * @param orderId 订单主键
     * @return 资源关联列表
     */
    List<FeRsvOrderResource> listResources(Long orderId);

    /**
     * 批量写入资源关联。
     *
     * @param resources 资源关联
     * @return 影响行数
     */
    int insertResources(List<FeRsvOrderResource> resources);

    /**
     * 删除订单的全部资源关联。
     *
     * @param orderId 订单主键
     * @return 影响行数
     */
    int deleteResources(Long orderId);

    // ===== 规则校验用计数 =====

    /**
     * 统计用户在时间区间内的订单数（重复预约限制）。
     *
     * @param userId    用户主键，外部人员传 null 时用 externalKey 语义由调用方保证不冲突
     * @param serviceId 服务主键，为空表示不限服务
     * @param from      起始时间
     * @param to        结束时间
     * @param statuses  计入的状态集合
     * @return 订单数
     */
    long countByApplicant(Long userId, Long serviceId, LocalDateTime from, LocalDateTime to,
                          List<String> statuses);

    /**
     * 统计受约人当前在途单量（派单负载均衡用）。
     *
     * @param userIds  受约人用户主键
     * @param statuses 在途状态集合
     * @return 每个用户的在途单量
     */
    java.util.Map<Long, Long> countInFlightByUser(List<Long> userIds, List<String> statuses);

    /**
     * 统计某时间点之后创建的订单量（单号生成种子：多实例/重启后让序列从空白段续起，
     * 降低 order_no 撞唯一索引的概率）。
     *
     * <p>20261007-chenweihua：统计含软删在内的全部订单行——软删单的单号仍占用唯一索引，
     * 排除它们会让新号段与已消费号段重叠。
     *
     * @param since 起始时间（含），通常传当日零点
     * @return 订单数
     */
    long countCreatedSince(java.time.LocalDateTime since);

    /**
     * 取某时间点之后创建的订单中最大序号（单号生成种子，20261009 修复后语义）。
     *
     * <p>20261009-audit：OrderNoGenerator 修复为 {@code seq = max(seed, 水位) + 1} 后，
     * 种子必须是「当日已消费的最大序号」而不是「当日条数」——条数在序号有空洞时
     * （如删除/软删/失败重试留下的空档）会低于最大序号，导致新号撞已存在的真实单号。
     * 含软删行：软删单的单号仍占用唯一索引，排除会使新号段与已消费号段重叠。
     *
     * @param since 起始时间（含），通常传当日零点
     * @return 当日最大序号；当日无单时返回 0
     */
    long maxSeqCreatedSince(java.time.LocalDateTime since);

    /**
     * 列出需要标定的超时单（定时任务用）。
     *
     * @param deadline 截止时间早于该值
     * @param statuses 参与判定的状态
     * @param limit    单次处理上限
     * @return 订单列表
     */
    List<FeRsvOrder> listTimeoutCandidates(LocalDateTime deadline, List<String> statuses, int limit);

    /**
     * 列出周期父单下的全部子单。
     *
     * @param parentOrderId 父单主键
     * @return 子单列表
     */
    List<FeRsvOrder> listByParent(Long parentOrderId);

    /**
     * 按部门聚合统计（部门台账与导出用）。
     * 20261007-chenweihua：P3-21。刻意不走 {@code listTimeoutCandidates} 那种「查明细再在内存里
     * group by」的路子——部门台账的时间区间由用户任选，一个季度就可能上万单，
     * 全量拉进内存再分组会在业务高峰期把服务拖垮，而聚合本身是数据库最擅长的事。
     *
     * <p>权限不在这里注入：调用方（应用层）已按数据权限把可见部门算好传进来，
     * 传空表示「不做部门限制」。把权限判断放在仓储里会让「谁能看什么」散到 SQL 中，无法逐处核对。
     *
     * @param from     起始日期（含），可空表示不限
     * @param to       结束日期（含），可空表示不限
     * @param bizForm  业务形态，可空表示不限
     * @param deptIds  可见部门集合，为空表示不限
     * @return 聚合行列表，按总量降序
     */
    List<org.flowengine.reservation.domain.valueobject.DeptStatRow> aggregateDeptStat(
        java.time.LocalDate from, java.time.LocalDate to, String bizForm, List<Long> deptIds);
}
