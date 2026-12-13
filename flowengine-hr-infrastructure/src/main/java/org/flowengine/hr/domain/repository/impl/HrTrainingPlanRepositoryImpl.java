package org.flowengine.hr.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.hr.domain.talent.entity.HrTrainingPlan;
import org.flowengine.hr.domain.talent.repository.HrTrainingPlanRepository;
import org.flowengine.infrastructure.hr.mapper.HrTrainingPlanMapper;
import org.flowengine.infrastructure.hr.persistence.HrTrainingPlanPO;
import org.flowengine.infrastructure.hr.persistence.converter.HrTrainingPlanConverter;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 培训计划仓储实现。
 * 显式 del_flag 条件与显式逻辑删除（不加 @TableLogic）；
 * 乐观锁显式 WHERE revision=? 且 SET revision+1（不加 @Version），返回 0 即版本冲突或已删除——
 * 状态机推进并发安全靠它兜底，调用方对返回 0 必须重读重试或报错，不得静默吞掉。
 * updateById 是整行更新（业务列全量 SET，null 覆盖），调用方必须先读后改。
 * courseIds/scopeDeptIds 为 JSON 整块 text，整块读写不作查询过滤；
 * active 才可报名、报名课程须在清单内由应用层保证。
 * M4 H2：Mapper 挂 HrTrainingPlanPO，经 HrTrainingPlanConverter 出入；端口签名与 SQL 口径不变。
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
        LambdaQueryWrapper<HrTrainingPlanPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrTrainingPlanPO::getId, id)
                .eq(HrTrainingPlanPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return HrTrainingPlanConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public PageResult<HrTrainingPlan> selectPage(int pageNum, int pageSize, HrTrainingPlan condition) {
        LambdaQueryWrapper<HrTrainingPlanPO> wrapper = buildWrapper(condition);
        wrapper.orderByDesc(HrTrainingPlanPO::getCreateTime).orderByDesc(HrTrainingPlanPO::getId);
        Page<HrTrainingPlanPO> page = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(page.getRecords().stream().map(HrTrainingPlanConverter::toDomain).toList(), page.getTotal(), pageNum, pageSize);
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
        HrTrainingPlanPO po = HrTrainingPlanConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int updateById(HrTrainingPlan entity) {
        if (entity == null || entity.getId() == null || entity.getRevision() == null) {
            return 0;
        }
        LambdaUpdateWrapper<HrTrainingPlanPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(HrTrainingPlanPO::getId, entity.getId())
                .eq(HrTrainingPlanPO::getRevision, entity.getRevision())
                .eq(HrTrainingPlanPO::getDelFlag, NOT_DELETED)
                .set(HrTrainingPlanPO::getRevision, entity.getRevision() + 1)
                .set(HrTrainingPlanPO::getUpdateTime, LocalDateTime.now())
                .set(HrTrainingPlanPO::getName, entity.getName())
                .set(HrTrainingPlanPO::getYear, entity.getYear())
                .set(HrTrainingPlanPO::getCourseIds, entity.getCourseIds())
                .set(HrTrainingPlanPO::getBudget, entity.getBudget())
                .set(HrTrainingPlanPO::getScopeDeptIds, entity.getScopeDeptIds())
                .set(HrTrainingPlanPO::getStatus, entity.getStatus())
                .set(HrTrainingPlanPO::getProcessInstanceId, entity.getProcessInstanceId())
                .set(HrTrainingPlanPO::getRemark, entity.getRemark())
                .set(HrTrainingPlanPO::getUpdateBy, entity.getUpdateBy());
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids, String operator) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<HrTrainingPlanPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(HrTrainingPlanPO::getId, ids)
                .eq(HrTrainingPlanPO::getDelFlag, NOT_DELETED)
                .set(HrTrainingPlanPO::getDelFlag, DELETED)
                .set(HrTrainingPlanPO::getUpdateBy, operator)
                .set(HrTrainingPlanPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    private LambdaQueryWrapper<HrTrainingPlanPO> buildWrapper(HrTrainingPlan condition) {
        LambdaQueryWrapper<HrTrainingPlanPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrTrainingPlanPO::getDelFlag, NOT_DELETED);
        if (condition == null) {
            return wrapper;
        }
        wrapper
                .eq(condition.getYear() != null, HrTrainingPlanPO::getYear, condition.getYear())
                .eq(StringUtils.isNotBlank(condition.getName()), HrTrainingPlanPO::getName, condition.getName())
                .eq(StringUtils.isNotBlank(condition.getStatus()), HrTrainingPlanPO::getStatus, condition.getStatus())
                .eq(StringUtils.isNotBlank(condition.getProcessInstanceId()), HrTrainingPlanPO::getProcessInstanceId, condition.getProcessInstanceId());
        return wrapper;
    }
}
