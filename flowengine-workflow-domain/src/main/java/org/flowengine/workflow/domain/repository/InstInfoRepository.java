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
 * @update 2026-09-05 扩展业务字段查询方法
 * @update  新增 searchByKeyword：把原 GlobalSearchApplicationService 里的
 *         LambdaQueryWrapper 条件收进 infrastructure，application 层不再出现 MP 的 Wrapper 类型
 * @update  第 6 批 追加 findByProcIdWithPage/findAll/insert/updateStatus/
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
     * 2：等价替换原 application 层的 Wrapper 条件——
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
     * 2 第 6 批：等价替换原 DocumentProcessingService 里的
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
     * 2 第 6 批：等价替换原 DocumentProcessingService / FreeFlowApplicationService 里的
     * {@code instInfoMapper.selectAll} 直连——自定义 SQL 原样转发，条件与排序逐字保留：
     * {@code WHERE (del_flag = 0 OR del_flag IS NULL) ORDER BY create_time DESC LIMIT ? OFFSET ?}。
     *
     * @param offset 偏移量
     * @param limit  返回条数上限
     * @return 实例列表，未命中时返回空列表
     */
    List<InstInfo> findAll(int offset, int limit);

    /**
     * 按导出数据范围分页查询实例（导出专用， P1-05）。
     * <p>
     * <b>为什么单独开一个方法而不是让应用层拿到 {@code findAll} 再过滤</b>：
     * 原实现先按 procId 取满 10,000 条、在内存里做发起人过滤与日期过滤。
     * 三个问题叠加：① 数据范围是安全边界，放在内存里过滤意味着任何一次
     * 过滤条件写错都可能把越权数据写进 Excel；② 日期过滤在 SQL 之后做，
     * 10,000 条里绝大多数是随后被丢弃的；③ 过滤后再分页，分页数只能
     * 覆盖到前 10,000 条原始数据为止。
     * <p>
     * 把范围、日期、分页一起下推到 SQL 后，数据边界由数据库保证，
     * 导出条数也不再受 10,000 条内存上限牵连。
     *
     * @param procId     流程定义ID；为 null/空表示不限流程
     * @param starterIds 发起人白名单；为 null 或空集合表示不限发起人。
     *                   <b>语义是"非空即过滤"</b>：调用方要表达"什么都导不到"时
     *                   必须显式传一个不可能命中的集合，不能传空集合——空集合按不限处理。
     * @param startTime  <b>创建时间</b>下界（含）；null 表示不限。
     *                   注意命名与实际过滤列不一致：SQL 落在 {@code create_time} 上，
     *                   与被替换掉的内存过滤 {@code filterByDateRange} 保持同一列 ——
     *                   形参名沿用 DTO 的 startDate/endDate 字面含义未改，以免顺手改变导出结果。
     *                   只读本端口的调用方不要按「发起时间」理解，见 {@code InstInfoMapper#selectForExport}。
     * @param endTime    <b>创建时间</b>上界（含）；null 表示不限，语义同上
     * @param offset     偏移量
     * @param limit      返回条数上限
     * @return 实例列表，未命中时返回空列表
     */
    List<InstInfo> findForExport(String procId, java.util.Collection<String> starterIds,
                                 LocalDateTime startTime, LocalDateTime endTime,
                                 int offset, int limit);

    /**
     * 插入流程实例记录。
     * <p>
     * 2 第 6 批：等价替换原 FreeFlowApplicationService / ProcessInstanceDraftService 里的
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
     * 2 第 6 批：等价替换原 FreeFlowApplicationService 里的
     * {@code instInfoMapper.updateStatus} 直连——自定义 SQL 原样转发：
     * {@code UPDATE fe_wf_inst_info SET status = ?, update_time = CURRENT_TIMESTAMP WHERE inst_id = ?}。
     *
     * @param instId 实例 ID
     * @param status 目标状态
     * @return 影响行数（：原为 void，调用方无法据此判断是否真的更新到行）
     */
    int updateStatus(String instId, Integer status);

    /**
     * 按发起人分页查询实例。
     * <p>
     * 2 第 6 批：等价替换原 FreeFlowApplicationService 里的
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
     * 2 第 6 批：等价替换原 FreeFlowApplicationService 里的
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
     * 2 第 6 批：等价替换原 ProcessInstanceDraftService 里的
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
     * 2 第 6 批：等价替换原 ProcessInstanceQueryService 里 5 处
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
     * 2 第 6 批：等价替换原 SubscriptionApplicationService 里的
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
     * 2 第 6 批：等价替换原 ProcessMonitorReportService 里的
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
     * 2 第 6 批：等价替换原 ProcessMonitorReportService 里的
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
     * 2 第 6 批：等价替换原 ProcessMonitorReportService 里的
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
     * 2 第 6 批：等价替换原 ProcessMonitorReportService 里的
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
     * 2 第 6 批：等价替换原 ProcessMonitorReportService.getMonthlyWorkData(year, month)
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
     * 2 第 6 批：等价替换原 ProcessInstanceStatisticsService 里的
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
     * 2 第 6 批：等价转发 {@code InstInfoMapper.countAll} 自定义 SQL，原样保留其内部口径。
     *
     * @return 实例总数
     */
    long countAll();

    /**
     * 统计某发起人的已办实例数。
     * <p>
     * 2 第 6 批：等价转发 {@code InstInfoMapper.countDoneByStarter} 自定义 SQL，
     * 原样保留其内部口径。
     *
     * @param starter 发起人
     * @return 已办实例数
     */
    long countDoneByStarter(String starter);

    /**
     * 统计某发起人的待办实例数。
     * <p>
     * 2 第 6 批：等价转发 {@code InstInfoMapper.countTodoByStarter} 自定义 SQL，
     * 原样保留其内部口径。
     *
     * @param starter 发起人
     * @return 待办实例数
     */
    long countTodoByStarter(String starter);

    /**
     * 按 procKey + 发起时间区间查询实例（按 startime 倒序）。
     * <p>
     * 2 第 6 批：等价替换原 ProcessMonitorApplicationService.getInstTypeDealList 里的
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
     * 2 第 6 批：等价转发 {@code InstInfoMapper.countByMonthApplied} 自定义 SQL，
     * 原样保留其列别名（{@code month} / {@code num}），不在端口层改键名。
     *
     * @param me 用户ID
     * @return 每行 {month, num}
     */
    List<Map<String, Object>> countByMonthApplied(String me);

    /**
     * 按月统计办理数量。
     * <p>
     * 2 第 6 批：等价转发 {@code InstInfoMapper.countByMonthHandled} 自定义 SQL。
     *
     * @param me 用户ID
     * @return 每行 {month, num}
     */
    List<Map<String, Object>> countByMonthHandled(String me);

    /**
     * 按月统计经办数量。
     * <p>
     * 2 第 6 批：等价转发 {@code InstInfoMapper.countByMonthJingban} 自定义 SQL。
     *
     * @param me 用户ID
     * @return 每行 {month, num}
     */
    List<Map<String, Object>> countByMonthJingban(String me);

    /**
     * 按月统计主办数量。
     * <p>
     * 2 第 6 批：等价转发 {@code InstInfoMapper.countByMonthZhuban} 自定义 SQL。
     *
     * @param me 用户ID
     * @return 每行 {month, num}
     */
    List<Map<String, Object>> countByMonthZhuban(String me);

    /**
     * 按状态统计实例数（饼图用）。
     * <p>
     * 2 第 6 批：等价转发 {@code InstInfoMapper.countByStatusForPieChart} 自定义 SQL，
     * 原样保留其列别名（{@code status} / {@code num}）。
     *
     * @param me 用户ID
     * @return 每行 {status, num}
     */
    List<Map<String, Object>> countByStatusForPieChart(String me);

    /**
     * 按流程 key 分组统计实例数量（全表，无用户过滤）。
     * <p>
     * 7a：为收敛 {@code WorkflowStatisticsController} 对
     * {@code InstInfoMapper.countGroupByProcKey} 的直接调用而新增，SQL 原样转发。
     * 返回 {@code List<Map>} 而不建模型，是因为这是「报表行」——列名即前端契约
     * （{@code procKey} / {@code count}），建模型反而要多一层映射且毫无业务含义。
     *
     * @return 每行 {procKey, count}；未命中返回空列表
     */
    List<Map<String, Object>> countGroupByProcKey();

    /**
     * 按 starter 分组统计实例数量（全表，无用户过滤）。
     * <p>
     * 7a：为收敛 {@code WorkflowStatisticsController#byDept} 而新增。
     * <p>
     * 历史口径提示：这个方法在 Mapper 侧就叫 {@code countGroupByDept}，但其 SQL 实际是
     * {@code SELECT starter as userId, COUNT(*) as count ... GROUP BY starter}——
     * <b>分组维度是发起人，不是部门</b>。端口方法名按真实语义命名为 {@code countGroupByStarter}，
     * SQL 与列别名逐字保留，不借本次搬迁顺手改口径（改了会动到前端报表数据）。
     *
     * @return 每行 {userId, count}
     */
    List<Map<String, Object>> countGroupByStarter();

    /**
     * 按流程 key 分组统计实例数量（发起人维度，全表）。
     * <p>
     * 7a：为收敛 {@code WorkflowStatisticsController#byStarter} 而新增。
     * <p>
     * 历史口径提示：Mapper 侧方法名 {@code countGroupByStarter}，SQL 实为
     * {@code GROUP BY proc_key}（与 {@code countGroupByProcKey} 同口径，仅多了
     * {@code ORDER BY count DESC}）。此处同样只做搬迁不改语义。
     *
     * @return 每行 {procKey, count}
     */
    List<Map<String, Object>> countGroupByProcKeyOrdered();

    // ==================== ：前端任务兼容接口下沉 ====================
    // 背景：WorkflowTaskFrontendCompatController 直连 InstInfoMapper 的 10 个方法。
    // 按「语义等价搬迁」原则，端口只描述要什么，SQL 由 infrastructure 侧原样转发，
    // 逐字保留 Mapper 里的 ORDER BY / del_flag / delete_status 过滤与「非空白才追加条件」分支。

    /**
     * 按发起人 + 关键词 + 流水号分页查询实例。
     * <p>
     * 等价转发 {@code InstInfoMapper.selectByStarterWithFilter}：
     * {@code WHERE starter = ? AND (del_flag = 0 OR del_flag IS NULL)}，
     * keyword 非空白追加 {@code process_name LIKE %kw% OR name LIKE %kw%}，
     * sn 非空白追加 {@code sn LIKE %sn%}，
     * {@code ORDER BY create_time DESC LIMIT ? OFFSET ?}。
     *
     * @param starter 发起人
     * @param keyword 关键词（可空/空白，此时不下发该条件）
     * @param sn      流水号（可空/空白，此时不下发该条件）
     * @param offset  偏移量
     * @param limit   返回条数上限
     * @return 实例列表，未命中时返回空列表
     */
    List<InstInfo> findByStarterWithFilter(String starter, String keyword, String sn, int offset, int limit);

    /**
     * 按发起人 + 关键词 + 流水号统计实例数量（条件口径与
     * {@link #findByStarterWithFilter(String, String, String, int, int)} 一致，不含分页）。
     *
     * @param starter 发起人
     * @param keyword 关键词（可空/空白）
     * @param sn      流水号（可空/空白）
     * @return 命中数量
     */
    long countByStarterWithFilter(String starter, String keyword, String sn);

    /**
     * 统计我发起的、流程 status===1（进行中）的实例数。
     * <p>
     * 与 {@link #countTodoByStarter(String)} 的差别：后者含挂起（status=2），本方法精确 status=1。
     */
    long countTodoByStarterStatus1(String starter);

    /**
     * 统计个人「全部」tab 里 status===1 的实例数（五路并集去重后）。
     * <p>
     * 实现为 5 路 UNION ALL + 外层 DISTINCT：我的待办、我的已办、我的申请、
     * 抄送我的、我抄送的，每路在内部过滤 status=1，外层只做去重计数。
     */
    long countAllRunningByUserId(String userId);

    /**
     * 统计用户已处理过但流程还在运行的实例数（deal_status=1 且 status NOT IN (3,9,99)，DISTINCT 去重）。
     */
    long countDoneRunningByUserId(String userId);

    /**
     * 统计某表单下当前用户的待办数（待办本身即运行中）。
     */
    long countTodoByFormIdAndUserId(String formId, String userId);

    /**
     * 统计某表单下我发起的「运行中」实例数（status IN (1,2) 且 delete_status = 0）。
     */
    long countMyApplyRunningByFormId(String formId, String userId);

    /**
     * 统计某表单下我已办理的「运行中」实例数（DISTINCT 去重）。
     */
    long countDoneRunningByFormIdAndUserId(String formId, String userId);

    /**
     * 统计某表单下抄送给我的「运行中」实例数。
     */
    long countCcToUserRunningByFormId(String formId, String userId);

    /**
     * 统计某表单下我发起的抄送中「运行中」实例数。
     */
    long countCcFromUserRunningByFormId(String formId, String userId);

    /**
     * 按任务 ID 查询未软删的流程实例（任务写操作准入校验用）。
     *
     * <p>AD-002 第二批（TaskExecutionService 注入端口化）新增：口径逐字沿用
     * {@code InstInfoMapper#selectByTaskId}（COLS_BASE 列集 +
     * {@code WHERE taskid = ? AND (del_flag = 0 OR del_flag IS NULL)}）。
     * <b>与 {@link #findByTaskid} 不是同一口径</b>：后者走 BaseMapper.selectOne
     * （无 del_flag 过滤、LIMIT 1、全映射列），两者不可互换。
     *
     * @param taskId 任务ID
     * @return 流程实例；未命中返回 empty
     */
    Optional<InstInfo> findNotDeletedByTaskId(String taskId);

    /**
     * 实例选择器分页查询（getSelectorDataInstList 专用）。
     *
     * <p>20261212-chenweihua：AD-002 第三批把 ProcessInstanceManagementApplicationService
     * 里直拼的 {@code LambdaQueryWrapper<InstInfoPO>} 收敛进适配器。口径逐字沿用迁移前
     * service 的 wrapper：{@code delete_status=0} 恒定；procKey 非空白时等值；status 非 null
     * 时等值；keyword 非空白时 {@code name LIKE OR sn LIKE OR starter LIKE}（三字段 OR，
     * 与 {@link #findByCriteria} 的 keyword 仅 name/sn 两字段<b>刻意不同</b>，不可互换）；
     * 按 startime 倒序；Page(page, size) 分页。
     *
     * @param keyword 关键字（name/sn/starter 三字段 OR 模糊），null/空白不追加条件
     * @param procKey 流程定义Key（等值），null/空白不追加条件
     * @param status  实例状态（等值），null 不追加条件
     * @param page    页码（从 1 起）
     * @param size    每页数量
     * @return 当页实例列表（Mapper selectPage().getRecords() 口径）
     */
    List<InstInfo> findSelectorPage(String keyword, String procKey, Integer status, int page, int size);

    // ==================== AD-002 第五批新增（ProcessInstancePurgeService 注入端口化） ====================

    /**
     * 按实例 ID 物理删除主表行（彻底删除专用，不可恢复）。
     *
     * <p>口径逐字沿用 {@code InstInfoMapper#physicalDeleteByInstId}，
     * 与软删除（delete_status 置位）刻意不同，本端口不做加工。
     *
     * @param instId 流程实例ID
     * @return 删除行数（Mapper 返回值原样透传，仅用于日志）
     */
    int physicalDeleteByInstId(String instId);

    // ==================== AD-002 第六批新增（ProcessInfoApplicationService 注入端口化） ====================

    /**
     * 更新实例紧急程度。
     *
     * <p>口径逐字沿用 {@code InstInfoMapper#updateUrgency} 自定义 SQL，
     * 两参原样转交，影响行数原样返回（调用方据此抛「更新紧急程度失败」），端口不做加工。
     *
     * @param instId  流程实例ID
     * @param urgency 紧急程度（调用方已归一/trim）
     * @return 影响行数
     */
    int updateUrgency(String instId, String urgency);

    /**
     * 更新实例工作名称。
     *
     * <p>口径逐字沿用 {@code InstInfoMapper#updateWorkName} 自定义 SQL，
     * 两参原样转交，影响行数原样返回，端口不做加工。
     *
     * @param instId   流程实例ID
     * @param workName 工作名称（调用方已 trim）
     * @return 影响行数
     */
    int updateWorkName(String instId, String workName);

    /**
     * 相关流程列表：同发起人 + 同流程定义、排除自身、未删除，startime 倒序取前 20 条。
     *
     * <p>口径逐字沿用迁移前 ProcessInfoApplicationService.getRelatedInstList 的 Wrapper：
     * {@code starter = ? AND proc_id = ? AND delete_status = 0 AND inst_id <> ?
     * ORDER BY start_time DESC LIMIT 20}（selectList + last，非 selectPage）。
     * 三个等值/不等条件均无条件追加（含 null 入参，与迁移前 wrapper.eq/ne 行为一致），
     * LIMIT 20 为迁移前硬编码口径，端口不开放分页参数。
     *
     * @param starter       发起人（取自当前实例）
     * @param procId        流程定义ID（取自当前实例）
     * @param excludeInstId 排除的实例ID（当前实例自身）
     * @return 相关实例列表，未命中返回空列表
     */
    List<InstInfo> findRelatedInstList(String starter, String procId, String excludeInstId);
    // ==================== AD-002 第八批新增（TaskNextStep/ProcessAdvanced/Model 注入端口化，薄委托） ====================

    /**
     * 统计某 modelKey 的运行中实例数（自定义 SQL 原样转发，口径由 Mapper 承载）。
     * <p>第八批：等价替换 ModelApplicationService.deleteModel 的运行实例校验直连。
     */
    long countActiveByModelKey(String modelKey);

    /**
     * 统计某 modelKey 的历史实例数（自定义 SQL 原样转发）。
     * <p>第八批：等价替换 ModelApplicationService.deleteModel 的历史实例提示直连。
     */
    long countHistoricalByModelKey(String modelKey);

    /**
     * 按 procKey 查全部实例 ID（自定义 SQL 原样转发，供彻底删除级联清理）。
     * <p>第八批：等价替换 ModelApplicationService.authenticDeleteModel 的
     * {@code instInfoMapper.selectInstIdsByProcKey} 直连。
     */
    List<String> listInstIdsByProcKey(String procKey);

    /**
     * 按 procKey 物理删除实例主表行（自定义 SQL 原样转发，返回删除行数供日志）。
     * <p>第八批：等价替换 ModelApplicationService.authenticDeleteModel 的
     * {@code instInfoMapper.physicalDeleteByProcKey} 直连。
     */
    int physicalDeleteByProcKey(String procKey);

    /**
     * 统计未删除（delete_status=0）且指定状态的实例数。
     * <p>第八批：Wrapper 逐字下沉迁移前 ModelApplicationService.getKbSet/getCountFlow/
     * getCountFlowByType 的 {@code eq(deleteStatus,0).eq(status,?)} 直拼，
     * 与 {@link #countByStatusesAndDeleteStatus}（IN 列表口径）刻意分立。
     *
     * @param status 实例状态（1=进行中 2=已完成）
     * @return 实例数
     */
    long countNotDeletedByStatus(Integer status);

    // ==================== AD-002 第九批新增（ExternalUse 注入端口化，薄委托） ====================

    /**
     * 按 businessKey 查询单条流程实例（自定义 SQL 原样转发）。
     * <p>口径逐字沿用 {@code InstInfoMapper#selectByBusinessKey}
     * （COLS_BASE 列清单，WHERE business_key = ? AND del_flag = 0，
     * 命中多条时由 MyBatis 抛 TooManyResults，与旧代码行为一致）。
     * <p><b>与 {@link #findByBusinessKey(String)} 刻意不同口径</b>：后者走
     * MP selectOne + LIMIT 1（多条取首行不抛异常、删除可见性由全局配置决定），
     * 本方法保持外部提交通道的原语义，不可互换。
     * <p>第九批：等价替换 ExternalUseService.submitForm/queryInstByBusinessKey 的直连。
     *
     * @param businessKey 业务键
     * @return 实例信息，不存在时返回空
     */
    Optional<InstInfo> findOneByBusinessKey(String businessKey);

    // ==================== AD-002 第十二批新增（AdvancedStatistics/ProcessApplication 注入端口化，薄委托） ====================

    /**
     * 按 procKey 查询单条流程实例（自定义 SQL 原样转发）。
     * <p>口径逐字沿用 {@code InstInfoMapper#selectByProcKey}（COLS_BASE 列清单，
     * WHERE proc_key = ? AND (del_flag = 0 OR del_flag IS NULL)，命中多条由 MyBatis
     * 抛 TooManyResults，与旧直连一致）。
     * <p><b>与 {@link #findByProcKey(String)} 刻意不同口径</b>：后者走 MP Wrapper selectList
     * （不过滤 del_flag、恒返回 List），两者不可互换。
     * <p>第十二批：等价替换 ProcessApplicationService.startProcess 的直连。
     *
     * @param procKey 流程定义 Key
     * @return 实例信息，不存在时返回空
     */
    Optional<InstInfo> findFirstByProcKey(String procKey);

    /**
     * 按发起人+状态分页查询实例（XML SQL 原样转发，排序与过滤逐字保留）。
     * <p>第十二批：等价替换 ProcessApplicationService.getProcessInstanceList 的直连。
     */
    List<InstInfo> findByStarterAndStatus(String starter, Integer status, int offset, int limit);

    /**
     * 统计发起人全部有效实例数（自定义 SQL 原样转发：
     * del_flag 与 delete_status 双 0/NULL 兼容口径，不限定 status）。
     * <p>第十二批：等价替换 AdvancedStatisticsService.countByDept/countByStatus 的直连。
     */
    long countByStarter(String starter);

    /**
     * 按发起人+状态计数（自定义 SQL 原样转发：del_flag = 0 严格等值，与
     * {@link #countByStarter(String)} 的 0/NULL 兼容口径刻意不同）。
     * <p>第十二批：等价替换 AdvancedStatisticsService.countByStatus 的直连。
     */
    long countByStarterAndStatus(String starter, Integer status);

    /**
     * 按流程定义分组统计实例数（自定义 SQL 原样转发，
     * 别名带双引号防 PG 折叠小写；每行键名 procId/count 逐字不变）。
     * <p>第十二批：等价替换 AdvancedStatisticsService.loadStartCountByProcId 的直连。
     *
     * @return 每行 {procId, count}，del_flag 0/NULL 兼容过滤
     */
    List<Map<String, Object>> countGroupByProcId();

    // ==================== AD-002 第十三批新增（ProcessInstanceManagementService 注入端口化） ====================

    /**
     * 我的相关实例分页查询（fe_wf_inst_info，兼容旧端 /process/getMyRelateInstList）。
     *
     * <p>口径逐字沿用原实现 LambdaQueryWrapper：
     * {@code (starter = ? OR starter = ?)} 同人重复双条件的历史写法<b>原样保留不动</b>
     * （两分支同参，语义等价单条件，但 SQL 结构不改）；{@code delete_status = 0}；
     * keyword 非空白时 {@code name LIKE OR sn LIKE} 两分组；{@code startime} 倒序，
     * Page(page,size) 取 records。
     *
     * @param userId  发起人（双写条件同源）
     * @param keyword 名称/编号关键字，可空
     * @param page    页码（1 起）
     * @param size    每页数量
     * @return 当前页实例列表
     */
    List<InstInfo> findMyRelatePage(String userId, String keyword, int page, int size);

    /**
     * 按实例 ID 删除主表行（兼容旧「管理员删除」链路，逐字等价原 MyBatis-Plus delete 调用）。
     *
     * <p>口径：适配器内原样执行 {@code instInfoMapper.delete(new LambdaQueryWrapper<InstInfoPO>()
     * .eq(InstInfoPO::getInstId, instId))}——条件构造、调用方式与迁移前 application 层直连完全一致，
     * 因此受全局 logic-delete-field 配置影响与否在两端表现相同（配置生效时是 del_flag 置位 +
     * {@code WHERE del_flag = 0} 过滤，未生效时是物理 DELETE），返回行数口径也随之保持一致。
     *
     * <p><b>不得</b>用 {@link #physicalDeleteByInstId(String)} 替代：那条是「彻底删除」专用的
     * 裸 SQL，不带 del_flag 条件、恒为物理删除，替换后本链路对 del_flag 为 NULL 的历史行
     * 会从「删不动返回 false」变成「真删掉返回 true」，属功能变更。
     *
     * @param instId 流程实例ID
     * @return 影响行数（Mapper 返回值原样透传）
     */
    int deleteByInstId(String instId);
}
