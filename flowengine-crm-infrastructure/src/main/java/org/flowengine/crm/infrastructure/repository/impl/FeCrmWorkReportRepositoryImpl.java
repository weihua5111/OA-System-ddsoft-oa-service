package org.flowengine.crm.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmWorkReport;
import org.flowengine.crm.domain.query.WorkReportQuery;
import org.flowengine.crm.domain.repository.FeCrmWorkReportRepository;
import org.flowengine.crm.infrastructure.mapper.FeCrmWorkReportMapper;
import org.flowengine.crm.infrastructure.persistence.FeCrmWorkReportPO;
import org.flowengine.crm.infrastructure.persistence.converter.FeCrmWorkReportConverter;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * CRM 工作报告仓储实现。
 * 显式 del_flag 条件与显式逻辑删除 —— 不加 @TableLogic，
 * 因为 @TableLogic 会让「查已删除数据」这类运维查询无处安放，而删报告后确实需要查。
 */
@RequiredArgsConstructor
@Repository
public class FeCrmWorkReportRepositoryImpl implements FeCrmWorkReportRepository {

    private final FeCrmWorkReportMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    /** 列表行数上限：对齐兄弟记录类仓储（CallRecord/SmsRecord/ImportRecord 等）的 1000 口径 */
    private static final int LIST_LIMIT = 1000;

    @Override
    public FeCrmWorkReport selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FeCrmWorkReportPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeCrmWorkReportPO::getId, id)
                .eq(FeCrmWorkReportPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FeCrmWorkReportConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<FeCrmWorkReport> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        LambdaQueryWrapper<FeCrmWorkReportPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(FeCrmWorkReportPO::getId, ids)
                .eq(FeCrmWorkReportPO::getDelFlag, NOT_DELETED);
        List<FeCrmWorkReportPO> poList = mapper.selectList(wrapper);
        Map<Long, FeCrmWorkReport> byId = poList.stream()
                .map(FeCrmWorkReportConverter::toDomain)
                .collect(Collectors.toMap(FeCrmWorkReport::getId, Function.identity(), (a, b) -> a));
        List<FeCrmWorkReport> result = new ArrayList<>(poList.size());
        // 按入参顺序返回：调用方按顺序拼装返回体，顺序错乱会让前端表格行序跳动
        for (Long id : ids) {
            FeCrmWorkReport entity = byId.get(id);
            if (entity != null) {
                result.add(entity);
            }
        }
        return result;
    }

    @Override
    public PageResult<FeCrmWorkReport> selectPage(int pageNum, int pageSize, WorkReportQuery query) {
        LambdaQueryWrapper<FeCrmWorkReportPO> wrapper = buildWrapper(query);
        wrapper.orderByDesc(FeCrmWorkReportPO::getSubmitTime).orderByDesc(FeCrmWorkReportPO::getId);
        Page<FeCrmWorkReportPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(FeCrmWorkReportConverter.toDomainList(poPage.getRecords()),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public List<FeCrmWorkReport> selectList(WorkReportQuery query) {
        LambdaQueryWrapper<FeCrmWorkReportPO> wrapper = buildWrapper(query);
        wrapper.orderByDesc(FeCrmWorkReportPO::getSubmitTime).orderByDesc(FeCrmWorkReportPO::getId);
        wrapper.last("LIMIT " + LIST_LIMIT);
        return FeCrmWorkReportConverter.toDomainList(mapper.selectList(wrapper));
    }

    @Override
    public Long insert(FeCrmWorkReport entity) {
        FeCrmWorkReportPO po = FeCrmWorkReportConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int update(FeCrmWorkReport entity) {
        return mapper.updateById(FeCrmWorkReportConverter.toPO(entity));
    }

    @Override
    public int updateBatch(List<FeCrmWorkReport> entities) {
        if (entities == null || entities.isEmpty()) {
            return 0;
        }
        return mapper.updateBatchById(FeCrmWorkReportConverter.toPOList(entities)) ? entities.size() : 0;
    }

    @Override
    public int deleteById(Long id) {
        if (id == null) {
            return 0;
        }
        LambdaUpdateWrapper<FeCrmWorkReportPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeCrmWorkReportPO::getId, id)
                .eq(FeCrmWorkReportPO::getDelFlag, NOT_DELETED)
                .set(FeCrmWorkReportPO::getDelFlag, DELETED)
                .set(FeCrmWorkReportPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    /**
     * 组装查询条件。
     * 所有过滤条件都走 LambdaQueryWrapper，不拼裸 SQL；
     * ownerId 与 submitterId 落在同一列上，两者同时传时以 ownerId 为准（通用查询外壳优先）。
     */
    private LambdaQueryWrapper<FeCrmWorkReportPO> buildWrapper(WorkReportQuery query) {
        LambdaQueryWrapper<FeCrmWorkReportPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeCrmWorkReportPO::getDelFlag, NOT_DELETED);
        if (query == null) {
            return wrapper;
        }
        wrapper.eq(StringUtils.isNotBlank(query.getStatus()), FeCrmWorkReportPO::getStatus, query.getStatus())
                .eq(StringUtils.isNotBlank(query.getReportType()), FeCrmWorkReportPO::getReportType, query.getReportType())
                .eq(query.getDeptId() != null, FeCrmWorkReportPO::getDeptId, query.getDeptId());
        if (query.getOwnerId() != null) {
            wrapper.eq(FeCrmWorkReportPO::getSubmitterId, query.getOwnerId());
        } else if (query.getSubmitterId() != null) {
            wrapper.eq(FeCrmWorkReportPO::getSubmitterId, query.getSubmitterId());
        }
        // 报告统计三个页签各自的过滤条件
        //   · recipient_id = 我 → 「提交给我的」
        //   · submitter_id != 我 → 「我下属的」（自己不算自己的下属）
        wrapper.eq(query.getRecipientId() != null, FeCrmWorkReportPO::getRecipientId, query.getRecipientId())
                .ne(query.getExcludeOwnerId() != null, FeCrmWorkReportPO::getSubmitterId, query.getExcludeOwnerId());
        if (StringUtils.isNotBlank(query.getKeyword())) {
            String keyword = query.getKeyword();
            wrapper.and(w -> w.like(FeCrmWorkReportPO::getTitle, keyword)
                    .or().like(FeCrmWorkReportPO::getReportNo, keyword));
        }
        if (query.getDateStart() != null) {
            wrapper.ge(FeCrmWorkReportPO::getSubmitTime, query.getDateStart().atStartOfDay());
        }
        if (query.getDateEnd() != null) {
            wrapper.lt(FeCrmWorkReportPO::getSubmitTime, query.getDateEnd().plusDays(1).atStartOfDay());
        }
        return wrapper;
    }
}
