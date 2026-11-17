package org.flowengine.hr.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.talent.entity.HrTrainingPlan;
import org.flowengine.hr.domain.talent.repository.HrTrainingPlanRepository;
import org.flowengine.infrastructure.hr.mapper.HrTrainingPlanMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 培训计划仓储实现。
 * 20261117-chenweihua：显式 del_flag 条件与显式逻辑删除（不加 @TableLogic）；
 * 乐观锁显式 WHERE revision=? 且 SET revision+1（不加 @Version），返回 0 即版本冲突或已删除——
 * 状态机推进并发安全靠它兜底，调用方对返回 0 必须重读重试或报错，不得静默吞掉。
 * updateById 是整行更新（业务列全量 SET，null 覆盖），调用方必须先读后改。
 * courseIds/scopeDeptIds 为 JSON 整块 text，整块读写不作查询过滤；
 * active 才可报名、报名课程须在清单内由应用层保证。
 */
@RequiredArgsConstructor
@Repository
public class HrTrainingPlanRepositoryImpl implements HrTrainingPlanRepository {

    private final HrTrainingPlanMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    @Override
    public HrTrainingPlan selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<HrTrainingPlan> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrTrainingPlan::getId, id)
                .eq(HrTrainingPlan::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return mapper.selectOne(wrapper);
    }

    @Override
    public PageResult<HrTrainingPlan> selectPage(int pageNum, int pageSize, HrTrainingPlan condition) {
        LambdaQueryWrapper<HrTrainingPlan> wrapper = buildWrapper(condition);
        wrapper.orderByDesc(HrTrainingPlan::getCreateTime).orderByDesc(HrTrainingPlan::getId);
        Page<HrTrainingPlan> page = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(page.getRecords(), page.getTotal(), pageNum, pageSize);
    }

    @Override
    public Long insert(HrTrainingPlan entity) {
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
    public int updateById(HrTrainingPlan entity) {
        if (entity == null || entity.getId() == null || entity.getRevision() == null) {
            return 0;
        }
        LambdaUpdateWrapper<HrTrainingPlan> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(HrTrainingPlan::getId, entity.getId())
                .eq(HrTrainingPlan::getRevision, entity.getRevision())
                .eq(HrTrainingPlan::getDelFlag, NOT_DELETED)
                .set(HrTrainingPlan::getRevision, entity.getRevision() + 1)
                .set(HrTrainingPlan::getUpdateTime, LocalDateTime.now())
                .set(HrTrainingPlan::getName, entity.getName())
                .set(HrTrainingPlan::getYear, entity.getYear())
                .set(HrTrainingPlan::getCourseIds, entity.getCourseIds())
                .set(HrTrainingPlan::getBudget, entity.getBudget())
                .set(HrTrainingPlan::getScopeDeptIds, entity.getScopeDeptIds())
                .set(HrTrainingPlan::getStatus, entity.getStatus())
                .set(HrTrainingPlan::getProcessInstanceId, entity.getProcessInstanceId())
                .set(HrTrainingPlan::getRemark, entity.getRemark())
                .set(HrTrainingPlan::getUpdateBy, entity.getUpdateBy());
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids, String operator) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<HrTrainingPlan> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(HrTrainingPlan::getId, ids)
                .eq(HrTrainingPlan::getDelFlag, NOT_DELETED)
                .set(HrTrainingPlan::getDelFlag, DELETED)
                .set(HrTrainingPlan::getUpdateBy, operator)
                .set(HrTrainingPlan::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    private LambdaQueryWrapper<HrTrainingPlan> buildWrapper(HrTrainingPlan condition) {
        LambdaQueryWrapper<HrTrainingPlan> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrTrainingPlan::getDelFlag, NOT_DELETED);
        if (condition == null) {
            return wrapper;
        }
        wrapper
                .eq(condition.getYear() != null, HrTrainingPlan::getYear, condition.getYear())
                .eq(StringUtils.isNotBlank(condition.getName()), HrTrainingPlan::getName, condition.getName())
                .eq(StringUtils.isNotBlank(condition.getStatus()), HrTrainingPlan::getStatus, condition.getStatus())
                .eq(StringUtils.isNotBlank(condition.getProcessInstanceId()), HrTrainingPlan::getProcessInstanceId, condition.getProcessInstanceId());
        return wrapper;
    }
}
