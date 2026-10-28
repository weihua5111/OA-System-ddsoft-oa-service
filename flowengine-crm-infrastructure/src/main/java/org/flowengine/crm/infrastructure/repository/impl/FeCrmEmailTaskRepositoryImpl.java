package org.flowengine.crm.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmEmailTask;
import org.flowengine.crm.domain.enums.MassSendStatusEnum;
import org.flowengine.crm.domain.query.EmailTaskQuery;
import org.flowengine.crm.domain.repository.FeCrmEmailTaskRepository;
import org.flowengine.crm.infrastructure.mapper.FeCrmEmailTaskMapper;
import org.flowengine.crm.infrastructure.persistence.FeCrmEmailTaskPO;
import org.flowengine.crm.infrastructure.persistence.converter.FeCrmEmailTaskConverter;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 20261026-chenweihua
 * 邮件群发仓储实现。
 *
 * <p>零 XML、零裸 SQL：全部条件用 LambdaQueryWrapper 拼装，字段名由方法引用推导。
 *
 * <p><b>显式 del_flag 条件 + 显式逻辑删除</b>：不加 @TableLogic，
 * 逻辑删除走一条带条件的 UPDATE，删错了还能按 del_flag 捞回来排查。
 */
@RequiredArgsConstructor
@Repository
public class FeCrmEmailTaskRepositoryImpl implements FeCrmEmailTaskRepository {

    private final FeCrmEmailTaskMapper mapper;

    /** 逻辑删除标记：0 有效 / 1 已删除 */
    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    /** 列表查询的行数上限：/list 是给下拉框用的，不加上限会把整表拉进内存 */
    private static final int LIST_LIMIT = 1000;

    @Override
    public FeCrmEmailTask selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FeCrmEmailTaskPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeCrmEmailTaskPO::getId, id)
                .eq(FeCrmEmailTaskPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FeCrmEmailTaskConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<FeCrmEmailTask> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        LambdaQueryWrapper<FeCrmEmailTaskPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(FeCrmEmailTaskPO::getId, ids)
                .eq(FeCrmEmailTaskPO::getDelFlag, NOT_DELETED);
        Map<Long, FeCrmEmailTask> byId = new LinkedHashMap<>();
        for (FeCrmEmailTaskPO po : mapper.selectList(wrapper)) {
            byId.put(po.getId(), FeCrmEmailTaskConverter.toDomain(po));
        }
        List<FeCrmEmailTask> ordered = new ArrayList<>(ids.size());
        for (Long id : ids) {
            FeCrmEmailTask entity = byId.get(id);
            if (entity != null) {
                ordered.add(entity);
            }
        }
        return ordered;
    }

    @Override
    public PageResult<FeCrmEmailTask> selectPage(int pageNum, int pageSize, EmailTaskQuery query) {
        LambdaQueryWrapper<FeCrmEmailTaskPO> wrapper = buildWrapper(query);
        Page<FeCrmEmailTaskPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FeCrmEmailTaskConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public List<FeCrmEmailTask> selectList(EmailTaskQuery query) {
        LambdaQueryWrapper<FeCrmEmailTaskPO> wrapper = buildWrapper(query);
        wrapper.last("LIMIT " + LIST_LIMIT);
        return mapper.selectList(wrapper).stream()
                .map(FeCrmEmailTaskConverter::toDomain)
                .toList();
    }

    @Override
    public Long insert(FeCrmEmailTask entity) {
        FeCrmEmailTaskPO po = FeCrmEmailTaskConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int update(FeCrmEmailTask entity) {
        return mapper.updateById(FeCrmEmailTaskConverter.toPO(entity));
    }

    @Override
    public int updateBatch(List<FeCrmEmailTask> entities) {
        if (entities == null || entities.isEmpty()) {
            return 0;
        }
        List<FeCrmEmailTaskPO> poList = entities.stream()
                .map(FeCrmEmailTaskConverter::toPO)
                .toList();
        return mapper.updateById(poList).stream()
                .mapToInt(result -> result.getUpdateCounts() == null ? 0 : Arrays.stream(result.getUpdateCounts()).sum())
                .sum();
    }

    @Override
    public int deleteById(Long id) {
        LambdaUpdateWrapper<FeCrmEmailTaskPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeCrmEmailTaskPO::getId, id)
                .eq(FeCrmEmailTaskPO::getDelFlag, NOT_DELETED)
                .set(FeCrmEmailTaskPO::getDelFlag, DELETED)
                .set(FeCrmEmailTaskPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    /**
     * 查询条件拼装：查询条件为 null 时只保留未删除条件。
     * 20261026-chenweihua：日期区间落在创建时间上而不是发送时间上 ——
     * 列表里绝大多数是还没发的任务，这些任务没有发送时间，按发送时间筛会把它们整批筛掉。
     */
    private LambdaQueryWrapper<FeCrmEmailTaskPO> buildWrapper(EmailTaskQuery query) {
        LambdaQueryWrapper<FeCrmEmailTaskPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeCrmEmailTaskPO::getDelFlag, NOT_DELETED);
        if (query == null) {
            return wrapper.orderByDesc(FeCrmEmailTaskPO::getCreateTime).orderByDesc(FeCrmEmailTaskPO::getId);
        }
        wrapper.eq(StringUtils.isNotBlank(query.getStatus()), FeCrmEmailTaskPO::getStatus, query.getStatus())
                .eq(query.getCreatorId() != null, FeCrmEmailTaskPO::getCreatorId, query.getCreatorId())
                .eq(query.getDeptId() != null, FeCrmEmailTaskPO::getDeptId, query.getDeptId())
                .ge(query.getDateStart() != null, FeCrmEmailTaskPO::getCreateTime, query.getDateStart() == null ? null : query.getDateStart().atStartOfDay())
                .lt(query.getDateEnd() != null, FeCrmEmailTaskPO::getCreateTime,
                        query.getDateEnd() == null ? null : query.getDateEnd().plusDays(1).atStartOfDay())
                .and(StringUtils.isNotBlank(query.getKeyword()), w -> w.like(FeCrmEmailTaskPO::getTaskNo, query.getKeyword())
                        .or().like(FeCrmEmailTaskPO::getTaskName, query.getKeyword()));
        applyAuditStatus(wrapper, query.getAuditStatus());
        return wrapper.orderByDesc(FeCrmEmailTaskPO::getCreateTime).orderByDesc(FeCrmEmailTaskPO::getId);
    }

    /**
     * 审核状态筛选（与短信群发同一口径）。
     *
     * 20261027-chenweihua：all = 排除未提交；pending = 待审核；approved = 审核通过（待发送 / 已发送）；rejected = 审核否决。
     */
    private void applyAuditStatus(LambdaQueryWrapper<FeCrmEmailTaskPO> wrapper, String auditStatus) {
        if (StringUtils.isBlank(auditStatus)) {
            return;
        }
        if ("all".equals(auditStatus)) {
            wrapper.ne(FeCrmEmailTaskPO::getStatus, MassSendStatusEnum.DRAFT.getCode());
            return;
        }
        if ("pending".equals(auditStatus)) {
            wrapper.eq(FeCrmEmailTaskPO::getStatus, MassSendStatusEnum.PENDING_AUDIT.getCode());
            return;
        }
        if ("approved".equals(auditStatus)) {
            wrapper.in(FeCrmEmailTaskPO::getStatus, MassSendStatusEnum.PENDING_SEND.getCode(),
                    MassSendStatusEnum.SENT.getCode());
            return;
        }
        if ("rejected".equals(auditStatus)) {
            wrapper.eq(FeCrmEmailTaskPO::getStatus, MassSendStatusEnum.AUDIT_FAILED.getCode());
        }
    }
}
