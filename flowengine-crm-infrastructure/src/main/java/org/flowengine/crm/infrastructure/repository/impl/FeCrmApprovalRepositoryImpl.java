package org.flowengine.crm.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmApproval;
import org.flowengine.crm.domain.query.ApprovalQuery;
import org.flowengine.crm.domain.repository.FeCrmApprovalRepository;
import org.flowengine.crm.infrastructure.mapper.FeCrmApprovalMapper;
import org.flowengine.crm.infrastructure.persistence.FeCrmApprovalPO;
import org.flowengine.crm.infrastructure.persistence.converter.FeCrmApprovalConverter;
import org.flowengine.crm.infrastructure.repository.support.CrmSortSupport;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 审批单仓储实现。
 *
 * <p>零 XML、零裸 SQL：全部条件用 LambdaQueryWrapper 拼装，字段名由方法引用推导，
 * 改列名时编译期就能发现，不会像字符串 SQL 那样到运行时才炸。
 *
 * <p><b>显式 del_flag 条件 + 显式逻辑删除</b>：不加 @TableLogic，
 * 逻辑删除走一条带条件的 UPDATE，删错了还能按 del_flag 捞回来排查。
 */
@Repository
@RequiredArgsConstructor
public class FeCrmApprovalRepositoryImpl implements FeCrmApprovalRepository {

    private final FeCrmApprovalMapper mapper;

    /** 逻辑删除标记：0 有效 / 1 已删除 */
    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    /** 列表接口的条数上限，防止下拉框被十万条审批单拖垮 */
    private static final int LIST_LIMIT = 200;

    /**
     * 可排序字段白名单（BP-02）。
     * key 是前端排序面板传的字段名，value 是真实列引用 —— 用列引用而不是列名字符串，
     * 列名写错编译期就报「找不到符号」，且 orderBy 永远只当 Map 的 key，拼不进 SQL。
     */
    private static final Map<String, SFunction<FeCrmApprovalPO, ?>> SORT_WHITELIST = Map.ofEntries(
            Map.entry("applyTime", FeCrmApprovalPO::getApplyTime),
            Map.entry("approveTime", FeCrmApprovalPO::getApproveTime),
            Map.entry("status", FeCrmApprovalPO::getStatus),
            Map.entry("bizAmount", FeCrmApprovalPO::getBizAmount),
            Map.entry("applicantName", FeCrmApprovalPO::getApplicantName),
            // 办公申请单专有列也进排序白名单 ——
            // 原型的每一列表头都能排序，这些列此前只存在于 jsonb 里，排序做不了。
            Map.entry("leaveType", FeCrmApprovalPO::getLeaveType),
            Map.entry("leaveDays", FeCrmApprovalPO::getLeaveDays),
            Map.entry("leaveReason", FeCrmApprovalPO::getLeaveReason),
            Map.entry("travelDays", FeCrmApprovalPO::getTravelDays),
            Map.entry("travelReason", FeCrmApprovalPO::getTravelReason),
            Map.entry("travelBudget", FeCrmApprovalPO::getTravelBudget),
            Map.entry("loanType", FeCrmApprovalPO::getLoanType),
            Map.entry("loanAmount", FeCrmApprovalPO::getLoanAmount),
            Map.entry("loanReason", FeCrmApprovalPO::getLoanReason),
            Map.entry("urgency", FeCrmApprovalPO::getUrgency),
            Map.entry("instructContent", FeCrmApprovalPO::getInstructContent),
            Map.entry("visitCustomer", FeCrmApprovalPO::getVisitCustomer),
            Map.entry("visitReason", FeCrmApprovalPO::getVisitReason),
            Map.entry("visitTime", FeCrmApprovalPO::getVisitTime),
            Map.entry("startTime", FeCrmApprovalPO::getStartTime),
            Map.entry("endTime", FeCrmApprovalPO::getEndTime)
    );


    @Override
    public FeCrmApproval selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FeCrmApprovalPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeCrmApprovalPO::getId, id)
                .eq(FeCrmApprovalPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FeCrmApprovalConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<FeCrmApproval> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        LambdaQueryWrapper<FeCrmApprovalPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(FeCrmApprovalPO::getId, ids)
                .eq(FeCrmApprovalPO::getDelFlag, NOT_DELETED);
        Map<Long, FeCrmApproval> found = new HashMap<>();
        for (FeCrmApprovalPO po : mapper.selectList(wrapper)) {
            FeCrmApproval entity = FeCrmApprovalConverter.toDomain(po);
            found.put(entity.getId(), entity);
        }
        // 按入参顺序回填：in 查询的返回顺序由数据库决定，调用方依赖顺序时不能直接返回
        List<FeCrmApproval> ordered = new ArrayList<>(ids.size());
        for (Long id : ids) {
            FeCrmApproval entity = found.get(id);
            if (entity != null) {
                ordered.add(entity);
            }
        }
        return ordered;
    }

    @Override
    public PageResult<FeCrmApproval> selectPage(int pageNum, int pageSize, ApprovalQuery query) {
        LambdaQueryWrapper<FeCrmApprovalPO> wrapper = buildWrapper(query);
        CrmSortSupport.apply(wrapper, query == null ? null : query.getOrderBy(),
                query == null ? null : query.getOrderDirection(), SORT_WHITELIST,
                FeCrmApprovalPO::getId, FeCrmApprovalPO::getApplyTime);
        Page<FeCrmApprovalPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FeCrmApprovalConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public List<FeCrmApproval> selectList(ApprovalQuery query) {
        LambdaQueryWrapper<FeCrmApprovalPO> wrapper = buildWrapper(query);
        CrmSortSupport.apply(wrapper, query == null ? null : query.getOrderBy(),
                query == null ? null : query.getOrderDirection(), SORT_WHITELIST,
                FeCrmApprovalPO::getId, FeCrmApprovalPO::getApplyTime);
        wrapper.last("LIMIT " + LIST_LIMIT);
        return mapper.selectList(wrapper).stream().map(FeCrmApprovalConverter::toDomain).toList();
    }

    @Override
    public Long insert(FeCrmApproval entity) {
        FeCrmApprovalPO po = FeCrmApprovalConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int update(FeCrmApproval entity) {
        return mapper.updateById(FeCrmApprovalConverter.toPO(entity));
    }

    @Override
    public int updateBatch(List<FeCrmApproval> entities) {
        if (entities == null || entities.isEmpty()) {
            return 0;
        }
        List<FeCrmApprovalPO> poList = entities.stream().map(FeCrmApprovalConverter::toPO).toList();
        return mapper.updateById(poList).stream()
                .mapToInt(result -> result.getUpdateCounts() == null ? 0 : Arrays.stream(result.getUpdateCounts()).sum())
                .sum();
    }

    @Override
    public int deleteById(Long id) {
        LambdaUpdateWrapper<FeCrmApprovalPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeCrmApprovalPO::getId, id)
                .eq(FeCrmApprovalPO::getDelFlag, NOT_DELETED)
                .set(FeCrmApprovalPO::getDelFlag, DELETED)
                .set(FeCrmApprovalPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    /** 查询条件拼装：查询条件为 null 时只保留未删除条件 */
    private LambdaQueryWrapper<FeCrmApprovalPO> buildWrapper(ApprovalQuery query) {
        LambdaQueryWrapper<FeCrmApprovalPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeCrmApprovalPO::getDelFlag, NOT_DELETED);
        if (query == null) {
            return wrapper;
        }
        wrapper.eq(query.getDeptId() != null, FeCrmApprovalPO::getDeptId, query.getDeptId())
                .eq(query.getBizId() != null, FeCrmApprovalPO::getBizId, query.getBizId())
                .eq(query.getApplicantId() != null, FeCrmApprovalPO::getApplicantId, query.getApplicantId())
                .eq(query.getCurrentApproverId() != null, FeCrmApprovalPO::getCurrentApproverId, query.getCurrentApproverId())
                .eq(StringUtils.isNotBlank(query.getBizType()), FeCrmApprovalPO::getBizType, query.getBizType())
                .eq(StringUtils.isNotBlank(query.getStatus()), FeCrmApprovalPO::getStatus, query.getStatus())
                .ge(query.getDateStart() != null, FeCrmApprovalPO::getApplyTime,
                        query.getDateStart() == null ? null : query.getDateStart().atStartOfDay())
                .le(query.getDateEnd() != null, FeCrmApprovalPO::getApplyTime,
                        query.getDateEnd() == null ? null : query.getDateEnd().atTime(LocalTime.MAX))
                // 审批时间区间（九张审批页都有这个筛选位）
                .ge(query.getApproveDateStart() != null, FeCrmApprovalPO::getApproveTime,
                        query.getApproveDateStart() == null ? null : query.getApproveDateStart().atStartOfDay())
                .le(query.getApproveDateEnd() != null, FeCrmApprovalPO::getApproveTime,
                        query.getApproveDateEnd() == null ? null : query.getApproveDateEnd().atTime(LocalTime.MAX))
                .and(StringUtils.isNotBlank(query.getKeyword()), w -> w.like(FeCrmApprovalPO::getSerialNo, query.getKeyword())
                        .or().like(FeCrmApprovalPO::getBizName, query.getKeyword()))
                // 办公申请单专有筛选位。
                // 等值位用 eq，文本位用 like —— 原型的筛选语义就是「等于」与「包含」。
                .eq(StringUtils.isNotBlank(query.getLeaveType()), FeCrmApprovalPO::getLeaveType, query.getLeaveType())
                .eq(query.getLeaveDays() != null, FeCrmApprovalPO::getLeaveDays, query.getLeaveDays())
                .like(StringUtils.isNotBlank(query.getLeaveReason()), FeCrmApprovalPO::getLeaveReason, query.getLeaveReason())
                .eq(query.getTravelDays() != null, FeCrmApprovalPO::getTravelDays, query.getTravelDays())
                .like(StringUtils.isNotBlank(query.getTravelReason()), FeCrmApprovalPO::getTravelReason, query.getTravelReason())
                .eq(StringUtils.isNotBlank(query.getLoanType()), FeCrmApprovalPO::getLoanType, query.getLoanType())
                .eq(StringUtils.isNotBlank(query.getUrgency()), FeCrmApprovalPO::getUrgency, query.getUrgency())
                .like(StringUtils.isNotBlank(query.getInstructContent()), FeCrmApprovalPO::getInstructContent,
                        query.getInstructContent())
                .like(StringUtils.isNotBlank(query.getVisitCustomer()), FeCrmApprovalPO::getVisitCustomer,
                        query.getVisitCustomer());
        return wrapper;
    }
}
