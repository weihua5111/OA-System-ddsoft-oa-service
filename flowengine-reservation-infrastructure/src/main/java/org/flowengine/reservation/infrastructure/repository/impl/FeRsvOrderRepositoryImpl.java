package org.flowengine.reservation.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.reservation.domain.common.PageResult;
import org.flowengine.reservation.domain.entity.FeRsvOrder;
import org.flowengine.reservation.domain.entity.FeRsvOrderResource;
import org.flowengine.reservation.domain.entity.FeRsvOrderSlot;
import org.flowengine.reservation.domain.enums.OrderStatusEnum;
import org.flowengine.reservation.domain.repository.FeRsvOrderRepository;
import org.flowengine.reservation.domain.valueobject.DeptStatRow;
import org.flowengine.reservation.domain.valueobject.OrderPageQuery;
import org.flowengine.reservation.infrastructure.mapper.FeRsvOrderMapper;
import org.flowengine.reservation.infrastructure.mapper.FeRsvOrderResourceMapper;
import org.flowengine.reservation.infrastructure.mapper.FeRsvOrderSlotMapper;
import org.flowengine.reservation.infrastructure.mapper.RsvDeptStatMapper;
import org.flowengine.reservation.infrastructure.support.OrderDataScopeSupport;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.flowengine.reservation.infrastructure.persistence.converter.FeRsvOrderConverter;
import org.flowengine.reservation.infrastructure.persistence.converter.FeRsvOrderSlotConverter;
import org.flowengine.reservation.infrastructure.persistence.converter.FeRsvOrderResourceConverter;
import org.flowengine.reservation.infrastructure.persistence.FeRsvOrderResourcePO;
import org.flowengine.reservation.infrastructure.persistence.FeRsvOrderSlotPO;
import org.flowengine.reservation.infrastructure.persistence.FeRsvOrderPO;

/**
 * 预约单仓储实现。
 * 20261007-chenweihua：与门户仓储同一套约定——显式 del_flag 条件、显式逻辑删除，
 * 不依赖 @TableLogic（本项目手工创建 SqlSessionFactory，全局逻辑删除配置未必生效）。
 *
 * <p>状态更新一律走 {@link #updateStatus} 的条件更新（status + version 双谓词）。
 * 这里绝不用 {@code updateById}：那会把「并发下后写覆盖先写」这个隐患藏起来，
 * 表现为两个人都点了受理、都收到成功提示，但轨迹只有一条。
 */
@Slf4j
@Repository
@RequiredArgsConstructor
public class FeRsvOrderRepositoryImpl implements FeRsvOrderRepository {

    private final FeRsvOrderMapper orderMapper;
    private final FeRsvOrderSlotMapper slotMapper;
    private final FeRsvOrderResourceMapper resourceMapper;
    private final OrderDataScopeSupport dataScopeSupport;
    private final RsvDeptStatMapper deptStatMapper;

    private static final String NOT_DELETED = "0";

    /**
     * 单批次处理上限。
     * 20261007-chenweihua：定时任务与批量接口必须带上限，否则一次把几十万行拉进内存，
     * 表现为定时任务执行到一半 OOM 且没有任何一条被处理（事务回滚）。
     */
    private static final int MAX_BATCH = 500;

    @Override
    public FeRsvOrder selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FeRsvOrderPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvOrderPO::getId, id).eq(FeRsvOrderPO::getDelFlag, NOT_DELETED).last("LIMIT 1");
        return FeRsvOrderConverter.toDomain(orderMapper.selectOne(wrapper));
    }

    @Override
    public List<FeRsvOrder> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        LambdaQueryWrapper<FeRsvOrderPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(FeRsvOrderPO::getId, ids).eq(FeRsvOrderPO::getDelFlag, NOT_DELETED);
        return orderMapper.selectList(wrapper).stream().map(FeRsvOrderConverter::toDomain).toList();
    }

    @Override
    public FeRsvOrder selectForUpdate(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FeRsvOrderPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvOrderPO::getId, id).eq(FeRsvOrderPO::getDelFlag, NOT_DELETED).last("LIMIT 1 FOR UPDATE");
        return FeRsvOrderConverter.toDomain(orderMapper.selectOne(wrapper));
    }

    @Override
    public FeRsvOrder selectByOrderNo(String orderNo) {
        if (StringUtils.isBlank(orderNo)) {
            return null;
        }
        LambdaQueryWrapper<FeRsvOrderPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvOrderPO::getOrderNo, orderNo.trim())
            .eq(FeRsvOrderPO::getDelFlag, NOT_DELETED)
            .last("LIMIT 1");
        return FeRsvOrderConverter.toDomain(orderMapper.selectOne(wrapper));
    }

    @Override
    public PageResult<FeRsvOrder> selectPage(OrderPageQuery query, int pageNum, int pageSize) {
        // 20261007 联调修复：count 与 list 必须用两个 wrapper——原实现把 orderBy 挂在 count
        // 用的 wrapper 上，PG 严格模式下生成 SELECT COUNT(*) ... ORDER BY create_time
        // 直接报「必须出现在 GROUP BY 子句中」（MySQL 宽松模式掩盖了这个问题）。
        LambdaQueryWrapper<FeRsvOrderPO> countWrapper = new LambdaQueryWrapper<>();
        countWrapper.eq(FeRsvOrderPO::getDelFlag, NOT_DELETED);
        applyQuery(countWrapper, query);
        long total = orderMapper.selectCount(countWrapper);
        if (total == 0L) {
            return PageResult.empty(pageNum, pageSize);
        }
        LambdaQueryWrapper<FeRsvOrderPO> listWrapper = new LambdaQueryWrapper<>();
        listWrapper.eq(FeRsvOrderPO::getDelFlag, NOT_DELETED);
        applyQuery(listWrapper, query);
        listWrapper.orderByDesc(FeRsvOrderPO::getCreateTime)
            .last("LIMIT " + pageSize + " OFFSET " + (pageNum - 1) * pageSize);
        return PageResult.of(orderMapper.selectList(listWrapper).stream().map(FeRsvOrderConverter::toDomain).toList(), total, pageNum, pageSize);
    }

    @Override
    public int updateStatus(Long id, String expectStatus, int expectVersion, String newStatus, int newStep) {
        LambdaUpdateWrapper<FeRsvOrderPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeRsvOrderPO::getId, id)
            .eq(FeRsvOrderPO::getStatus, expectStatus)
            .eq(FeRsvOrderPO::getVersion, expectVersion)
            .eq(FeRsvOrderPO::getDelFlag, NOT_DELETED)
            .set(FeRsvOrderPO::getStatus, newStatus)
            .set(FeRsvOrderPO::getCurrentStep, newStep)
            .set(FeRsvOrderPO::getVersion, expectVersion + 1)
            .set(FeRsvOrderPO::getUpdateTime, LocalDateTime.now());
        return orderMapper.update(FeRsvOrderConverter.toPO(null), wrapper);
    }

    @Override
    public int update(FeRsvOrder order) {
        LambdaUpdateWrapper<FeRsvOrderPO> wrapper = new LambdaUpdateWrapper<>();
        // 20261007-联调修复：update_time 交给 InjectionMetaObjectHandler.updateFill 填充，
        // 这里再 .set(update_time) 会与实体填充各赋一次，PG 报「对同一列进行了多次分配」
        wrapper.eq(FeRsvOrderPO::getId, order.getId())
            .eq(FeRsvOrderPO::getDelFlag, NOT_DELETED);
        return orderMapper.update(FeRsvOrderConverter.toPO(order), wrapper);
    }

    @Override
    public int insert(FeRsvOrder order) {
        return orderMapper.insert(FeRsvOrderConverter.toPO(order));
    }

    @Override
    public List<FeRsvOrderSlot> listSlots(Long orderId) {
        LambdaQueryWrapper<FeRsvOrderSlotPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvOrderSlotPO::getOrderId, orderId);
        return slotMapper.selectList(wrapper).stream().map(FeRsvOrderSlotConverter::toDomain).toList();
    }

    @Override
    public int insertSlots(List<FeRsvOrderSlot> slots) {
        if (slots == null || slots.isEmpty()) {
            return 0;
        }
        int rows = 0;
        for (FeRsvOrderSlot slot : slots) {
            rows += slotMapper.insert(FeRsvOrderSlotConverter.toPO(slot));
        }
        return rows;
    }

    @Override
    public int deleteSlots(Long orderId) {
        LambdaQueryWrapper<FeRsvOrderSlotPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvOrderSlotPO::getOrderId, orderId);
        return slotMapper.delete(wrapper);
    }

    @Override
    public List<FeRsvOrderResource> listResources(Long orderId) {
        LambdaQueryWrapper<FeRsvOrderResourcePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvOrderResourcePO::getOrderId, orderId);
        return resourceMapper.selectList(wrapper).stream().map(FeRsvOrderResourceConverter::toDomain).toList();
    }

    @Override
    public int insertResources(List<FeRsvOrderResource> resources) {
        if (resources == null || resources.isEmpty()) {
            return 0;
        }
        int rows = 0;
        for (FeRsvOrderResource resource : resources) {
            rows += resourceMapper.insert(FeRsvOrderResourceConverter.toPO(resource));
        }
        return rows;
    }

    @Override
    public int deleteResources(Long orderId) {
        LambdaQueryWrapper<FeRsvOrderResourcePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvOrderResourcePO::getOrderId, orderId);
        return resourceMapper.delete(wrapper);
    }

    @Override
    public long countByApplicant(Long userId, Long serviceId, LocalDateTime from, LocalDateTime to,
                                 List<String> statuses) {
        if (userId == null) {
            return 0L;
        }
        LambdaQueryWrapper<FeRsvOrderPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvOrderPO::getApplicantUserId, userId)
            .eq(FeRsvOrderPO::getDelFlag, NOT_DELETED)
            .eq(serviceId != null, FeRsvOrderPO::getServiceId, serviceId)
            .ge(from != null, FeRsvOrderPO::getStartTime, from)
            .le(to != null, FeRsvOrderPO::getStartTime, to)
            .in(statuses != null && !statuses.isEmpty(), FeRsvOrderPO::getStatus, statuses);
        return orderMapper.selectCount(wrapper);
    }

    @Override
    public long countCreatedSince(LocalDateTime since) {
        // 20261007-chenweihua：种子计数不过滤 del_flag——软删订单的单号仍占用
        // uk_rsv_order_no 唯一索引，把它们排除会让重启后生成的候选号
        // 与软删行撞车，且重试号取同一基数只会继续撞（联调实际发生过：提交 500）。
        LambdaQueryWrapper<FeRsvOrderPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.ge(since != null, FeRsvOrderPO::getCreateTime, since);
        return orderMapper.selectCount(wrapper);
    }

    @Override
    public long maxSeqCreatedSince(LocalDateTime since) {
        // 20261009-audit：单号种子改为「当日最大序号」而非条数。
        // order_no 形如 RSV20261009000003，尾 6 位为定宽序号；
        // 聚合取 RIGHT(order_no,6) 的最大值即当日已消费序号的顶格。
        // 不过滤 del_flag，原因同 countCreatedSince（软删单号仍占用唯一索引）。
        QueryWrapper<FeRsvOrderPO> wrapper = new QueryWrapper<>();
        wrapper.ge("create_time", since)
            .select("COALESCE(MAX(CAST(RIGHT(order_no, 6) AS INTEGER)), 0) AS max_seq");
        List<Map<String, Object>> rows = orderMapper.selectMaps(wrapper);
        if (rows == null || rows.isEmpty()) {
            return 0L;
        }
        Object value = rows.get(0).get("max_seq");
        return value == null ? 0L : Long.parseLong(value.toString());
    }

    @Override
    public Map<Long, Long> countInFlightByUser(List<Long> userIds, List<String> statuses) {
        Map<Long, Long> result = new HashMap<>();
        if (userIds == null || userIds.isEmpty() || statuses == null || statuses.isEmpty()) {
            return result;
        }
        // 逐用户计数而不是一次 group by：候选受约人通常只有几十个，
        // group by 需要用字符串列名拼 SELECT，会把列名硬编码进代码里（改字段名时编译期发现不了），
        // 而 N 次主键级计数走索引，代价可接受。
        for (Long userId : userIds) {
            if (userId == null) {
                continue;
            }
            LambdaQueryWrapper<FeRsvOrderPO> wrapper = new LambdaQueryWrapper<>();
            wrapper.eq(FeRsvOrderPO::getAssigneeUserId, userId)
                .eq(FeRsvOrderPO::getDelFlag, NOT_DELETED)
                .in(FeRsvOrderPO::getStatus, statuses);
            result.put(userId, orderMapper.selectCount(wrapper));
        }
        return result;
    }

    @Override
    public List<FeRsvOrder> listTimeoutCandidates(LocalDateTime deadline, List<String> statuses, int limit) {
        LambdaQueryWrapper<FeRsvOrderPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvOrderPO::getDelFlag, NOT_DELETED)
            .in(statuses != null && !statuses.isEmpty(), FeRsvOrderPO::getStatus, statuses)
            .le(FeRsvOrderPO::getEndTime, deadline)
            .last("LIMIT " + Math.min(limit <= 0 ? MAX_BATCH : limit, MAX_BATCH));
        return orderMapper.selectList(wrapper).stream().map(FeRsvOrderConverter::toDomain).toList();
    }

    @Override
    public List<FeRsvOrder> listByParent(Long parentOrderId) {
        LambdaQueryWrapper<FeRsvOrderPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvOrderPO::getParentOrderId, parentOrderId)
            .eq(FeRsvOrderPO::getDelFlag, NOT_DELETED)
            .orderByAsc(FeRsvOrderPO::getStartTime);
        return orderMapper.selectList(wrapper).stream().map(FeRsvOrderConverter::toDomain).toList();
    }

    @Override
    public List<DeptStatRow> aggregateDeptStat(LocalDate from, LocalDate to, String bizForm,
                                              List<Long> deptIds) {
        // from 晚于 to 时返回空而不是报错：区间倒置最常见于用户在日期控件里先点后点，
        // 报错会把「选反了」变成一次红色 toast，返回空列表让用户自己发现区间反了更自然
        if (from != null && to != null && from.isAfter(to)) {
            return List.of();
        }
        // deptIds 传空集合与传 null 语义不同，这里统一成「null 表示不限」：
        // 空集合是调用方明确表达「一个部门都看不到」，但 MyBatis 的 <if size> 判断
        // 会把空集合当作「不加条件」从而放开全量——那是越权。故在这里显式短路
        if (deptIds != null && deptIds.isEmpty()) {
            return List.of();
        }
        return deptStatMapper.aggregateDeptStat(from, to,
            StringUtils.isBlank(bizForm) ? null : bizForm.trim(), deptIds);
    }

    // ===== 内部方法 =====

    /**
     * 把查询条件映射到条件构造器。
     * 工作台 Tab 的语义在此集中定义：pending_accept = 待受理，pending_dispatch = 已受理待派单，
     * sla_warn = 已过首次响应截止时间仍未响应。集中定义是为了避免同一个 Tab
     * 在不同页面查出不同结果。
     */
    private void applyQuery(LambdaQueryWrapper<FeRsvOrderPO> wrapper, OrderPageQuery query) {
        if (query == null) {
            return;
        }
        // 排除周期预约的父单容器。
        // 20261007-chenweihua：父单只作分组，不占库存、不参与流转，若出现在台账或「我的预约」里，
        // 用户会看到一张永远停在草稿、点进去也做不了任何操作的记录，只能来问客服。
        // 用子查询而不是加一个「是否容器」标志位：标志位需要所有写入路径都记得维护，
        // 而「被别人当作 parent 引用过」这个事实本身就已经唯一标识了容器。
        //
        // 20261007-chenweihua 优化：容器永远停在 draft（不占库存、不参与流转），
        // 因此当查询已把状态钉在非 draft 上时，这个相关子查询不可能命中任何行，
        // 属于纯开销。工作台三个 Tab 都钉了状态，而工作台是访问最频繁的页面，
        // 每次省掉一次全表相关子查询的收益是实打实的。
        if (needContainerExclusion(query)) {
            wrapper.notInSql(FeRsvOrderPO::getId,
                "SELECT parent_order_id FROM fe_rsv_order WHERE parent_order_id IS NOT NULL AND del_flag = '0'");
        }
        wrapper.eq(StringUtils.isNotBlank(query.getBizForm()), FeRsvOrderPO::getBizForm, query.getBizForm());
        wrapper.eq(StringUtils.isNotBlank(query.getStatus()), FeRsvOrderPO::getStatus, query.getStatus());
        wrapper.eq(StringUtils.isNotBlank(query.getOrderNo()), FeRsvOrderPO::getOrderNo, query.getOrderNo());
        wrapper.like(StringUtils.isNotBlank(query.getApplicantName()),
            FeRsvOrderPO::getApplicantName, StringUtils.trim(query.getApplicantName()));
        wrapper.eq(StringUtils.isNotBlank(query.getApplicantPhone()),
            FeRsvOrderPO::getApplicantPhone, StringUtils.trim(query.getApplicantPhone()));
        wrapper.eq(query.getDeptId() != null, FeRsvOrderPO::getApplicantDeptId, query.getDeptId());
        wrapper.eq(query.getServiceId() != null, FeRsvOrderPO::getServiceId, query.getServiceId());
        wrapper.ge(query.getDateFrom() != null, FeRsvOrderPO::getCreateTime, query.getDateFrom());
        wrapper.le(query.getDateTo() != null, FeRsvOrderPO::getCreateTime, query.getDateTo());
        if (query.getRelatedUserId() != null) {
            wrapper.and(w -> w.eq(FeRsvOrderPO::getApplicantUserId, query.getRelatedUserId())
                .or().eq(FeRsvOrderPO::getAssigneeUserId, query.getRelatedUserId()));
        }
        if (StringUtils.isNotBlank(query.getWorkbenchTab())) {
            switch (query.getWorkbenchTab()) {
                // —— 派单员三Tab：钉单一状态 ——
                case "pending_accept" -> wrapper.eq(FeRsvOrderPO::getStatus, "submitted");
                case "pending_dispatch" -> wrapper.eq(FeRsvOrderPO::getStatus, "accepted");
                case "sla_warn" -> wrapper.isNotNull(FeRsvOrderPO::getSlaFirstResponseDue)
                    .le(FeRsvOrderPO::getSlaFirstResponseDue, LocalDateTime.now())
                    .eq(FeRsvOrderPO::getSlaWarned, "0");
                // —— 受约人四 Tab：钉一段状态区间 ——
                // 受约人视角是「我现在该做什么」，四栏对应 S3~S11 四段主链，
                // 不能拿派单员的 pending_accept/pending_dispatch 顶替（那是受理/派单口径）。
                // 用 in 而不是逐个 case：区间内任一状态都算该栏待办。
                case "pending_confirm" -> wrapper.in(FeRsvOrderPO::getStatus,
                    List.of(OrderStatusEnum.ASSIGNED.getCode()));
                case "pending_service" -> wrapper.in(FeRsvOrderPO::getStatus,
                    List.of(OrderStatusEnum.PROVIDER_CONFIRMED.getCode(), OrderStatusEnum.CONFIRMED.getCode(),
                        OrderStatusEnum.PENDING_SERVICE_FORM.getCode(), OrderStatusEnum.READY.getCode()));
                case "serving" -> wrapper.in(FeRsvOrderPO::getStatus,
                    List.of(OrderStatusEnum.SERVICING.getCode()));
                case "finished" -> wrapper.in(FeRsvOrderPO::getStatus,
                    List.of(OrderStatusEnum.FINISHED.getCode(), OrderStatusEnum.RESULT_CONFIRMED.getCode(),
                        OrderStatusEnum.COMPLETED.getCode()));
                default -> {
                    // 未知 Tab 不加条件而不是报错：后台可能在前端先于后端加了新 Tab，
                    // 报错会让整页不可用，而不加条件只是多返回一些数据。
                    // 但这属于「静默降级」，前端会拿到全量数据而不报错——
                    // 所以新增 Tab 时必须同步在这里加 case，否则页面上四栏拿到同一份数据。
                    log.warn("未识别的 workbenchTab，该Tab 将不加状态条件（返回全量） tab={}", query.getWorkbenchTab());
                }
            }
        }
        dataScopeSupport.apply(wrapper, query.getDataScope());
    }

    /**
     * 判断是否需要排除父单容器。
     * 20261007-chenweihua：容器恒为 draft，故只要查询把状态钉在非 draft（或走了工作台 Tab），
     * 就可以安全跳过子查询。判定集中在此，避免各处调用点自己判断而漏掉某一处。
     */
    private boolean needContainerExclusion(OrderPageQuery query) {
        if (StringUtils.isNotBlank(query.getWorkbenchTab())) {
            // 派单员三 Tab 分别钉 submitted / accepted / sla_warn，
            // 受约人四 Tab 钉 S3~S11 四段状态区间，都不是 draft，故一律跳过子查询。
            return false;
        }
        String status = query.getStatus();
        return StringUtils.isBlank(status) || OrderStatusEnum.DRAFT.getCode().equals(status);
    }
}
