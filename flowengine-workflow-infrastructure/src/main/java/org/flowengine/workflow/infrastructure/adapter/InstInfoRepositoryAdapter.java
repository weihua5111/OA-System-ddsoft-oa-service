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
 * @author 陈伟华
 * @date 2026-09-04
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
     * 20261013-A0-2：条件逐条等价于原 GlobalSearchApplicationService 里那段 Wrapper——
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
     * 20261014-A0-2 第 6 批：原 DocumentProcessingService 直连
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
     * 20261014-A0-2 第 6 批：原 DocumentProcessingService / FreeFlowApplicationService 直连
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
     * 插入流程实例。
     * <p>
     * 20261014-A0-2 第 6 批：原 FreeFlowApplicationService / ProcessInstanceDraftService 直连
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
     * 20261014-A0-2 第 6 批：原 FreeFlowApplicationService 直连
     * {@code instInfoMapper.updateStatus}，两个参数原样转交。
     * <p>
     * 20261015-chenweihua：返回值由 void 改为 int（影响行数）。
     * 调用方原本无法判断实例是否存在、是否已被逻辑删除，只能在 Java 侧先查后写。
     */
    @Override
    public int updateStatus(String instId, Integer status) {
        return instInfoMapper.updateStatus(instId, status);
    }

    /**
     * 按发起人分页查询。
     * <p>
     * 20261014-A0-2 第 6 批：原 FreeFlowApplicationService 直连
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
     * 20261014-A0-2 第 6 批：原 FreeFlowApplicationService 直连
     * {@code instInfoMapper.updateByInstId}，领域模型转 PO 后原样转交。
     */
    @Override
    public int updateByInstId(InstInfo instInfo) {
        return instInfoMapper.updateByInstId(toPO(instInfo));
    }

    /**
     * 按主键更新（MP updateById 语义，仅更新非 null 字段）。
     * <p>
     * 20261014-A0-2 第 6 批：原 ProcessInstanceDraftService 直连
     * {@code instInfoMapper.updateById}，领域模型转 PO 后原样转交。
     */
    @Override
    public int updateById(InstInfo instInfo) {
        return instInfoMapper.updateById(toPO(instInfo));
    }

    /**
     * 按条件组合查询。
     * <p>
     * 20261014-A0-2 第 6 批：原 ProcessInstanceQueryService 的 5 处 Wrapper 直连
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
     */
    @Override
    public long countByCriteria(InstInfoQueryCriteria criteria) {
        if (criteria == null) {
            return 0;
        }
        return instInfoMapper.selectCount(buildCriteriaWrapper(criteria));
    }

    /**
     * 按 procKey 查询单条（订阅/收藏场景）。
     * <p>
     * 20261014-A0-2 第 6 批：原 SubscriptionApplicationService 直连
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
     * 20261014-A0-2 第 6 批：原 ProcessMonitorReportService 直连
     * {@code instInfoMapper.countGroupByProcDefForHistogram}，自定义 SQL 原样转发。
     */
    @Override
    public List<Map<String, Object>> countGroupByProcDefForHistogram(LocalDateTime startDate, LocalDateTime endDate, Integer limit) {
        return instInfoMapper.countGroupByProcDefForHistogram(startDate, endDate, limit);
    }

    /**
     * 饼图：按状态统计实例占比。
     * <p>
     * 20261014-A0-2 第 6 批：原 ProcessMonitorReportService 直连
     * {@code instInfoMapper.countGroupByStatusForPieChart}，自定义 SQL 原样转发。
     */
    @Override
    public List<Map<String, Object>> countGroupByStatusForPieChart(LocalDateTime startDate, LocalDateTime endDate) {
        return instInfoMapper.countGroupByStatusForPieChart(startDate, endDate);
    }

    /**
     * 月度统计：按月统计工作数据。
     * <p>
     * 20261014-A0-2 第 6 批：原 ProcessMonitorReportService 直连
     * {@code instInfoMapper.countMonthlyWorkData}，自定义 SQL 原样转发。
     */
    @Override
    public List<Map<String, Object>> countMonthlyWorkData(LocalDateTime startDate, LocalDateTime endDate) {
        return instInfoMapper.countMonthlyWorkData(startDate, endDate);
    }

    /**
     * 月度统计：按月统计已办理数量。
     * <p>
     * 20261014-A0-2 第 6 批：原 ProcessMonitorReportService 直连
     * {@code instInfoMapper.countMonthlyHandledData}，自定义 SQL 原样转发。
     */
    @Override
    public List<Map<String, Object>> countMonthlyHandledData(LocalDateTime startDate, LocalDateTime endDate) {
        return instInfoMapper.countMonthlyHandledData(startDate, endDate);
    }

    /**
     * 按删除状态 + 发起时间区间查询（月度统计）。
     * <p>
     * 20261014-A0-2 第 6 批：原 ProcessMonitorReportService.getMonthlyWorkData(year, month)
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
     * 20261014-A0-2 第 6 批：原 ProcessInstanceStatisticsService 直连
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
     * 20261014-A0-2 第 6 批：原 ProcessCategoryApplicationService 直连
     * {@code instInfoMapper.countAll()}，自定义 SQL 原样转发。
     */
    @Override
    public long countAll() {
        return instInfoMapper.countAll();
    }

    /**
     * 统计某发起人的已办实例数。
     * <p>
     * 20261014-A0-2 第 6 批：原 ProcessCategoryApplicationService 直连
     * {@code instInfoMapper.countDoneByStarter(me)}，自定义 SQL 原样转发。
     */
    @Override
    public long countDoneByStarter(String starter) {
        return instInfoMapper.countDoneByStarter(starter);
    }

    /**
     * 统计某发起人的待办实例数。
     * <p>
     * 20261014-A0-2 第 6 批：原 ProcessCategoryApplicationService 直连
     * {@code instInfoMapper.countTodoByStarter(me)}，自定义 SQL 原样转发。
     */
    @Override
    public long countTodoByStarter(String starter) {
        return instInfoMapper.countTodoByStarter(starter);
    }

    /**
     * 按 procKey + 发起时间区间查询（startime 倒序）。
     * <p>
     * 20261014-A0-2 第 6 批：原 ProcessMonitorApplicationService.getInstTypeDealList 直连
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
     * 查询条件翻译为 MP Wrapper。
     * <p>
     * 逐字段对应迁移前 ProcessInstanceQueryService 各调用点的条件：
     * 字符串非空才追加；keyword 走 name/sn 的 OR 分组；起止时间原样下发；
     * 排序开关由 {@code orderByStartimeDesc} 控制。
     */
    private LambdaQueryWrapper<InstInfoPO> buildCriteriaWrapper(InstInfoQueryCriteria c) {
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
        if (c.isOrderByStartimeDesc()) {
            wrapper.orderByDesc(InstInfoPO::getStartime);
        }
        return wrapper;
    }

    /**
     * PO 转领域模型（搜索场景）——在 {@link #toDomain(InstInfoPO)} 之上补齐发起/更新时间。
     * <p>
     * 20261013-A0-2：全局搜索结果项要展示 start_time 与 update_time，而这两个字段此前只有
     * 搜索路径需要，故不改动既有 toDomain 的字段集合，只在这里补两个字段，避免影响其它调用方。
     */
    private InstInfo toSearchDomain(InstInfoPO po) {
        InstInfo domain = toDomain(po);
        if (domain == null) {
            return null;
        }
        domain.setStartime(po.getStartime());
        domain.setUpdateTime(po.getUpdateTime());
        return domain;
    }

    /**
     * PO 转领域模型
     * 
     * 开发时间：2026-09-05
     * 作者：chenweihua
     * 更新：添加业务字段映射（urgency/businessType/businessKey/formId/frmVer/taskid）
     * 更新：20261014-A0-2 第 6 批 追加 processName/num/holdUpStatus/timeOutStatus 映射
     *       （FreeFlow/草稿/监控列表路径需要，字段名与 PO 逐字一致）
     * 更新：20261014-A0-2 第 6 批 追加 workNameExpression/stepFormInfo/excel 地址字段/stepid/tenantId 映射
     *       （ProcessInstanceQueryService 的 VO 字段集与旧 PO→VO 映射逐字对齐）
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
                .urgency(po.getUrgency())
                .num(po.getNum())
                .holdUpStatus(po.getHoldUpStatus())
                .timeOutStatus(po.getTimeOutStatus())
                .businessType(po.getBusinessType())
                .businessKey(po.getBusinessKey())
                .formId(po.getFormId())
                .frmVer(po.getFrmVer())
                .taskid(po.getTaskid())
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
     * 20261014-A0-2 第 6 批新增：手写逐字段互转，禁反射/BeanUtils。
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
        return po;
    }
}
