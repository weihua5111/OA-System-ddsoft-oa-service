package org.flowengine.workflow.infrastructure.adapter;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.instance.InstInfo;
import org.flowengine.workflow.domain.model.instance.InstInfoQueryCriteria;
import org.flowengine.workflow.domain.repository.InstInfoRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstInfoMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstInfoPO;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * 流程实例信息仓储适配器（DDD Infrastructure 层）
 * 通过 InstInfoMapper 操作 fe_wf_inst_info 表
 *
 * @update 2026-09-05 扩展业务字段查询方法实现
 */
@Component
@RequiredArgsConstructor
public class InstInfoRepositoryAdapter implements InstInfoRepository {

    private final InstInfoMapper instInfoMapper;

    @Override
    public Optional<InstInfo> findByInstId(String instId) {
        if (instId == null || instId.isBlank()) {
            return Optional.empty();
        }
        return Optional.ofNullable(toDomain(instInfoMapper.selectByInstId(instId)));
    }

    /**
     * 按一组 instId 批量查询，委托给 {@link InstInfoMapper#selectByInstIds(List)}。
     * <p>
     * <b>过滤条件逐字保留</b>：本方法不自加任何 WHERE 条件，删除可见性完全由 Mapper 侧
     * {@code AND (del_flag = 0 OR del_flag IS NULL)} 决定，与 {@link #findByInstId(String)}
     * 走同一套口径；IN 项在 Mapper 里走 {@code #{id}} 预编译占位符。
     * <p>
     * <b>不分批</b>：分批由调用方完成（见 application 层 BatchQueryUtil），本方法只处理给定的一批。
     */
    @Override
    public List<InstInfo> findByInstIds(List<String> instIds) {
        if (instIds == null || instIds.isEmpty()) {
            return List.of();
        }
        List<InstInfoPO> poList = instInfoMapper.selectByInstIds(instIds);
        if (poList == null) {
            return List.of();
        }
        return poList.stream()
                .map(this::toDomain)
                .collect(Collectors.toList());
    }

    @Override
    public Optional<InstInfo> findByTaskid(String taskid) {
        if (taskid == null || taskid.isBlank()) {
            return Optional.empty();
        }
        InstInfoPO po = instInfoMapper.selectOne(
                Wrappers.<InstInfoPO>lambdaQuery()
                        .eq(InstInfoPO::getTaskid, taskid)
                        .last("LIMIT 1")
        );
        return Optional.ofNullable(toDomain(po));
    }

    /**
     * {@inheritDoc}
     * <p>AD-002 第二批：原样转交 selectByTaskId 自定义 SQL（COLS_BASE 列集 +
     * del_flag 正常过滤），与 {@link #findByTaskid}（BaseMapper.selectOne，无 del_flag
     * 过滤）口径不同，刻意分立；null/空白入参不下发 SQL，与既有单查方法一致。
     */
    @Override
    public Optional<InstInfo> findNotDeletedByTaskId(String taskId) {
        if (taskId == null || taskId.isBlank()) {
            return Optional.empty();
        }
        return Optional.ofNullable(toDomain(instInfoMapper.selectByTaskId(taskId)));
    }

    /**
     * {@inheritDoc}
     * <p>20261212-chenweihua：AD-002 第三批。Wrapper 逐条对应迁移前
     * ProcessInstanceManagementApplicationService.getSelectorDataInstList 直拼的条件，
     * MP 类型引用只允许出现在本层。keyword 为 name/sn/starter 三字段 OR（与
     * {@link #findByCriteria} 的两字段 keyword 刻意不同），不做任何口径折算。
     */
    @Override
    public List<InstInfo> findSelectorPage(String keyword, String procKey, Integer status, int page, int size) {
        LambdaQueryWrapper<InstInfoPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(InstInfoPO::getDeleteStatus, 0);
        if (procKey != null && !procKey.isBlank()) {
            wrapper.eq(InstInfoPO::getProcKey, procKey);
        }
        if (status != null) {
            wrapper.eq(InstInfoPO::getStatus, status);
        }
        if (keyword != null && !keyword.isBlank()) {
            wrapper.and(w -> w.like(InstInfoPO::getName, keyword)
                    .or()
                    .like(InstInfoPO::getSn, keyword)
                    .or()
                    .like(InstInfoPO::getStarter, keyword));
        }
        wrapper.orderByDesc(InstInfoPO::getStartime);
        List<InstInfoPO> list = instInfoMapper.selectPage(new Page<>(page, size), wrapper).getRecords();
        return list.stream().map(this::toDomain).collect(Collectors.toList());
    }

    @Override
    public List<InstInfo> findByProcKey(String procKey) {
        if (procKey == null || procKey.isBlank()) {
            return List.of();
        }
        List<InstInfoPO> poList = instInfoMapper.selectList(
                Wrappers.<InstInfoPO>lambdaQuery()
                        .eq(InstInfoPO::getProcKey, procKey)
        );
        return poList.stream()
                .map(this::toDomain)
                .collect(Collectors.toList());
    }

    @Override
    public Optional<InstInfo> findByBusinessKey(String businessKey) {
        if (businessKey == null || businessKey.isBlank()) {
            return Optional.empty();
        }
        InstInfoPO po = instInfoMapper.selectOne(
                Wrappers.<InstInfoPO>lambdaQuery()
                        .eq(InstInfoPO::getBusinessKey, businessKey)
                        .last("LIMIT 1")
        );
        return Optional.ofNullable(toDomain(po));
    }

    // ==================== AD-002 第九批新增（ExternalUse 注入端口化，薄委托） ====================

    /**
     * {@inheritDoc} 自定义 SQL 原样转发（COLS_BASE + WHERE business_key + del_flag=0），
     * 与 {@link #findByBusinessKey(String)}（MP selectOne + LIMIT 1）刻意不同口径。
     * 不加空参守卫：null/空白入参也下发 SQL（WHERE business_key = null 恒无命中），
     * 与迁移前 ExternalUseService 直连行为逐字一致。
     */
    @Override
    public Optional<InstInfo> findOneByBusinessKey(String businessKey) {
        return Optional.ofNullable(toDomain(instInfoMapper.selectByBusinessKey(businessKey)));
    }

    @Override
    public List<InstInfo> findByFormId(String formId) {
        if (formId == null || formId.isBlank()) {
            return List.of();
        }
        List<InstInfoPO> poList = instInfoMapper.selectList(
                Wrappers.<InstInfoPO>lambdaQuery()
                        .eq(InstInfoPO::getFormId, formId)
        );
        return poList.stream()
                .map(this::toDomain)
                .collect(Collectors.toList());
    }

    @Override
    public long countNotDeleted() {
        return instInfoMapper.selectCount(
                Wrappers.<InstInfoPO>lambdaQuery()
                        .eq(InstInfoPO::getDeleteStatus, 0)
        );
    }

    @Override
    public List<Map<String, Object>> countActiveByStarterGroupedByCategory(String userId) {
        // 由于该方法关联 fe_wf_process_definition 表，属于复杂查询
        // 当前阶段暂不实现，返回空列表
        // 如需实现，需要在 InstInfoMapper 中添加相应的 SQL 查询
        return List.of();
    }

    /**
     * 全局搜索：按关键词模糊搜索流程实例。
     * <p>
     * 2：条件逐条等价于原 GlobalSearchApplicationService 里那段 Wrapper——
     * {@code eq(del_flag, 0) AND eq(delete_status, 0) AND (name LIKE kw OR sn LIKE kw OR proc_key LIKE kw)
     * ORDER BY create_time DESC LIMIT n}。
     * Wrapper 只能出现在 infrastructure：它要引用 {@code InstInfoPO::getName} 这类 PO 方法引用，
     * 而 PO 不允许越过基础设施层。
     */
    @Override
    public List<InstInfo> searchByKeyword(String keyword, int limit) {
        LambdaQueryWrapper<InstInfoPO> wrapper = new LambdaQueryWrapper<InstInfoPO>()
            .eq(InstInfoPO::getDelFlag, 0)
            .eq(InstInfoPO::getDeleteStatus, 0)
            .and(w -> w.like(InstInfoPO::getName, keyword)
                .or().like(InstInfoPO::getSn, keyword)
                .or().like(InstInfoPO::getProcKey, keyword))
            .orderByDesc(InstInfoPO::getCreateTime)
            .last("LIMIT " + limit);
        List<InstInfoPO> poList = instInfoMapper.selectList(wrapper);
        if (poList == null) {
            return List.of();
        }
        return poList.stream()
                .map(this::toSearchDomain)
                .collect(Collectors.toList());
    }

    /**
     * 按流程定义ID分页查询实例（文档导出用）。
     * <p>
     * 2 第 6 批：原 DocumentProcessingService 直连
     * {@code instInfoMapper.selectByProcIdWithPage}，自定义 SQL 原样转发，不加条件。
     */
    @Override
    public List<InstInfo> findByProcIdWithPage(String procId, int offset, int limit) {
        List<InstInfoPO> poList = instInfoMapper.selectByProcIdWithPage(procId, offset, limit);
        if (poList == null) {
            return List.of();
        }
        return poList.stream()
                .map(this::toDomain)
                .collect(Collectors.toList());
    }

    /**
     * 分页查询全部实例（文档导出/自由流程列表用）。
     * <p>
     * 2 第 6 批：原 DocumentProcessingService / FreeFlowApplicationService 直连
     * {@code instInfoMapper.selectAll}，自定义 SQL 原样转发，不加条件。
     */
    @Override
    public List<InstInfo> findAll(int offset, int limit) {
        List<InstInfoPO> poList = instInfoMapper.selectAll(offset, limit);
        if (poList == null) {
            return List.of();
        }
        return poList.stream()
                .map(this::toDomain)
                .collect(Collectors.toList());
    }

    /**
     * 按导出数据范围分页查询实例。
     * <p>
     * 05）：条件全部下推到 SQL，数据边界由数据库保证。
     * starterIds 非空时才拼 {@code starter IN (...)}；空集合按"不限"处理，
     * 与 {@link org.flowengine.workflow.domain.repository.InstInfoRepository#findForExport} 的契约一致。
     */
    @Override
    public List<InstInfo> findForExport(String procId, java.util.Collection<String> starterIds,
                                        java.time.LocalDateTime startTime, java.time.LocalDateTime endTime,
                                        int offset, int limit) {
        List<InstInfoPO> poList = instInfoMapper.selectForExport(
                procId, starterIds, startTime, endTime, offset, limit);
        if (poList == null) {
            return List.of();
        }
        return poList.stream()
                .map(this::toDomain)
                .collect(Collectors.toList());
    }

    /**
     * 插入流程实例。
     * <p>
     * 2 第 6 批：原 FreeFlowApplicationService / ProcessInstanceDraftService 直连
     * {@code instInfoMapper.insert}。领域模型转 PO 后原样插入，MP 默认策略
     * （id 为 null 时 ASSIGN_ID 生成、仅插入非 null 字段）不变。
     */
    @Override
    public int insert(InstInfo instInfo) {
        return instInfoMapper.insert(toPO(instInfo));
    }

    /**
     * 按 instId 更新状态。
     * <p>
     * 2 第 6 批：原 FreeFlowApplicationService 直连
     * {@code instInfoMapper.updateStatus}，两个参数原样转交。
     * <p>
     * 返回值由 void 改为 int（影响行数）。
     * 调用方原本无法判断实例是否存在、是否已被逻辑删除，只能在 Java 侧先查后写。
     */
    @Override
    public int updateStatus(String instId, Integer status) {
        return instInfoMapper.updateStatus(instId, status);
    }

    /**
     * 按发起人分页查询。
     * <p>
     * 2 第 6 批：原 FreeFlowApplicationService 直连
     * {@code instInfoMapper.selectByStarter}，三个参数原样转交。
     */
    @Override
    public List<InstInfo> findByStarter(String starter, int offset, int limit) {
        List<InstInfoPO> poList = instInfoMapper.selectByStarter(starter, offset, limit);
        if (poList == null) {
            return List.of();
        }
        return poList.stream()
                .map(this::toDomain)
                .collect(Collectors.toList());
    }

    /**
     * 按 instId 整记录更新。
     * <p>
     * 2 第 6 批：原 FreeFlowApplicationService 直连
     * {@code instInfoMapper.updateByInstId}，领域模型转 PO 后原样转交。
     */
    @Override
    public int updateByInstId(InstInfo instInfo) {
        return instInfoMapper.updateByInstId(toPO(instInfo));
    }

    /**
     * 按主键更新（MP updateById 语义，仅更新非 null 字段）。
     * <p>
     * 2 第 6 批：原 ProcessInstanceDraftService 直连
     * {@code instInfoMapper.updateById}，领域模型转 PO 后原样转交。
     */
    @Override
    public int updateById(InstInfo instInfo) {
        return instInfoMapper.updateById(toPO(instInfo));
    }

    /**
     * 按条件组合查询。
     * <p>
     * 2 第 6 批：原 ProcessInstanceQueryService 的 5 处 Wrapper 直连
     * （queryPage / queryMonitorPage / getSelectorDataInstList / getMyRelateInstList 两路）
     * 收敛到此。Wrapper 构建逐条对应迁移前各调用点的条件，MP 类型引用只能出现在本层。
     */
    @Override
    public List<InstInfo> findByCriteria(InstInfoQueryCriteria criteria) {
        if (criteria == null) {
            return List.of();
        }
        LambdaQueryWrapper<InstInfoPO> wrapper = buildCriteriaWrapper(criteria);
        List<InstInfoPO> poList;
        if (criteria.getLimit() > 0) {
            Page<InstInfoPO> page = instInfoMapper.selectPage(
                    new Page<>(criteria.getOffset() / criteria.getLimit() + 1, criteria.getLimit()),
                    wrapper);
            poList = page.getRecords();
        } else {
            poList = instInfoMapper.selectList(wrapper);
        }
        if (poList == null) {
            return List.of();
        }
        return poList.stream()
                .map(this::toDomain)
                .collect(Collectors.toList());
    }

    /**
     * 按条件组合统计（不含分页）。
     *
     * <p> 修复：COUNT 查询必须去掉 ORDER BY。
     * 原实现直接复用 {@link #buildCriteriaWrapper}，而它会按
     * {@code orderByStartimeDesc} 追加 {@code orderByDesc(startime)}。
     * {@code selectCount} 不像 {@code selectPage} 那样经过
     * PaginationInnerInterceptor 的 JSqlParser 优化（后者会自动剔除 ORDER BY），
     * 于是 wrapper 的 ORDER BY 被原样拼进 COUNT 语句：
     * {@code SELECT COUNT(*) AS total FROM fe_wf_inst_info WHERE ... ORDER BY start_time DESC}。
     *
     * <p>MySQL 对 {@code SELECT COUNT(*) ... ORDER BY col} 是宽容的（直接忽略排序），
     * 所以这个缺陷在 MySQL 期一直不暴露；PostgreSQL 把它当作聚合查询里
     * 引用了非分组列，直接报 42P01 之外的 42803：
     * 「字段 "fe_wf_inst_info.start_time" 必须出现在 GROUP BY 子句中或者在聚合函数中使用」。
     * 监控列表 {@code GET /workflow/monitor/page} 每次分页都会打这条 count，
     * 因此该接口在 PG 环境下 100% 失败（不是偶发）。
     *
     * <p>语义上也本就不该带排序：COUNT 不返回任何行，排序是纯粹的无效 SQL。
     */
    @Override
    public long countByCriteria(InstInfoQueryCriteria criteria) {
        if (criteria == null) {
            return 0;
        }
        // withOrder=false：见上方说明，COUNT 语句不允许携带 ORDER BY
        return instInfoMapper.selectCount(buildCriteriaWrapper(criteria, false));
    }

    /**
     * 按 procKey 查询单条（订阅/收藏场景）。
     * <p>
     * 2 第 6 批：原 SubscriptionApplicationService 直连
     * {@code instInfoMapper.selectByProcKey}，自定义 SQL 原样转发。
     */
    @Override
    public Optional<InstInfo> findOneByProcKey(String procKey) {
        if (procKey == null || procKey.isBlank()) {
            return Optional.empty();
        }
        return Optional.ofNullable(toDomain(instInfoMapper.selectByProcKey(procKey)));
    }

    /**
     * 柱状图：按流程定义统计实例数量。
     * <p>
     * 2 第 6 批：原 ProcessMonitorReportService 直连
     * {@code instInfoMapper.countGroupByProcDefForHistogram}，自定义 SQL 原样转发。
     */
    @Override
    public List<Map<String, Object>> countGroupByProcDefForHistogram(LocalDateTime startDate, LocalDateTime endDate, Integer limit) {
        return instInfoMapper.countGroupByProcDefForHistogram(startDate, endDate, limit);
    }

    /**
     * 饼图：按状态统计实例占比。
     * <p>
     * 2 第 6 批：原 ProcessMonitorReportService 直连
     * {@code instInfoMapper.countGroupByStatusForPieChart}，自定义 SQL 原样转发。
     */
    @Override
    public List<Map<String, Object>> countGroupByStatusForPieChart(LocalDateTime startDate, LocalDateTime endDate) {
        return instInfoMapper.countGroupByStatusForPieChart(startDate, endDate);
    }

    /**
     * 月度统计：按月统计工作数据。
     * <p>
     * 2 第 6 批：原 ProcessMonitorReportService 直连
     * {@code instInfoMapper.countMonthlyWorkData}，自定义 SQL 原样转发。
     */
    @Override
    public List<Map<String, Object>> countMonthlyWorkData(LocalDateTime startDate, LocalDateTime endDate) {
        return instInfoMapper.countMonthlyWorkData(startDate, endDate);
    }

    /**
     * 月度统计：按月统计已办理数量。
     * <p>
     * 2 第 6 批：原 ProcessMonitorReportService 直连
     * {@code instInfoMapper.countMonthlyHandledData}，自定义 SQL 原样转发。
     */
    @Override
    public List<Map<String, Object>> countMonthlyHandledData(LocalDateTime startDate, LocalDateTime endDate) {
        return instInfoMapper.countMonthlyHandledData(startDate, endDate);
    }

    /**
     * 按删除状态 + 发起时间区间查询（月度统计）。
     * <p>
     * 2 第 6 批：原 ProcessMonitorReportService.getMonthlyWorkData(year, month)
     * 里那段 Wrapper 收敛到此，条件逐条对应：{@code eq(delete_status) + ge/le(start_time)}，
     * 不加 del_flag、不排序，与迁移前 {@code selectList} 行为一致。
     */
    @Override
    public List<InstInfo> findByDeleteStatusAndStartimeBetween(Integer deleteStatus, LocalDateTime startFrom, LocalDateTime startTo) {
        LambdaQueryWrapper<InstInfoPO> wrapper = new LambdaQueryWrapper<InstInfoPO>()
                .eq(InstInfoPO::getDeleteStatus, deleteStatus)
                .ge(InstInfoPO::getStartime, startFrom)
                .le(InstInfoPO::getStartime, startTo);
        List<InstInfoPO> poList = instInfoMapper.selectList(wrapper);
        if (poList == null) {
            return List.of();
        }
        return poList.stream()
                .map(this::toDomain)
                .collect(Collectors.toList());
    }

    /**
     * 按「状态 IN 列表 + 删除状态」统计。
     * <p>
     * 2 第 6 批：原 ProcessInstanceStatisticsService 直连
     * {@code selectCount(in(status).eq(deleteStatus))}，条件逐条对应，不加 del_flag。
     */
    @Override
    public long countByStatusesAndDeleteStatus(List<Integer> statuses, Integer deleteStatus) {
        return instInfoMapper.selectCount(
                new LambdaQueryWrapper<InstInfoPO>()
                        .in(InstInfoPO::getStatus, statuses)
                        .eq(InstInfoPO::getDeleteStatus, deleteStatus)
        );
    }

    /**
     * 统计实例总数。
     * <p>
     * 2 第 6 批：原 ProcessCategoryApplicationService 直连
     * {@code instInfoMapper.countAll()}，自定义 SQL 原样转发。
     */
    @Override
    public long countAll() {
        return instInfoMapper.countAll();
    }

    /**
     * 统计某发起人的已办实例数。
     * <p>
     * 2 第 6 批：原 ProcessCategoryApplicationService 直连
     * {@code instInfoMapper.countDoneByStarter(me)}，自定义 SQL 原样转发。
     */
    @Override
    public long countDoneByStarter(String starter) {
        return instInfoMapper.countDoneByStarter(starter);
    }

    /**
     * 统计某发起人的待办实例数。
     * <p>
     * 2 第 6 批：原 ProcessCategoryApplicationService 直连
     * {@code instInfoMapper.countTodoByStarter(me)}，自定义 SQL 原样转发。
     */
    @Override
    public long countTodoByStarter(String starter) {
        return instInfoMapper.countTodoByStarter(starter);
    }

    /**
     * 按 procKey + 发起时间区间查询（startime 倒序）。
     * <p>
     * 2 第 6 批：原 ProcessMonitorApplicationService.getInstTypeDealList 直连
     * {@code LambdaQueryWrapper + selectList}，条件与排序逐字搬移：三个可选条件均「非空白才追加」，
     * 固定追加 {@code orderByDesc(start_time)}，不加 del_flag / delete_status 过滤。
     * <p>时间解析（{@link #parseDateTime(String)}）照搬迁移前该类的私有方法实现，
     * 包括「非空白但解析失败返回 null 时仍下发该侧条件」这条边界路径。
     */
    @Override
    public List<InstInfo> findByProcKeyAndStartimeOrderByStartimeDesc(String procKey, String startFrom, String startTo) {
        LambdaQueryWrapper<InstInfoPO> wrapper = new LambdaQueryWrapper<>();
        if (procKey != null && !procKey.isBlank()) {
            wrapper.eq(InstInfoPO::getProcKey, procKey);
        }
        if (startFrom != null && !startFrom.isBlank()) {
            wrapper.ge(InstInfoPO::getStartime, parseDateTime(startFrom));
        }
        if (startTo != null && !startTo.isBlank()) {
            wrapper.le(InstInfoPO::getStartime, parseDateTime(startTo));
        }
        wrapper.orderByDesc(InstInfoPO::getStartime);
        List<InstInfoPO> poList = instInfoMapper.selectList(wrapper);
        if (poList == null) {
            return List.of();
        }
        return poList.stream()
                .map(this::toDomain)
                .collect(Collectors.toList());
    }

    /**
     * 日期时间字符串解析（逐字照搬迁移前 ProcessMonitorApplicationService 的私有实现）。
     * <p>先试 {@code yyyy-MM-dd HH:mm:ss}，失败再试 {@code yyyy-MM-dd}，都失败返回 null
     * （调用方据此仍会下发带 null 值的条件，保持与迁移前一致）。
     */
    private static LocalDateTime parseDateTime(String dateTimeStr) {
        if (dateTimeStr == null || dateTimeStr.isBlank()) {
            return null;
        }
        try {
            return LocalDateTime.parse(dateTimeStr, DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
        } catch (Exception e) {
            try {
                return LocalDateTime.parse(dateTimeStr, DateTimeFormatter.ofPattern("yyyy-MM-dd"));
            } catch (Exception ex) {
                return null;
            }
        }
    }

    @Override
    public List<Map<String, Object>> countByMonthApplied(String me) {
        return instInfoMapper.countByMonthApplied(me);
    }

    @Override
    public List<Map<String, Object>> countByMonthHandled(String me) {
        return instInfoMapper.countByMonthHandled(me);
    }

    @Override
    public List<Map<String, Object>> countByMonthJingban(String me) {
        return instInfoMapper.countByMonthJingban(me);
    }

    @Override
    public List<Map<String, Object>> countByMonthZhuban(String me) {
        return instInfoMapper.countByMonthZhuban(me);
    }

    @Override
    public List<Map<String, Object>> countByStatusForPieChart(String me) {
        return instInfoMapper.countByStatusForPieChart(me);
    }

    /**
     * 7a：等价转发 {@code InstInfoMapper.countGroupByProcKey}。
     */
    @Override
    public List<Map<String, Object>> countGroupByProcKey() {
        return instInfoMapper.countGroupByProcKey();
    }

    /**
     * 7a：转发 {@code InstInfoMapper.countGroupByDept}。
     * <p>
     * 注意 Mapper 方法名为 {@code countGroupByDept}、端口方法名为 {@code countGroupByStarter}：
     * 二者指向同一条 SQL（{@code GROUP BY starter}），端口名按真实分组维度命名。
     */
    @Override
    public List<Map<String, Object>> countGroupByStarter() {
        return instInfoMapper.countGroupByDept();
    }

    /**
     * 7a：转发 {@code InstInfoMapper.countGroupByStarter}。
     * <p>
     * 注意 Mapper 方法名为 {@code countGroupByStarter}、端口方法名为
     * {@code countGroupByProcKeyOrdered}：该 SQL 实际按 {@code proc_key} 分组，
     * 端口名按真实分组维度命名。
     */
    @Override
    public List<Map<String, Object>> countGroupByProcKeyOrdered() {
        return instInfoMapper.countGroupByStarter();
    }

    // ==================== ：前端任务兼容接口下沉 ====================

    /**
     * 按发起人 + 关键词 + 流水号分页查询。
     * <p>
     * 原 {@code WorkflowTaskFrontendCompatController#myLaunch}（/task/my-launch）
     * 与 {@code #all}（/task/all 第 3 路）直连 {@code instInfoMapper.selectByStarterWithFilter}。
     * 自定义 SQL 原样转发，keyword/sn 的「非空白才追加」分支由 Mapper 的 {@code <if>} 承担，
     * 适配器不重复判断，避免两边条件集合不一致。
     */
    @Override
    public List<InstInfo> findByStarterWithFilter(String starter, String keyword, String sn, int offset, int limit) {
        List<InstInfoPO> poList = instInfoMapper.selectByStarterWithFilter(starter, keyword, sn, offset, limit);
        if (poList == null) {
            return List.of();
        }
        return poList.stream()
                .map(this::toDomain)
                .collect(Collectors.toList());
    }

    /**
     * 按发起人 + 关键词 + 流水号统计（条件口径与分页版一致，不含分页）。
     */
    @Override
    public long countByStarterWithFilter(String starter, String keyword, String sn) {
        return instInfoMapper.countByStarterWithFilter(starter, keyword, sn);
    }

    /**
     * 我发起的、流程 status===1 的实例数。
     */
    @Override
    public long countTodoByStarterStatus1(String starter) {
        return instInfoMapper.countTodoByStarterStatus1(starter);
    }

    /**
     * 个人「全部」tab 五路并集去重后 status=1 的实例数。
     * <p>
     * SQL 是 5 路 UNION ALL + 外层 DISTINCT 的长查询，整段由 Mapper 侧维护，
     * 适配器只做转发 —— 这类跨表口径一旦在 Java 侧拆开重写，很容易漏掉某一路的
     * del_flag 过滤，导致角标与列表行数不一致。
     */
    @Override
    public long countAllRunningByUserId(String userId) {
        return instInfoMapper.countAllRunningByUserId(userId);
    }

    /**
     * 用户已处理过但流程还在运行的实例数（DISTINCT 去重）。
     */
    @Override
    public long countDoneRunningByUserId(String userId) {
        return instInfoMapper.countDoneRunningByUserId(userId);
    }

    /**
     * 某表单下当前用户的待办数。
     */
    @Override
    public long countTodoByFormIdAndUserId(String formId, String userId) {
        return instInfoMapper.countTodoByFormIdAndUserId(formId, userId);
    }

    /**
     * 某表单下我发起的「运行中」实例数。
     */
    @Override
    public long countMyApplyRunningByFormId(String formId, String userId) {
        return instInfoMapper.countMyApplyRunningByFormId(formId, userId);
    }

    /**
     * 某表单下我已办理的「运行中」实例数。
     */
    @Override
    public long countDoneRunningByFormIdAndUserId(String formId, String userId) {
        return instInfoMapper.countDoneRunningByFormIdAndUserId(formId, userId);
    }

    /**
     * 某表单下抄送给我的「运行中」实例数。
     */
    @Override
    public long countCcToUserRunningByFormId(String formId, String userId) {
        return instInfoMapper.countCcToUserRunningByFormId(formId, userId);
    }

    /**
     * 某表单下我发起的抄送中「运行中」实例数。
     */
    @Override
    public long countCcFromUserRunningByFormId(String formId, String userId) {
        return instInfoMapper.countCcFromUserRunningByFormId(formId, userId);
    }

    /**
     * 查询条件翻译为 MP Wrapper。
     * <p>
     * 逐字段对应迁移前 ProcessInstanceQueryService 各调用点的条件：
     * 字符串非空才追加；keyword 走 name/sn 的 OR 分组；起止时间原样下发；
     * 排序开关由 {@code orderByStartimeDesc} 控制。
     *
     * @param withOrder 是否附带 ORDER BY。列表查询传 true，COUNT 查询必须传 false
     *                   （见 {@link #countByCriteria} 的说明：PG 会因聚合查询引用非分组列而报错）。
     */
    private LambdaQueryWrapper<InstInfoPO> buildCriteriaWrapper(InstInfoQueryCriteria c) {
        return buildCriteriaWrapper(c, true);
    }

    private LambdaQueryWrapper<InstInfoPO> buildCriteriaWrapper(InstInfoQueryCriteria c, boolean withOrder) {
        LambdaQueryWrapper<InstInfoPO> wrapper = new LambdaQueryWrapper<>();
        if (c.getInstId() != null && !c.getInstId().isBlank()) {
            wrapper.eq(InstInfoPO::getInstId, c.getInstId());
        }
        if (c.getProcKey() != null && !c.getProcKey().isBlank()) {
            wrapper.eq(InstInfoPO::getProcKey, c.getProcKey());
        }
        if (c.getProcId() != null && !c.getProcId().isBlank()) {
            wrapper.eq(InstInfoPO::getProcId, c.getProcId());
        }
        if (c.getProcIdPrefixes() != null && !c.getProcIdPrefixes().isEmpty()) {
            // 20261204-chenweihua：监控按分类过滤——实例 proc_id 是「定义key:版本:部署ID」形态
            // （如 model_xxx:1:55004），分类翻译出的是裸定义 key，必须按「key:」前缀匹配；
            // key 后面拼冒号可避免 model_1 / model_12 这类前缀包含关系误命中
            wrapper.and(w -> {
                for (String prefix : c.getProcIdPrefixes()) {
                    w.or().likeRight(InstInfoPO::getProcId, prefix + ":");
                }
            });
        }
        if (c.getName() != null && !c.getName().isBlank()) {
            wrapper.like(InstInfoPO::getName, c.getName());
        }
        if (c.getSn() != null && !c.getSn().isBlank()) {
            wrapper.like(InstInfoPO::getSn, c.getSn());
        }
        if (c.getKeyword() != null && !c.getKeyword().isBlank()) {
            wrapper.and(w -> w.like(InstInfoPO::getName, c.getKeyword())
                    .or().like(InstInfoPO::getSn, c.getKeyword()));
        }
        if (c.getStarter() != null && !c.getStarter().isBlank()) {
            wrapper.eq(InstInfoPO::getStarter, c.getStarter());
        }
        if (c.getStatus() != null) {
            wrapper.eq(InstInfoPO::getStatus, c.getStatus());
        }
        if (c.getStatuses() != null && !c.getStatuses().isEmpty()) {
            wrapper.in(InstInfoPO::getStatus, c.getStatuses());
        }
        if (c.getUrgency() != null && !c.getUrgency().isBlank()) {
            wrapper.eq(InstInfoPO::getUrgency, c.getUrgency());
        }
        if (c.getBusinessKey() != null && !c.getBusinessKey().isBlank()) {
            wrapper.eq(InstInfoPO::getBusinessKey, c.getBusinessKey());
        }
        if (c.getBusinessType() != null && !c.getBusinessType().isBlank()) {
            wrapper.eq(InstInfoPO::getBusinessType, c.getBusinessType());
        }
        if (c.getDeleteStatus() != null) {
            wrapper.eq(InstInfoPO::getDeleteStatus, c.getDeleteStatus());
        }
        if (c.getDelFlag() != null) {
            wrapper.eq(InstInfoPO::getDelFlag, c.getDelFlag());
        }
        if (c.getInstIds() != null && !c.getInstIds().isEmpty()) {
            wrapper.in(InstInfoPO::getInstId, c.getInstIds());
        }
        if (c.getStartimeFrom() != null && !c.getStartimeFrom().isBlank()) {
            wrapper.ge(InstInfoPO::getStartime, c.getStartimeFrom());
        }
        if (c.getStartimeTo() != null && !c.getStartimeTo().isBlank()) {
            wrapper.le(InstInfoPO::getStartime, c.getStartimeTo());
        }
        // AD-002 第六批：ProcessInfoApplicationService 迁移新增条件（null 默认不追加，既有调用方不受影响）
        if (c.getStatusNe() != null) {
            wrapper.ne(InstInfoPO::getStatus, c.getStatusNe());
        }
        if (c.getProcIds() != null && !c.getProcIds().isEmpty()) {
            wrapper.in(InstInfoPO::getProcId, c.getProcIds());
        }
        if (c.getStartimeGe() != null) {
            wrapper.ge(InstInfoPO::getStartime, c.getStartimeGe());
        }
        if (c.getStartimeLt() != null) {
            wrapper.lt(InstInfoPO::getStartime, c.getStartimeLt());
        }
        if (withOrder && c.isOrderByStartimeDesc()) {
            wrapper.orderByDesc(InstInfoPO::getStartime);
        }
        return wrapper;
    }

    /**
     * PO 转领域模型（搜索场景）。
     * <p>
     * 历史上 toDomain 漏映射 startime/updateTime，搜索路径需在此补齐；现 toDomain 已映射
     * 这两个字段（updateTime 漏映射已修复），本方法与 toDomain 完全等价，保留仅为搜索路径命名清晰。
     */
    private InstInfo toSearchDomain(InstInfoPO po) {
        return toDomain(po);
    }

    /**
     * PO 转领域模型
     * 
     * 开发时间：2026-09-05
     * 作者：chenweihua
     * 更新：添加业务字段映射（urgency/businessType/businessKey/formId/frmVer/taskid）
     * 更新： 第 6 批 追加 processName/num/holdUpStatus/timeOutStatus 映射
     *       （FreeFlow/草稿/监控列表路径需要，字段名与 PO 逐字一致）
     * 更新： 第 6 批 追加 workNameExpression/stepFormInfo/excel 地址字段/stepid/tenantId 映射
     *       （ProcessInstanceQueryService 的 VO 字段集与旧 PO→VO 映射逐字对齐）
     * 更新：补齐 updateTime 映射——原 toDomain 漏映射致 ProcessInstanceQueryService:440
     *       vo.updateTime 恒 null。写回侧无漂移：InstInfoPO 无 FieldFill 且不继承 BaseEntity，
     *       MP 自动填充不生效；updateByInstId 的 COALESCE(updateTime,CURRENT_TIMESTAMP) 唯一
     *       经本适配器的调用方 cancelFreeFlow 写前显式 setUpdateTime(now)；updateById 读改写
     *       调用方要么显式 setUpdateTime(now)，要么（UrgencyApplicationService）原值回写
     *       （写回值=读到的值，行终态不变）；insert 路径均为新建对象不经 toDomain。
     * 说明：将 InstInfoPO 转换为 InstInfo 领域模型，包含所有业务字段
     */
    private InstInfo toDomain(InstInfoPO po) {
        if (po == null) {
            return null;
        }
        return InstInfo.builder()
                .id(po.getId())
                .instId(po.getInstId())
                .name(po.getName())
                .processName(po.getProcessName())
                .sn(po.getSn())
                .startime(po.getStartime())
                .starter(po.getStarter())
                .status(po.getStatus())
                .deleteStatus(po.getDeleteStatus())
                .delFlag(po.getDelFlag())
                .procId(po.getProcId())
                .procKey(po.getProcKey())
                .modelid(po.getModelid())
                .currentStepId(po.getCurrentStepId())
                .currentStepName(po.getCurrentStepName())
                .createTime(po.getCreateTime())
                .updateTime(po.getUpdateTime())
                .urgency(po.getUrgency())
                .urgencyName(po.getUrgencyName())
                .num(po.getNum())
                .holdUpStatus(po.getHoldUpStatus())
                .timeOutStatus(po.getTimeOutStatus())
                .businessType(po.getBusinessType())
                .businessKey(po.getBusinessKey())
                .formId(po.getFormId())
                .frmVer(po.getFrmVer())
                .taskid(po.getTaskid())
                .procVersion(po.getProcVersion())
                .procDefinitionDbId(po.getProcDefinitionDbId())
                .snapshotStepSettings(po.getSnapshotStepSettings())
                .snapshotFormConfig(po.getSnapshotFormConfig())
                .snapshotButtonConfig(po.getSnapshotButtonConfig())
                .snapshotParticipantRules(po.getSnapshotParticipantRules())
                .snapshotTimingRules(po.getSnapshotTimingRules())
                .snapshotGuideConfig(po.getSnapshotGuideConfig())
                .bpmnXmlSnapshot(po.getBpmnXmlSnapshot())
                .snapshotHash(po.getSnapshotHash())
                .workNameExpression(po.getWorkNameExpression())
                .stepFormInfo(po.getStepFormInfo())
                .excelTotalAddress(po.getExcelTotalAddress())
                .excelMonthAddress(po.getExcelMonthAddress())
                .stepid(po.getStepid())
                .tenantId(po.getTenantId())
                .build();
    }

    /**
     * 领域模型转持久化对象（写路径：insert / updateByInstId / updateById）。
     * <p>
     * 2 第 6 批新增：手写逐字段互转，禁反射/BeanUtils。
     * 字段集对齐旧代码"service 直接构造/修改 PO"时实际触及的列，
     * 未映射的列（work_name_expression / step_form_info / excel_* / tenant_id 等）
     * 保持 null，与旧 PO 直连时这些列不被 SET 的行为一致。
     */
    private InstInfoPO toPO(InstInfo info) {
        if (info == null) {
            return null;
        }
        InstInfoPO po = new InstInfoPO();
        po.setId(info.getId());
        po.setInstId(info.getInstId());
        po.setName(info.getName());
        po.setProcessName(info.getProcessName());
        po.setSn(info.getSn());
        po.setStartime(info.getStartime());
        po.setStarter(info.getStarter());
        po.setUrgency(info.getUrgency());
        po.setUrgencyName(info.getUrgencyName());
        po.setNum(info.getNum());
        po.setStatus(info.getStatus());
        po.setHoldUpStatus(info.getHoldUpStatus());
        po.setTimeOutStatus(info.getTimeOutStatus());
        po.setDeleteStatus(info.getDeleteStatus());
        po.setProcId(info.getProcId());
        po.setProcKey(info.getProcKey());
        po.setModelid(info.getModelid());
        po.setCurrentStepId(info.getCurrentStepId());
        po.setCurrentStepName(info.getCurrentStepName());
        po.setTaskid(info.getTaskid());
        po.setBusinessKey(info.getBusinessKey());
        po.setBusinessType(info.getBusinessType());
        po.setFormId(info.getFormId());
        po.setFrmVer(info.getFrmVer());
        po.setCreateTime(info.getCreateTime());
        po.setUpdateTime(info.getUpdateTime());
        po.setDelFlag(info.getDelFlag());
        // 随领域字段一并补上写路径。
        // updateById 的默认 FieldStrategy.NOT_NULL 语义不变——procVersion 为 null 时不进 UPDATE 语句，
        // 与本方法其余字段的历史行为一致，不会误清空已有值。
        po.setProcVersion(info.getProcVersion());
        // 20261212-chenweihua：AD-002 第六批补齐。StartStep 启动快照要把 version 表主键
        // 冻结进 proc_definition_db_id，此前 toPO 漏映射会让该列永远写不进去（读侧 toDomain
        // 有映射、写侧没有，读写不对称）。既有写调用方逐一核验均为无操作：
        // 草稿/紧急程度/自由流程取消都是「读全行→改个别字段→回写」，本列原值回写；
        // 快照服务与两条 insert 路径从不设置本字段（null 不进 SET），行为零变化。
        po.setProcDefinitionDbId(info.getProcDefinitionDbId());
        // 快照字段此前在 toPO 中被整体遗漏，导致
        // ProcessInstanceSnapshotService 日志打印"已首次写入"，实际 UPDATE 语句里根本没有这些列，
        // fe_wf_inst_info.snapshot_* 恒为 NULL（StepSelector 取不到默认办理人、审批不弹窗失效、
        // 在途实例配置无法冻结）。这里补齐读/写对称的全部快照列。
        po.setSnapshotStepSettings(info.getSnapshotStepSettings());
        po.setSnapshotFormConfig(info.getSnapshotFormConfig());
        po.setSnapshotButtonConfig(info.getSnapshotButtonConfig());
        po.setSnapshotParticipantRules(info.getSnapshotParticipantRules());
        po.setSnapshotTimingRules(info.getSnapshotTimingRules());
        po.setSnapshotGuideConfig(info.getSnapshotGuideConfig());
        po.setBpmnXmlSnapshot(info.getBpmnXmlSnapshot());
        po.setSnapshotHash(info.getSnapshotHash());
        return po;
    }

    // ==================== AD-002 第五批新增（ProcessInstancePurgeService 注入端口化，薄委托） ====================

    /** {@inheritDoc} 单参原样转交自定义 SQL，返回值不做加工。 */
    @Override
    public int physicalDeleteByInstId(String instId) {
        return instInfoMapper.physicalDeleteByInstId(instId);
    }

    // ==================== AD-002 第六批新增（ProcessInfoApplicationService 注入端口化，薄委托） ====================

    /** {@inheritDoc} 两参原样转交自定义 SQL，影响行数不做加工。 */
    @Override
    public int updateUrgency(String instId, String urgency) {
        return instInfoMapper.updateUrgency(instId, urgency);
    }

    /** {@inheritDoc} 两参原样转交自定义 SQL，影响行数不做加工。 */
    @Override
    public int updateWorkName(String instId, String workName) {
        return instInfoMapper.updateWorkName(instId, workName);
    }

    /**
     * {@inheritDoc}
     * <p>20261212-chenweihua：Wrapper 逐字搬移迁移前 getRelatedInstList 的条件——
     * 四个条件均无条件追加（含 null 入参），startime 倒序 + last("LIMIT 20")，
     * selectList 语义（非 selectPage，不下发 COUNT）。
     */
    @Override
    public List<InstInfo> findRelatedInstList(String starter, String procId, String excludeInstId) {
        LambdaQueryWrapper<InstInfoPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(InstInfoPO::getStarter, starter)
                .eq(InstInfoPO::getProcId, procId)
                .eq(InstInfoPO::getDeleteStatus, 0)
                .ne(InstInfoPO::getInstId, excludeInstId)
                .orderByDesc(InstInfoPO::getStartime)
                .last("LIMIT 20");
        List<InstInfoPO> poList = instInfoMapper.selectList(wrapper);
        if (poList == null) {
            return List.of();
        }
        return poList.stream().map(this::toDomain).collect(Collectors.toList());
    }
    // ==================== AD-002 第八批新增（TaskNextStep/ProcessAdvanced/Model 注入端口化，薄委托） ====================

    /** {@inheritDoc} 自定义 SQL 原样转交，返回值不做加工。 */
    @Override
    public long countActiveByModelKey(String modelKey) {
        return instInfoMapper.countActiveByModelKey(modelKey);
    }

    /** {@inheritDoc} 自定义 SQL 原样转交，返回值不做加工。 */
    @Override
    public long countHistoricalByModelKey(String modelKey) {
        return instInfoMapper.countHistoricalByModelKey(modelKey);
    }

    /** {@inheritDoc} 自定义 SQL 原样转交，返回值不做加工。 */
    @Override
    public java.util.List<String> listInstIdsByProcKey(String procKey) {
        return instInfoMapper.selectInstIdsByProcKey(procKey);
    }

    /** {@inheritDoc} 自定义 SQL 原样转交，删除行数不做加工（调用方用于日志）。 */
    @Override
    public int physicalDeleteByProcKey(String procKey) {
        return instInfoMapper.physicalDeleteByProcKey(procKey);
    }

    /**
     * {@inheritDoc}
     * <p>Wrapper 逐字沿用迁移前 ModelApplicationService.getKbSet/getCountFlow/
     * getCountFlowByType 的直拼：eq(deleteStatus,0) + eq(status,?)，条件顺序不变，
     * 不加 del_flag 等任何额外条件。
     */
    @Override
    public long countNotDeletedByStatus(Integer status) {
        return instInfoMapper.selectCount(
                Wrappers.<InstInfoPO>lambdaQuery()
                        .eq(InstInfoPO::getDeleteStatus, 0)
                        .eq(InstInfoPO::getStatus, status)
        );
    }

    // ==================== AD-002 第十二批新增（AdvancedStatistics/ProcessApplication 注入端口化，薄委托） ====================

    /** {@inheritDoc} 自定义 SQL 原样转交（含多条 TooManyResults 语义），空白入参保持直调口径。 */
    @Override
    public Optional<InstInfo> findFirstByProcKey(String procKey) {
        return Optional.ofNullable(toDomain(instInfoMapper.selectByProcKey(procKey)));
    }

    /** {@inheritDoc} XML SQL 原样转交，不追加过滤。 */
    @Override
    public List<InstInfo> findByStarterAndStatus(String starter, Integer status, int offset, int limit) {
        List<InstInfoPO> poList = instInfoMapper.selectByStarterAndStatus(starter, status, offset, limit);
        if (poList == null) {
            return List.of();
        }
        return poList.stream().map(this::toDomain).collect(Collectors.toList());
    }

    /** {@inheritDoc} 自定义 SQL 原样转交，返回值不做加工。 */
    @Override
    public long countByStarter(String starter) {
        return instInfoMapper.countByStarter(starter);
    }

    /** {@inheritDoc} 自定义 SQL 原样转交，返回值不做加工。 */
    @Override
    public long countByStarterAndStatus(String starter, Integer status) {
        return instInfoMapper.countByStarterAndStatus(starter, status);
    }

    /** {@inheritDoc} 自定义 SQL 原样转交，行 Map 键名 procId/count 与别名双引号口径一并保留。 */
    @Override
    public List<Map<String, Object>> countGroupByProcId() {
        List<Map<String, Object>> rows = instInfoMapper.countGroupByProcId();
        return rows == null ? List.of() : rows;
    }

    // ==================== AD-002 第十三批新增（ProcessInstanceManagementService 注入端口化） ====================

    /** {@inheritDoc} 同人重复双条件为历史写法，按「口径逐字一致」原则原样保留，不顺手去重。 */
    @Override
    public List<InstInfo> findMyRelatePage(String userId, String keyword, int page, int size) {
        var wrapper = new LambdaQueryWrapper<InstInfoPO>();
        wrapper.and(w -> w
                .eq(InstInfoPO::getStarter, userId)
                .or()
                .eq(InstInfoPO::getStarter, userId)
        );
        wrapper.eq(InstInfoPO::getDeleteStatus, 0);

        if (keyword != null && !keyword.isBlank()) {
            wrapper.and(w -> w.like(InstInfoPO::getName, keyword)
                    .or()
                    .like(InstInfoPO::getSn, keyword));
        }

        wrapper.orderByDesc(InstInfoPO::getStartime);

        return instInfoMapper.selectPage(
                new Page<>(page, size),
                wrapper
        ).getRecords().stream().map(this::toDomain).collect(Collectors.toList());
    }

    /**
     * {@inheritDoc} 逐字平移迁移前 application 层的 MP delete 调用：同样的 Wrapper 条件构造、
     * 同样的 {@code instInfoMapper.delete(wrapper)}，因此全局逻辑删除配置的生效结果与迁移前一致。
     */
    @Override
    public int deleteByInstId(String instId) {
        return instInfoMapper.delete(
                new LambdaQueryWrapper<InstInfoPO>().eq(InstInfoPO::getInstId, instId)
        );
    }
}
