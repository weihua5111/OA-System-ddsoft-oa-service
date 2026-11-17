package org.flowengine.hr.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.talent.entity.HrPerfTask;
import org.flowengine.hr.domain.talent.repository.HrPerfTaskRepository;
import org.flowengine.infrastructure.hr.mapper.HrPerfTaskMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 绩效任务仓储实现。
 * 20261117-chenweihua：显式 del_flag 条件与显式逻辑删除（不加 @TableLogic）；
 * 乐观锁显式 WHERE revision=? 且 SET revision+1（不加 @Version），返回 0 即版本冲突或已删除——
 * 自评→上级评→校准→确认状态机推进并发安全靠它兜底，调用方对返回 0 必须重读重试或报错，不得静默吞掉。
 * updateById 是整行更新（业务列全量 SET，null 覆盖），调用方必须先读后改。
 * items 为 JSON 整块 text，整块读写不作查询过滤；
 * 同期间同人生成去重由应用层保证（selectByPlanId 供其重查）。
 */
@RequiredArgsConstructor
@Repository
public class HrPerfTaskRepositoryImpl implements HrPerfTaskRepository {

    private final HrPerfTaskMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    @Override
    public HrPerfTask selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<HrPerfTask> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrPerfTask::getId, id)
                .eq(HrPerfTask::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return mapper.selectOne(wrapper);
    }

    @Override
    public PageResult<HrPerfTask> selectPage(int pageNum, int pageSize, HrPerfTask condition) {
        LambdaQueryWrapper<HrPerfTask> wrapper = buildWrapper(condition);
        wrapper.orderByDesc(HrPerfTask::getCreateTime).orderByDesc(HrPerfTask::getId);
        Page<HrPerfTask> page = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(page.getRecords(), page.getTotal(), pageNum, pageSize);
    }

    @Override
    public Long insert(HrPerfTask entity) {
        if (entity.getDelFlag() == null) {
            entity.setDelFlag(NOT_DELETED);
        }
        if (entity.getRevision() == null) {
            entity.setRevision(0);
        }
        if (entity.getCreateTime() == null) {
            entity.setCreateTime(LocalDateTime.now());
        }
        mapper.insert(entity);
        return entity.getId();
    }

    @Override
    public int updateById(HrPerfTask entity) {
        if (entity == null || entity.getId() == null || entity.getRevision() == null) {
            return 0;
        }
        LambdaUpdateWrapper<HrPerfTask> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(HrPerfTask::getId, entity.getId())
                .eq(HrPerfTask::getRevision, entity.getRevision())
                .eq(HrPerfTask::getDelFlag, NOT_DELETED)
                .set(HrPerfTask::getRevision, entity.getRevision() + 1)
                .set(HrPerfTask::getUpdateTime, LocalDateTime.now())
                .set(HrPerfTask::getPlanId, entity.getPlanId())
                .set(HrPerfTask::getUserId, entity.getUserId())
                .set(HrPerfTask::getPeriod, entity.getPeriod())
                .set(HrPerfTask::getItems, entity.getItems())
                .set(HrPerfTask::getSelfScore, entity.getSelfScore())
                .set(HrPerfTask::getManagerScore, entity.getManagerScore())
                .set(HrPerfTask::getGrade, entity.getGrade())
                .set(HrPerfTask::getStatus, entity.getStatus())
                .set(HrPerfTask::getOkrRef, entity.getOkrRef())
                .set(HrPerfTask::getRemark, entity.getRemark())
                .set(HrPerfTask::getUpdateBy, entity.getUpdateBy());
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids, String operator) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<HrPerfTask> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(HrPerfTask::getId, ids)
                .eq(HrPerfTask::getDelFlag, NOT_DELETED)
                .set(HrPerfTask::getDelFlag, DELETED)
                .set(HrPerfTask::getUpdateBy, operator)
                .set(HrPerfTask::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public List<HrPerfTask> selectByPlanId(Long planId) {
        if (planId == null) {
            return List.of();
        }
        LambdaQueryWrapper<HrPerfTask> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrPerfTask::getPlanId, planId)
                .eq(HrPerfTask::getDelFlag, NOT_DELETED)
                .orderByDesc(HrPerfTask::getCreateTime)
                .orderByDesc(HrPerfTask::getId);
        return mapper.selectList(wrapper);
    }

    @Override
    public List<HrPerfTask> selectByUserId(Long userId) {
        if (userId == null) {
            return List.of();
        }
        LambdaQueryWrapper<HrPerfTask> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrPerfTask::getUserId, userId)
                .eq(HrPerfTask::getDelFlag, NOT_DELETED)
                .orderByDesc(HrPerfTask::getCreateTime)
                .orderByDesc(HrPerfTask::getId);
        return mapper.selectList(wrapper);
    }

    private LambdaQueryWrapper<HrPerfTask> buildWrapper(HrPerfTask condition) {
        LambdaQueryWrapper<HrPerfTask> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrPerfTask::getDelFlag, NOT_DELETED);
        if (condition == null) {
            return wrapper;
        }
        wrapper
                .eq(condition.getPlanId() != null, HrPerfTask::getPlanId, condition.getPlanId())
                .eq(condition.getUserId() != null, HrPerfTask::getUserId, condition.getUserId())
                .eq(StringUtils.isNotBlank(condition.getPeriod()), HrPerfTask::getPeriod, condition.getPeriod())
                .eq(StringUtils.isNotBlank(condition.getGrade()), HrPerfTask::getGrade, condition.getGrade())
                .eq(StringUtils.isNotBlank(condition.getStatus()), HrPerfTask::getStatus, condition.getStatus());
        return wrapper;
    }
}
