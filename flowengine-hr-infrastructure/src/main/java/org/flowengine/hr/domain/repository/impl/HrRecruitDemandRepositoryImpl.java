package org.flowengine.hr.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.talent.entity.HrRecruitDemand;
import org.flowengine.hr.domain.talent.repository.HrRecruitDemandRepository;
import org.flowengine.infrastructure.hr.mapper.HrRecruitDemandMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 招聘需求仓储实现。
 * 20261117-chenweihua：显式 del_flag 条件与显式逻辑删除（不加 @TableLogic）；
 * 乐观锁显式 WHERE revision=? 且 SET revision+1（不加 @Version），返回 0 即版本冲突或已删除——
 * 状态机推进并发安全靠它兜底，调用方对返回 0 必须重读重试或报错，不得静默吞掉。
 * updateById 是整行更新（业务列全量 SET，null 覆盖），调用方必须先读后改。
 */
@RequiredArgsConstructor
@Repository
public class HrRecruitDemandRepositoryImpl implements HrRecruitDemandRepository {

    private final HrRecruitDemandMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    @Override
    public HrRecruitDemand selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<HrRecruitDemand> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrRecruitDemand::getId, id)
                .eq(HrRecruitDemand::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return mapper.selectOne(wrapper);
    }

    @Override
    public PageResult<HrRecruitDemand> selectPage(int pageNum, int pageSize, HrRecruitDemand condition) {
        LambdaQueryWrapper<HrRecruitDemand> wrapper = buildWrapper(condition);
        wrapper.orderByDesc(HrRecruitDemand::getCreateTime).orderByDesc(HrRecruitDemand::getId);
        Page<HrRecruitDemand> page = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(page.getRecords(), page.getTotal(), pageNum, pageSize);
    }

    @Override
    public Long insert(HrRecruitDemand entity) {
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
    public int updateById(HrRecruitDemand entity) {
        if (entity == null || entity.getId() == null || entity.getRevision() == null) {
            return 0;
        }
        LambdaUpdateWrapper<HrRecruitDemand> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(HrRecruitDemand::getId, entity.getId())
                .eq(HrRecruitDemand::getRevision, entity.getRevision())
                .eq(HrRecruitDemand::getDelFlag, NOT_DELETED)
                .set(HrRecruitDemand::getRevision, entity.getRevision() + 1)
                .set(HrRecruitDemand::getUpdateTime, LocalDateTime.now())
                .set(HrRecruitDemand::getDeptId, entity.getDeptId())
                .set(HrRecruitDemand::getPostId, entity.getPostId())
                .set(HrRecruitDemand::getHeadcount, entity.getHeadcount())
                .set(HrRecruitDemand::getDeadline, entity.getDeadline())
                .set(HrRecruitDemand::getReason, entity.getReason())
                .set(HrRecruitDemand::getOverReason, entity.getOverReason())
                .set(HrRecruitDemand::getStatus, entity.getStatus())
                .set(HrRecruitDemand::getProcessInstanceId, entity.getProcessInstanceId())
                .set(HrRecruitDemand::getRemark, entity.getRemark())
                .set(HrRecruitDemand::getUpdateBy, entity.getUpdateBy());
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids, String operator) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<HrRecruitDemand> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(HrRecruitDemand::getId, ids)
                .eq(HrRecruitDemand::getDelFlag, NOT_DELETED)
                .set(HrRecruitDemand::getDelFlag, DELETED)
                .set(HrRecruitDemand::getUpdateBy, operator)
                .set(HrRecruitDemand::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    private LambdaQueryWrapper<HrRecruitDemand> buildWrapper(HrRecruitDemand condition) {
        LambdaQueryWrapper<HrRecruitDemand> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrRecruitDemand::getDelFlag, NOT_DELETED);
        if (condition == null) {
            return wrapper;
        }
        wrapper
                .eq(condition.getDeptId() != null, HrRecruitDemand::getDeptId, condition.getDeptId())
                .eq(condition.getPostId() != null, HrRecruitDemand::getPostId, condition.getPostId())
                .eq(StringUtils.isNotBlank(condition.getStatus()), HrRecruitDemand::getStatus, condition.getStatus())
                .eq(StringUtils.isNotBlank(condition.getProcessInstanceId()), HrRecruitDemand::getProcessInstanceId, condition.getProcessInstanceId());
        return wrapper;
    }
}
