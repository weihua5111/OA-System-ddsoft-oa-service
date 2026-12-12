package org.flowengine.crm.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.incrementer.IdentifierGenerator;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmTask;
import org.flowengine.crm.domain.query.TaskQuery;
import org.flowengine.crm.domain.repository.FeCrmTaskRepository;
import org.flowengine.crm.infrastructure.mapper.FeCrmTaskMapper;
import org.flowengine.crm.infrastructure.persistence.FeCrmTaskPO;
import org.flowengine.crm.infrastructure.persistence.converter.FeCrmTaskConverter;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * CRM 任务仓储实现（20261206-chenweihua：表已换成 collab_task，与任务中心同一行）。
 *
 * <p>写入时要维护两类列：
 * <ul>
 *   <li>CRM 列：crm_status / crm_priority / crm_* 扩展列；</li>
 *   <li>总表投影列：status（九态）/ priority（1-4）/ source / source_status / del_flag，
 *       任务中心靠这些列展示、筛选，两个界面才不会各说各话。</li>
 * </ul>
 * 读路径必须同时过滤 {@code source='CRM'} 与两处删除标记，否则会把项目任务、任务中心原生任务读进 CRM 列表。
 * 显式 del_flag 条件与显式逻辑删除 —— 不加 @TableLogic，
 * 因为 @TableLogic 会让「查已删除数据」这类运维查询无处安放，而删任务后确实需要查。
 */
@RequiredArgsConstructor
@Repository
public class FeCrmTaskRepositoryImpl implements FeCrmTaskRepository {

    /** 来源标记：CRM 任务在总表里的 source 值 */
    private static final String SOURCE_CRM = "CRM";
    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";
    /** 任务中心删除标记：0 存在 / 1 删除 */
    private static final Integer COLLAB_NOT_DELETED = 0;
    private static final Integer COLLAB_DELETED = 1;

    /** 列表行数上限：对齐兄弟任务类仓储（EmailTask/SmsTask 等）的 1000 口径 */
    private static final int LIST_LIMIT = 1000;

    private final FeCrmTaskMapper mapper;
    /** 与 MyBatis-Plus 同一套雪花号生成器，保证预取号与 @TableId(ASSIGN_ID) 口径一致 */
    private final IdentifierGenerator identifierGenerator;

    @Override
    public FeCrmTask selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FeCrmTaskPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeCrmTaskPO::getId, id)
                .eq(FeCrmTaskPO::getCollabSource, SOURCE_CRM)
                .eq(FeCrmTaskPO::getDelFlag, NOT_DELETED)
                .eq(FeCrmTaskPO::getCollabDelFlag, COLLAB_NOT_DELETED)
                .last("LIMIT 1");
        return FeCrmTaskConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<FeCrmTask> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        LambdaQueryWrapper<FeCrmTaskPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(FeCrmTaskPO::getId, ids)
                .eq(FeCrmTaskPO::getCollabSource, SOURCE_CRM)
                .eq(FeCrmTaskPO::getDelFlag, NOT_DELETED)
                .eq(FeCrmTaskPO::getCollabDelFlag, COLLAB_NOT_DELETED);
        List<FeCrmTaskPO> poList = mapper.selectList(wrapper);
        Map<Long, FeCrmTask> byId = poList.stream()
                .map(FeCrmTaskConverter::toDomain)
                .collect(Collectors.toMap(FeCrmTask::getId, Function.identity(), (a, b) -> a));
        List<FeCrmTask> result = new ArrayList<>(poList.size());
        // 按入参顺序返回：调用方按顺序拼装返回体，顺序错乱会让前端表格行序跳动
        for (Long id : ids) {
            FeCrmTask entity = byId.get(id);
            if (entity != null) {
                result.add(entity);
            }
        }
        return result;
    }

    @Override
    public PageResult<FeCrmTask> selectPage(int pageNum, int pageSize, TaskQuery query) {
        LambdaQueryWrapper<FeCrmTaskPO> wrapper = buildWrapper(query);
        wrapper.orderByAsc(FeCrmTaskPO::getDeadline).orderByDesc(FeCrmTaskPO::getId);
        Page<FeCrmTaskPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(FeCrmTaskConverter.toDomainList(poPage.getRecords()),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public List<FeCrmTask> selectList(TaskQuery query) {
        LambdaQueryWrapper<FeCrmTaskPO> wrapper = buildWrapper(query);
        wrapper.orderByAsc(FeCrmTaskPO::getDeadline).orderByDesc(FeCrmTaskPO::getId);
        wrapper.last("LIMIT " + LIST_LIMIT);
        return FeCrmTaskConverter.toDomainList(mapper.selectList(wrapper));
    }

    @Override
    public Long insert(FeCrmTask entity) {
        FeCrmTaskPO po = toPO(entity);
        // 20261206-chenweihua：任务本体不再是副本，source_id 必须等于自身 id。
        // MyBatis-Plus 的 ASSIGN_ID 在 insert 时才回填 id，这里先取号再写投影列，避免二次 update。
        if (po.getId() == null) {
            po.setId(identifierGenerator.nextId(entity).longValue());
        }
        po.setCollabCategory(SOURCE_CRM)
                .setCollabType("task")
                .setCollabSource(SOURCE_CRM)
                .setCollabSourceId(po.getId())
                .setCollabSourceStatus(po.getStatus())
                .setCollabSourceUrl("/crms/office/task/detail?id=" + po.getId())
                .setCollabDelFlag(COLLAB_NOT_DELETED);
        mapper.insert(po);
        entity.setId(po.getId());
        return po.getId();
    }

    @Override
    public int update(FeCrmTask entity) {
        return mapper.updateById(toPO(entity));
    }

    @Override
    public int updateBatch(List<FeCrmTask> entities) {
        if (entities == null || entities.isEmpty()) {
            return 0;
        }
        List<FeCrmTaskPO> poList = entities.stream().map(this::toPO).collect(Collectors.toList());
        return mapper.updateBatchById(poList) ? entities.size() : 0;
    }

    @Override
    public int updateCrmOnly(FeCrmTask entity) {
        // 20261206-chenweihua：任务中心回写（改状态/紧要程度/参与人）时只落 CRM 列，
        // 不能反投影 status/priority 整型，否则会把任务中心刚设的细状态（如 4 待提交）打回粗状态
        if (entity == null || entity.getId() == null) {
            return 0;
        }
        LambdaUpdateWrapper<FeCrmTaskPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeCrmTaskPO::getId, entity.getId())
                .eq(FeCrmTaskPO::getCollabSource, SOURCE_CRM)
                .eq(FeCrmTaskPO::getDelFlag, NOT_DELETED)
                .set(entity.getStatus() != null, FeCrmTaskPO::getStatus, entity.getStatus())
                .set(entity.getStatus() != null, FeCrmTaskPO::getCollabSourceStatus, entity.getStatus())
                .set(entity.getPriority() != null, FeCrmTaskPO::getPriority, entity.getPriority())
                // 参与人是 jsonb 列：wrapper 直绑字符串会被 PostgreSQL 拒绝，显式 cast
                .setSql(entity.getParticipants() != null, "crm_participants = {0}::jsonb", entity.getParticipants())
                .set(entity.getParticipants() != null, FeCrmTaskPO::getParticipantIds, entity.getParticipants())
                .set(FeCrmTaskPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteById(Long id) {
        if (id == null) {
            return 0;
        }
        LambdaUpdateWrapper<FeCrmTaskPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeCrmTaskPO::getId, id)
                .eq(FeCrmTaskPO::getCollabSource, SOURCE_CRM)
                .eq(FeCrmTaskPO::getDelFlag, NOT_DELETED)
                .set(FeCrmTaskPO::getDelFlag, DELETED)
                // 总表删除标记同步置 1：CRM 删掉的任务，任务中心/项目页也必须看不到
                .set(FeCrmTaskPO::getCollabDelFlag, COLLAB_DELETED)
                .set(FeCrmTaskPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    /**
     * 实体 → PO，并补总表投影列（20261206-chenweihua）。
     * 投影列每次写入都按当前 CRM 值重算，保证任务中心看到的状态/优先级/参与人与 CRM 页一致。
     */
    private FeCrmTaskPO toPO(FeCrmTask entity) {
        FeCrmTaskPO po = FeCrmTaskConverter.toPO(entity);
        po.setCollabStatus(statusCode(po.getStatus()))
                .setCollabPriority(priorityCode(po.getPriority()))
                .setCollabSourceStatus(po.getStatus())
                // 参与人沿用旧副本口径：jsonb 文本直接放 participant_ids，任务中心按文本展示
                .setParticipantIds(po.getParticipants());
        return po;
    }

    /**
     * 组装查询条件。
     * 所有过滤条件都走 LambdaQueryWrapper，不拼裸 SQL；
     * 日期区间落在 deadline 上 —— 办公域看任务关心的是「这段时间内到期的事」。
     */
    private LambdaQueryWrapper<FeCrmTaskPO> buildWrapper(TaskQuery query) {
        LambdaQueryWrapper<FeCrmTaskPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeCrmTaskPO::getCollabSource, SOURCE_CRM)
                .eq(FeCrmTaskPO::getDelFlag, NOT_DELETED)
                .eq(FeCrmTaskPO::getCollabDelFlag, COLLAB_NOT_DELETED);
        if (query == null) {
            return wrapper;
        }
        wrapper.eq(StringUtils.isNotBlank(query.getStatus()), FeCrmTaskPO::getStatus, query.getStatus())
                .eq(StringUtils.isNotBlank(query.getTaskType()), FeCrmTaskPO::getTaskType, query.getTaskType())
                .eq(query.getOwnerId() != null, FeCrmTaskPO::getOwnerId, query.getOwnerId())
                .eq(query.getCreatorId() != null, FeCrmTaskPO::getCreatorId, query.getCreatorId())
                .eq(StringUtils.isNotBlank(query.getBizType()), FeCrmTaskPO::getBizType, query.getBizType())
                .eq(query.getBizId() != null, FeCrmTaskPO::getBizId, query.getBizId())
                .eq(query.getDeptId() != null, FeCrmTaskPO::getDeptId, query.getDeptId());
        if (StringUtils.isNotBlank(query.getKeyword())) {
            String keyword = query.getKeyword();
            wrapper.and(w -> w.like(FeCrmTaskPO::getTitle, keyword)
                    .or().like(FeCrmTaskPO::getTaskNo, keyword));
        }
        if (query.getDateStart() != null) {
            wrapper.ge(FeCrmTaskPO::getDeadline, query.getDateStart().atStartOfDay());
        }
        if (query.getDateEnd() != null) {
            wrapper.lt(FeCrmTaskPO::getDeadline, query.getDateEnd().plusDays(1).atStartOfDay());
        }
        return wrapper;
    }

    /** CRM 状态 → 总表九态：2 待处理 / 3 进行中 / 6 已完成 / 7 挂起 / 8 已取消 */
    private static Integer statusCode(String status) {
        if (status == null) {
            return 2;
        }
        return switch (status) {
            case "doing" -> 3;
            case "finished" -> 6;
            case "cancelled" -> 8;
            case "unfinished", "timeout" -> 7;
            default -> 2;
        };
    }

    /** 紧要程度 → 总表 1低/2中/3高/4紧急（兼容历史英文值，避免旧数据落库时降级） */
    private static Integer priorityCode(String priority) {
        if (priority == null) {
            return 2;
        }
        return switch (priority) {
            case "重要且紧急", "urgent" -> 4;
            case "重要", "high" -> 3;
            case "low" -> 1;
            default -> 2;
        };
    }
}
