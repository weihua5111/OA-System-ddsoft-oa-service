package org.flowengine.crm.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmApproval;
import org.flowengine.crm.domain.query.ApprovalQuery;
import org.flowengine.crm.domain.repository.FeCrmApprovalRepository;
import org.flowengine.crm.infrastructure.mapper.FeCrmApprovalMapper;
import org.flowengine.crm.infrastructure.persistence.FeCrmApprovalPO;
import org.flowengine.crm.infrastructure.persistence.converter.FeCrmApprovalConverter;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 20261026-chenweihua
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
        Page<FeCrmApprovalPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FeCrmApprovalConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public List<FeCrmApproval> selectList(ApprovalQuery query) {
        LambdaQueryWrapper<FeCrmApprovalPO> wrapper = buildWrapper(query);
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
                .and(StringUtils.isNotBlank(query.getKeyword()), w -> w.like(FeCrmApprovalPO::getSerialNo, query.getKeyword())
                        .or().like(FeCrmApprovalPO::getBizName, query.getKeyword()))
                .orderByDesc(FeCrmApprovalPO::getApplyTime)
                .orderByDesc(FeCrmApprovalPO::getId);
        return wrapper;
    }
}
