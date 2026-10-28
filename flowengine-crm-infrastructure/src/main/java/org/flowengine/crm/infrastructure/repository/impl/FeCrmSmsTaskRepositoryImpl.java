package org.flowengine.crm.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmSmsTask;
import org.flowengine.crm.domain.enums.MassSendStatusEnum;
import org.flowengine.crm.domain.query.SmsTaskQuery;
import org.flowengine.crm.domain.repository.FeCrmSmsTaskRepository;
import org.flowengine.crm.infrastructure.mapper.FeCrmSmsTaskMapper;
import org.flowengine.crm.infrastructure.persistence.FeCrmSmsTaskPO;
import org.flowengine.crm.infrastructure.persistence.converter.FeCrmSmsTaskConverter;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 20261026-chenweihua
 * 短信群发仓储实现。
 *
 * <p>零 XML、零裸 SQL：全部条件用 LambdaQueryWrapper 拼装，字段名由方法引用推导，
 * 改列名时编译期就能发现，不会像字符串 SQL 那样到运行时才炸。
 *
 * <p><b>显式 del_flag 条件 + 显式逻辑删除</b>：不加 @TableLogic，
 * 逻辑删除走一条带条件的 UPDATE，删错了还能按 del_flag 捞回来排查。
 */
@RequiredArgsConstructor
@Repository
public class FeCrmSmsTaskRepositoryImpl implements FeCrmSmsTaskRepository {

    private final FeCrmSmsTaskMapper mapper;

    /** 逻辑删除标记：0 有效 / 1 已删除 */
    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    /** 列表查询的行数上限：/list 是给下拉框用的，不加上限会把整表拉进内存 */
    private static final int LIST_LIMIT = 1000;

    @Override
    public FeCrmSmsTask selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FeCrmSmsTaskPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeCrmSmsTaskPO::getId, id)
                .eq(FeCrmSmsTaskPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FeCrmSmsTaskConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<FeCrmSmsTask> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        LambdaQueryWrapper<FeCrmSmsTaskPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(FeCrmSmsTaskPO::getId, ids)
                .eq(FeCrmSmsTaskPO::getDelFlag, NOT_DELETED);
        Map<Long, FeCrmSmsTask> byId = new LinkedHashMap<>();
        for (FeCrmSmsTaskPO po : mapper.selectList(wrapper)) {
            byId.put(po.getId(), FeCrmSmsTaskConverter.toDomain(po));
        }
        List<FeCrmSmsTask> ordered = new ArrayList<>(ids.size());
        for (Long id : ids) {
            FeCrmSmsTask entity = byId.get(id);
            if (entity != null) {
                ordered.add(entity);
            }
        }
        return ordered;
    }

    @Override
    public PageResult<FeCrmSmsTask> selectPage(int pageNum, int pageSize, SmsTaskQuery query) {
        LambdaQueryWrapper<FeCrmSmsTaskPO> wrapper = buildWrapper(query);
        Page<FeCrmSmsTaskPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FeCrmSmsTaskConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public List<FeCrmSmsTask> selectList(SmsTaskQuery query) {
        LambdaQueryWrapper<FeCrmSmsTaskPO> wrapper = buildWrapper(query);
        wrapper.last("LIMIT " + LIST_LIMIT);
        return mapper.selectList(wrapper).stream()
                .map(FeCrmSmsTaskConverter::toDomain)
                .toList();
    }

    @Override
    public Long insert(FeCrmSmsTask entity) {
        FeCrmSmsTaskPO po = FeCrmSmsTaskConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int update(FeCrmSmsTask entity) {
        return mapper.updateById(FeCrmSmsTaskConverter.toPO(entity));
    }

    @Override
    public int updateBatch(List<FeCrmSmsTask> entities) {
        if (entities == null || entities.isEmpty()) {
            return 0;
        }
        List<FeCrmSmsTaskPO> poList = entities.stream()
                .map(FeCrmSmsTaskConverter::toPO)
                .toList();
        return mapper.updateById(poList).stream()
                .mapToInt(result -> result.getUpdateCounts() == null ? 0 : Arrays.stream(result.getUpdateCounts()).sum())
                .sum();
    }

    @Override
    public int deleteById(Long id) {
        LambdaUpdateWrapper<FeCrmSmsTaskPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeCrmSmsTaskPO::getId, id)
                .eq(FeCrmSmsTaskPO::getDelFlag, NOT_DELETED)
                .set(FeCrmSmsTaskPO::getDelFlag, DELETED)
                .set(FeCrmSmsTaskPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    /**
     * 查询条件拼装：查询条件为 null 时只保留未删除条件。
     * 20261026-chenweihua：日期区间落在创建时间上而不是发送时间上 ——
     * 列表里绝大多数是还没发的任务，这些任务没有发送时间，按发送时间筛会把它们整批筛掉。
     */
    private LambdaQueryWrapper<FeCrmSmsTaskPO> buildWrapper(SmsTaskQuery query) {
        LambdaQueryWrapper<FeCrmSmsTaskPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeCrmSmsTaskPO::getDelFlag, NOT_DELETED);
        if (query == null) {
            return wrapper.orderByDesc(FeCrmSmsTaskPO::getCreateTime).orderByDesc(FeCrmSmsTaskPO::getId);
        }
        wrapper.eq(StringUtils.isNotBlank(query.getStatus()), FeCrmSmsTaskPO::getStatus, query.getStatus())
                .eq(query.getCreatorId() != null, FeCrmSmsTaskPO::getCreatorId, query.getCreatorId())
                .eq(query.getDeptId() != null, FeCrmSmsTaskPO::getDeptId, query.getDeptId())
                .ge(query.getDateStart() != null, FeCrmSmsTaskPO::getCreateTime, query.getDateStart() == null ? null : query.getDateStart().atStartOfDay())
                .lt(query.getDateEnd() != null, FeCrmSmsTaskPO::getCreateTime,
                        query.getDateEnd() == null ? null : query.getDateEnd().plusDays(1).atStartOfDay())
                .and(StringUtils.isNotBlank(query.getKeyword()), w -> w.like(FeCrmSmsTaskPO::getTaskNo, query.getKeyword())
                        .or().like(FeCrmSmsTaskPO::getTaskName, query.getKeyword()));
        applyAuditStatus(wrapper, query.getAuditStatus());
        return wrapper.orderByDesc(FeCrmSmsTaskPO::getCreateTime).orderByDesc(FeCrmSmsTaskPO::getId);
    }

    /**
     * 审核状态筛选。
     *
     * 20261027-chenweihua：群发状态把「审核结论」与「发送进度」揉在一个字段里，
     * 审核页要按审核结论反查，所以这里按审核语义翻译成状态条件：
     * all = 排除未提交；pending = 待审核；approved = 审核通过（待发送 / 已发送）；rejected = 审核否决。
     */
    private void applyAuditStatus(LambdaQueryWrapper<FeCrmSmsTaskPO> wrapper, String auditStatus) {
        if (StringUtils.isBlank(auditStatus)) {
            return;
        }
        if ("all".equals(auditStatus)) {
            wrapper.ne(FeCrmSmsTaskPO::getStatus, MassSendStatusEnum.DRAFT.getCode());
            return;
        }
        if ("pending".equals(auditStatus)) {
            wrapper.eq(FeCrmSmsTaskPO::getStatus, MassSendStatusEnum.PENDING_AUDIT.getCode());
            return;
        }
        if ("approved".equals(auditStatus)) {
            wrapper.in(FeCrmSmsTaskPO::getStatus, MassSendStatusEnum.PENDING_SEND.getCode(),
                    MassSendStatusEnum.SENT.getCode());
            return;
        }
        if ("rejected".equals(auditStatus)) {
            wrapper.eq(FeCrmSmsTaskPO::getStatus, MassSendStatusEnum.AUDIT_FAILED.getCode());
        }
    }
}
