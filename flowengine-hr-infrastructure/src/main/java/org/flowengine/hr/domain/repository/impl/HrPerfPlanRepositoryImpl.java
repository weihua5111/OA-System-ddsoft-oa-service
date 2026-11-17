package org.flowengine.hr.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.talent.entity.HrPerfPlan;
import org.flowengine.hr.domain.talent.repository.HrPerfPlanRepository;
import org.flowengine.infrastructure.hr.mapper.HrPerfPlanMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 绩效方案仓储实现。
 * 20261117-chenweihua：显式 del_flag 条件与显式逻辑删除（不加 @TableLogic）；
 * 乐观锁显式 WHERE revision=? 且 SET revision+1（不加 @Version），返回 0 即版本冲突或已删除——
 * 状态机推进并发安全靠它兜底，调用方对返回 0 必须重读重试或报错，不得静默吞掉。
 * updateById 是整行更新（业务列全量 SET，null 覆盖），调用方必须先读后改。
 * scopeDeptIds/items/gradeRatios 为 JSON 整块 text，整块读写不作查询过滤；
 * 激活前权重合计 100 与等级比例合计 100 校验由应用层（PP2 靶）。
 */
@RequiredArgsConstructor
@Repository
public class HrPerfPlanRepositoryImpl implements HrPerfPlanRepository {

    private final HrPerfPlanMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    @Override
    public HrPerfPlan selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<HrPerfPlan> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrPerfPlan::getId, id)
                .eq(HrPerfPlan::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return mapper.selectOne(wrapper);
    }

    @Override
    public PageResult<HrPerfPlan> selectPage(int pageNum, int pageSize, HrPerfPlan condition) {
        LambdaQueryWrapper<HrPerfPlan> wrapper = buildWrapper(condition);
        wrapper.orderByDesc(HrPerfPlan::getCreateTime).orderByDesc(HrPerfPlan::getId);
        Page<HrPerfPlan> page = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(page.getRecords(), page.getTotal(), pageNum, pageSize);
    }

    @Override
    public Long insert(HrPerfPlan entity) {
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
    public int updateById(HrPerfPlan entity) {
        if (entity == null || entity.getId() == null || entity.getRevision() == null) {
            return 0;
        }
        LambdaUpdateWrapper<HrPerfPlan> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(HrPerfPlan::getId, entity.getId())
                .eq(HrPerfPlan::getRevision, entity.getRevision())
                .eq(HrPerfPlan::getDelFlag, NOT_DELETED)
                .set(HrPerfPlan::getRevision, entity.getRevision() + 1)
                .set(HrPerfPlan::getUpdateTime, LocalDateTime.now())
                .set(HrPerfPlan::getName, entity.getName())
                .set(HrPerfPlan::getCycle, entity.getCycle())
                .set(HrPerfPlan::getScopeDeptIds, entity.getScopeDeptIds())
                .set(HrPerfPlan::getItems, entity.getItems())
                .set(HrPerfPlan::getGradeRatios, entity.getGradeRatios())
                .set(HrPerfPlan::getStatus, entity.getStatus())
                .set(HrPerfPlan::getProcessInstanceId, entity.getProcessInstanceId())
                .set(HrPerfPlan::getRemark, entity.getRemark())
                .set(HrPerfPlan::getUpdateBy, entity.getUpdateBy());
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids, String operator) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<HrPerfPlan> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(HrPerfPlan::getId, ids)
                .eq(HrPerfPlan::getDelFlag, NOT_DELETED)
                .set(HrPerfPlan::getDelFlag, DELETED)
                .set(HrPerfPlan::getUpdateBy, operator)
                .set(HrPerfPlan::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    private LambdaQueryWrapper<HrPerfPlan> buildWrapper(HrPerfPlan condition) {
        LambdaQueryWrapper<HrPerfPlan> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrPerfPlan::getDelFlag, NOT_DELETED);
        if (condition == null) {
            return wrapper;
        }
        wrapper
                .eq(StringUtils.isNotBlank(condition.getName()), HrPerfPlan::getName, condition.getName())
                .eq(StringUtils.isNotBlank(condition.getCycle()), HrPerfPlan::getCycle, condition.getCycle())
                .eq(StringUtils.isNotBlank(condition.getStatus()), HrPerfPlan::getStatus, condition.getStatus())
                .eq(StringUtils.isNotBlank(condition.getProcessInstanceId()), HrPerfPlan::getProcessInstanceId, condition.getProcessInstanceId());
        return wrapper;
    }
}
