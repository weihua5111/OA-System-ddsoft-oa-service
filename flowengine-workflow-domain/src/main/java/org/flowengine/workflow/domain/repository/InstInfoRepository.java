package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.instance.InstInfo;
import org.flowengine.workflow.domain.model.instance.InstInfoQueryCriteria;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 流程实例信息仓储接口（DDD 端口）
 * <p>
 * 封装 fe_wf_inst_info 表的查询操作，
 * 应用层通过此接口访问实例数据，不直接依赖 Mapper/PO。
 *
 * @author 陈伟华
 * @date 2026-09-04
 * @update 2026-09-05 扩展业务字段查询方法
 * @update 20261013-A0-2 新增 searchByKeyword：把原 GlobalSearchApplicationService 里的
 *         LambdaQueryWrapper 条件收进 infrastructure，application 层不再出现 MP 的 Wrapper 类型
 * @update 20261014-A0-2 第 6 批 追加 findByProcIdWithPage/findAll/insert/updateStatus/
 *         findByStarter/updateByInstId/updateById/findOneByProcKey/findByCriteria/countByCriteria：
 *         供 DocumentProcessingService、FreeFlowApplicationService、ProcessInstanceDraftService、
 *         ProcessInstanceQueryService、SubscriptionApplicationService 五个 application service
 *         消除 InstInfoMapper 穿透
 */
public interface InstInfoRepository {

    /**
     * 按 instId 查询单条实例（含快照字段）
     *
     * @param instId 实例 ID
     * @return 实例信息，不存在时返回空
     */
    Optional<InstInfo> findByInstId(String instId);

    /**
     * 按一组 instId 批量查询实例
     * <p>
     * 过滤条件与单查版本 {@link #findByInstId(String)} 一致：{@code del_flag = 0 OR del_flag IS NULL}。
     * <p>
     * <b>调用方契约</b>：{@code IN} 列表长度随业务数据增长，一次性下发会撑爆数据库的绑定变量上限，
     * 因此<b>调用方必须自行分批</b>后再调用本方法（见 application 层 BatchQueryUtil）。
     * 本方法只负责"按给定的一批 id 查询"，不分批、不吞异常。
     *
     * @param instIds 实例 ID 列表，允许为 null 或空（此时返回空列表，不下发 SQL）
     * @return 命中的实例列表，未命中时返回空列表
     */
    List<InstInfo> findByInstIds(List<String> instIds);

    /**
     * 按 taskid 查询流程实例
     *
     * @param taskid 任务 ID
     * @return 实例信息，不存在时返回空
     */
    Optional<InstInfo> findByTaskid(String taskid);

    /**
     * 按 procKey 查询流程实例列表
     *
     * @param procKey 流程键
     * @return 实例列表
     */
    List<InstInfo> findByProcKey(String procKey);

    /**
     * 按 businessKey 查询流程实例
     *
     * @param businessKey 业务键
     * @return 实例信息，不存在时返回空
     */
    Optional<InstInfo> findByBusinessKey(String businessKey);

    /**
     * 按 formId 查询流程实例列表
     *
     * @param formId 表单 ID
     * @return 实例列表
     */
    List<InstInfo> findByFormId(String formId);

    /**
     * 统计未删除的流程实例总数
     *
     * @return 实例数量
     */
    long countNotDeleted();

    /**
     * 按发起人分组统计"我的申请"分类角标数量
     * <p>
     * 关联 fe_wf_process_definition 按 category_id 聚合，
     * 只统计运行中（status NOT IN (3,9,99)）且未删除的实例。
     *
     * @param userId 当前用户 ID
     * @return 每行 {categoryId: String, cnt: Long}
     */
    List<Map<String, Object>> countActiveByStarterGroupedByCategory(String userId);

    /**
     * 按关键词模糊搜索流程实例（全局搜索用）
     * <p>
     * 20261013-A0-2：等价替换原 application 层的 Wrapper 条件——
     * {@code del_flag = 0 AND delete_status = 0 AND (name LIKE ? OR sn LIKE ? OR proc_key LIKE ?)}，
     * 按 {@code create_time DESC} 排序，取前 limit 条。
     * 具体 SQL 口径由 infrastructure 侧实现，端口只描述"要什么"。
     *
     * @param keyword 搜索关键词（已 trim，不做模糊符包装）
     * @param limit   返回条数上限
     * @return 命中的流程实例列表
     */
    List<InstInfo> searchByKeyword(String keyword, int limit);

    /**
     * 按流程定义ID分页查询实例（文档导出用）。
     * <p>
     * 20261014-A0-2 第 6 批：等价替换原 DocumentProcessingService 里的
     * {@code instInfoMapper.selectByProcIdWithPage} 直连——自定义 SQL 原样转发，
     * 条件与排序逐字保留：{@code WHERE proc_id = ? ORDER BY create_time DESC LIMIT ? OFFSET ?}，
     * 端口不追加任何额外过滤。
     *
     * @param procId 流程定义ID（proc_id 列）
     * @param offset 偏移量
     * @param limit  返回条数上限
     * @return 实例列表，未命中时返回空列表
     */
    List<InstInfo> findByProcIdWithPage(String procId, int offset, int limit);

    /**
     * 分页查询全部实例（文档导出用）。
     * <p>
     * 20261014-A0-2 第 6 批：等价替换原 DocumentProcessingService / FreeFlowApplicationService 里的
     * {@code instInfoMapper.selectAll} 直连——自定义 SQL 原样转发，条件与排序逐字保留：
     * {@code WHERE (del_flag = 0 OR del_flag IS NULL) ORDER BY create_time DESC LIMIT ? OFFSET ?}。
     *
     * @param offset 偏移量
     * @param limit  返回条数上限
     * @return 实例列表，未命中时返回空列表
     */
    List<InstInfo> findAll(int offset, int limit);

    /**
     * 插入流程实例记录。
     * <p>
     * 20261014-A0-2 第 6 批：等价替换原 FreeFlowApplicationService / ProcessInstanceDraftService 里的
     * {@code instInfoMapper.insert} 直连——MyBatis-Plus BaseMapper 语义原样转发
     * （id 由 ASSIGN_ID 生成，仅插入非 null 字段），不追加任何默认值加工。
     *
     * @param instInfo 待插入的实例（id 允许为 null，由存储端生成）
     * @return 受影响行数
     */
    int insert(InstInfo instInfo);

    /**
     * 按 instId 更新流程实例状态。
     * <p>
     * 20261014-A0-2 第 6 批：等价替换原 FreeFlowApplicationService 里的
     * {@code instInfoMapper.updateStatus} 直连——自定义 SQL 原样转发：
     * {@code UPDATE fe_wf_inst_info SET status = ?, update_time = CURRENT_TIMESTAMP WHERE inst_id = ?}。
     *
     * @param instId 实例 ID
     * @param status 目标状态
     * @return 影响行数（20261015-chenweihua：原为 void，调用方无法据此判断是否真的更新到行）
     */
    int updateStatus(String instId, Integer status);

    /**
     * 按发起人分页查询实例。
     * <p>
     * 20261014-A0-2 第 6 批：等价替换原 FreeFlowApplicationService 里的
     * {@code instInfoMapper.selectByStarter} 直连——自定义 SQL 原样转发（见 InstInfoMapper.xml），
     * 过滤条件与排序逐字保留，端口不追加任何额外过滤。
     *
     * @param starter 发起人
     * @param offset  偏移量
     * @param limit   返回条数上限
     * @return 实例列表，未命中时返回空列表
     */
    List<InstInfo> findByStarter(String starter, int offset, int limit);

    /**
     * 按 instId 更新流程实例（整记录更新）。
     * <p>
     * 20261014-A0-2 第 6 批：等价替换原 FreeFlowApplicationService 里的
     * {@code instInfoMapper.updateByInstId} 直连——自定义 SQL 原样转发，
     * 传入对象的字段集由适配器从领域模型逐字段转换，调用方语义与旧 PO 直连一致。
     *
     * @param instInfo 待更新的实例（按 inst_id 定位）
     * @return 受影响行数
     */
    int updateByInstId(InstInfo instInfo);

    /**
     * 按主键更新流程实例（MyBatis-Plus updateById 语义）。
     * <p>
     * 20261014-A0-2 第 6 批：等价替换原 ProcessInstanceDraftService 里的
     * {@code instInfoMapper.updateById} 直连——MP BaseMapper 语义原样转发
     * （仅更新非 null 字段，WHERE id = 主键），不追加任何默认值加工。
     *
     * @param instInfo 待更新的实例（id 必须非空）
     * @return 受影响行数
     */
    int updateById(InstInfo instInfo);

    /**
     * 按条件组合查询流程实例。
     * <p>
     * 20261014-A0-2 第 6 批：等价替换原 ProcessInstanceQueryService 里 5 处
     * {@code LambdaQueryWrapper + selectPage/selectList} 直连——Wrapper 构建下沉到
     * infrastructure，application 层只描述条件（见 {@link InstInfoQueryCriteria}）。
     * {@code criteria.limit > 0} 时按 offset/limit 分页（selectPage 语义，offset/limit
     * 与迁移前 {@code Page<>(offset / limit + 1, limit)} 等价），否则不分页。
     *
     * @param criteria 查询条件
     * @return 命中的实例列表，未命中时返回空列表
     */
    List<InstInfo> findByCriteria(InstInfoQueryCriteria criteria);

    /**
     * 按条件组合统计流程实例数量（条件口径与 {@link #findByCriteria(InstInfoQueryCriteria)} 一致，
     * 不含分页，对应迁移前各调用点的 {@code selectCount}）。
     *
     * @param criteria 查询条件
     * @return 命中数量
     */
    long countByCriteria(InstInfoQueryCriteria criteria);

    /**
     * 按 procKey 查询单条流程实例。
     * <p>
     * 20261014-A0-2 第 6 批：等价替换原 SubscriptionApplicationService 里的
     * {@code instInfoMapper.selectByProcKey} 直连——自定义 SQL 原样转发
     * （{@code WHERE proc_key = ? AND (del_flag = 0 OR del_flag IS NULL)}，命中多条时
     * 由 MyBatis 抛 TooManyResults，与旧代码行为一致），端口不追加任何额外过滤。
     * <p>注意与 {@link #findByProcKey(String)}（List 版，无 del_flag 过滤）语义不同，
     * 按调用点原语义分别保留，避免互相污染。
     *
     * @param procKey 流程键
     * @return 实例信息，不存在时返回空
     */
    Optional<InstInfo> findOneByProcKey(String procKey);

    /**
     * 柱状图统计：按流程定义统计实例数量（含流程名，按数量倒序）。
     * <p>
     * 20261014-A0-2 第 6 批：等价替换原 ProcessMonitorReportService 里的
     * {@code instInfoMapper.countGroupByProcDefForHistogram} 直连——自定义 SQL 原样转发
     * （{@code WHERE create_time BETWEEN ? AND ? AND (del_flag = 0 OR del_flag IS NULL)
     * GROUP BY proc_key, process_name ORDER BY count DESC LIMIT ?}），端口不追加任何额外过滤。
     *
     * @param startDate 开始时间
     * @param endDate   结束时间
     * @param limit     返回条数上限
     * @return 每行 {procdefid, procdefname, count}
     */
    List<Map<String, Object>> countGroupByProcDefForHistogram(LocalDateTime startDate, LocalDateTime endDate, Integer limit);

    /**
     * 饼图统计：按状态统计实例占比（SQL 内联算百分比）。
     * <p>
     * 20261014-A0-2 第 6 批：等价替换原 ProcessMonitorReportService 里的
     * {@code instInfoMapper.countGroupByStatusForPieChart} 直连——自定义 SQL 原样转发。
     *
     * @param startDate 开始时间
     * @param endDate   结束时间
     * @return 每行 {status, count, percentage}
     */
    List<Map<String, Object>> countGroupByStatusForPieChart(LocalDateTime startDate, LocalDateTime endDate);

    /**
     * 月度统计：按月统计工作数据（发起/已办结）。
     * <p>
     * 20261014-A0-2 第 6 批：等价替换原 ProcessMonitorReportService 里的
     * {@code instInfoMapper.countMonthlyWorkData} 直连——自定义 SQL 原样转发。
     *
     * @param startDate 开始时间
     * @param endDate   结束时间
     * @return 每行 {month, started, completed}
     */
    List<Map<String, Object>> countMonthlyWorkData(LocalDateTime startDate, LocalDateTime endDate);

    /**
     * 月度统计：按月统计已办理数量。
     * <p>
     * 20261014-A0-2 第 6 批：等价替换原 ProcessMonitorReportService 里的
     * {@code instInfoMapper.countMonthlyHandledData} 直连——自定义 SQL 原样转发。
     *
     * @param startDate 开始时间
     * @param endDate   结束时间
     * @return 每行 {month, handled}
     */
    List<Map<String, Object>> countMonthlyHandledData(LocalDateTime startDate, LocalDateTime endDate);

    /**
     * 按删除状态 + 发起时间区间查询实例。
     * <p>
     * 20261014-A0-2 第 6 批：等价替换原 ProcessMonitorReportService.getMonthlyWorkData(year, month)
     * 里那段 {@code LambdaQueryWrapper} 直连——条件逐条保留：
     * {@code eq(delete_status, ?) AND start_time >= ? AND start_time <= ?}，
     * 不追加 del_flag 过滤、不排序（原代码 {@code selectList} 亦无排序）。
     *
     * @param deleteStatus 删除状态（等值；原调用点恒为 0）
     * @param startFrom    发起时间下界（ge）
     * @param startTo      发起时间上界（le）
     * @return 命中的实例列表，未命中时返回空列表
     */
    List<InstInfo> findByDeleteStatusAndStartimeBetween(Integer deleteStatus, LocalDateTime startFrom, LocalDateTime startTo);

    /**
     * 按「状态 IN 列表 + 删除状态」等值统计实例数量。
     * <p>
     * 20261014-A0-2 第 6 批：等价替换原 ProcessInstanceStatisticsService 里的
     * {@code selectCount(Wrappers...in(status,1,2).eq(deleteStatus,0))} 直连——
     * 条件逐条保留：{@code status IN (?) AND delete_status = ?}，不追加 del_flag 过滤。
     *
     * @param statuses     状态列表（IN；为空时按「无命中」处理，与 MP in 空集合语义一致）
     * @param deleteStatus 删除状态（等值）
     * @return 命中数量
     */
    long countByStatusesAndDeleteStatus(List<Integer> statuses, Integer deleteStatus);

    /**
     * 统计实例总数（不分条件）。
     * <p>
     * 20261014-A0-2 第 6 批：等价转发 {@code InstInfoMapper.countAll} 自定义 SQL，原样保留其内部口径。
     *
     * @return 实例总数
     */
    long countAll();

    /**
     * 统计某发起人的已办实例数。
     * <p>
     * 20261014-A0-2 第 6 批：等价转发 {@code InstInfoMapper.countDoneByStarter} 自定义 SQL，
     * 原样保留其内部口径。
     *
     * @param starter 发起人
     * @return 已办实例数
     */
    long countDoneByStarter(String starter);

    /**
     * 统计某发起人的待办实例数。
     * <p>
     * 20261014-A0-2 第 6 批：等价转发 {@code InstInfoMapper.countTodoByStarter} 自定义 SQL，
     * 原样保留其内部口径。
     *
     * @param starter 发起人
     * @return 待办实例数
     */
    long countTodoByStarter(String starter);

    /**
     * 按 procKey + 发起时间区间查询实例（按 startime 倒序）。
     * <p>
     * 20261014-A0-2 第 6 批：等价替换原 ProcessMonitorApplicationService.getInstTypeDealList 里的
     * {@code LambdaQueryWrapper + selectList} 直连——procKey / startFrom / startTo 三个条件均为
     * 「非空白才追加」，固定追加 {@code orderByDesc(start_time)}；
     * 不追加 del_flag / delete_status 过滤。
     * <p>
     * <b>时间入参刻意保持 String</b>：迁移前调用点把 {@code startTime} / {@code endTime} 原样
     * 交给私有 {@code parseDateTime} 解析，解析失败返回 {@code null} 时 Wrapper 仍会带上
     * 该侧条件（{@code ge(col, null)}），最终 SQL 因 {@code >= NULL} 恒不成立而返回空集。
     * 若把解析上移到 application 再用 {@code LocalDateTime == null} 判断是否追加条件，
     * 这条边界路径的行为就会从「返回空集」变成「不过滤」，故此处保留 String 由适配器原样解析。
     *
     * @param procKey   流程键（可空）
     * @param startFrom 发起时间下界（字符串，可空；非空白时追加 ge 条件）
     * @param startTo   发起时间上界（字符串，可空；非空白时追加 le 条件）
     * @return 实例列表，未命中时返回空列表
     */
    List<InstInfo> findByProcKeyAndStartimeOrderByStartimeDesc(String procKey, String startFrom, String startTo);

    /**
     * 按月统计申请数量。
     * <p>
     * 20261014-A0-2 第 6 批：等价转发 {@code InstInfoMapper.countByMonthApplied} 自定义 SQL，
     * 原样保留其列别名（{@code month} / {@code num}），不在端口层改键名。
     *
     * @param me 用户ID
     * @return 每行 {month, num}
     */
    List<Map<String, Object>> countByMonthApplied(String me);

    /**
     * 按月统计办理数量。
     * <p>
     * 20261014-A0-2 第 6 批：等价转发 {@code InstInfoMapper.countByMonthHandled} 自定义 SQL。
     *
     * @param me 用户ID
     * @return 每行 {month, num}
     */
    List<Map<String, Object>> countByMonthHandled(String me);

    /**
     * 按月统计经办数量。
     * <p>
     * 20261014-A0-2 第 6 批：等价转发 {@code InstInfoMapper.countByMonthJingban} 自定义 SQL。
     *
     * @param me 用户ID
     * @return 每行 {month, num}
     */
    List<Map<String, Object>> countByMonthJingban(String me);

    /**
     * 按月统计主办数量。
     * <p>
     * 20261014-A0-2 第 6 批：等价转发 {@code InstInfoMapper.countByMonthZhuban} 自定义 SQL。
     *
     * @param me 用户ID
     * @return 每行 {month, num}
     */
    List<Map<String, Object>> countByMonthZhuban(String me);

    /**
     * 按状态统计实例数（饼图用）。
     * <p>
     * 20261014-A0-2 第 6 批：等价转发 {@code InstInfoMapper.countByStatusForPieChart} 自定义 SQL，
     * 原样保留其列别名（{@code status} / {@code num}）。
     *
     * @param me 用户ID
     * @return 每行 {status, num}
     */
    List<Map<String, Object>> countByStatusForPieChart(String me);
}
