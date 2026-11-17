package org.flowengine.hr.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.talent.entity.HrJobPosting;
import org.flowengine.hr.domain.talent.repository.HrJobPostingRepository;
import org.flowengine.infrastructure.hr.mapper.HrJobPostingMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 职位发布仓储实现。
 * 20261117-chenweihua：显式 del_flag 条件与显式逻辑删除（不加 @TableLogic）；
 * 乐观锁显式 WHERE revision=? 且 SET revision+1（不加 @Version），返回 0 即版本冲突或已删除——
 * 状态机推进并发安全靠它兜底，调用方对返回 0 必须重读重试或报错，不得静默吞掉。
 * updateById 是整行更新（业务列全量 SET，null 覆盖），调用方必须先读后改。
 */
@RequiredArgsConstructor
@Repository
public class HrJobPostingRepositoryImpl implements HrJobPostingRepository {

    private final HrJobPostingMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    @Override
    public HrJobPosting selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<HrJobPosting> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrJobPosting::getId, id)
                .eq(HrJobPosting::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return mapper.selectOne(wrapper);
    }

    @Override
    public PageResult<HrJobPosting> selectPage(int pageNum, int pageSize, HrJobPosting condition) {
        LambdaQueryWrapper<HrJobPosting> wrapper = buildWrapper(condition);
        wrapper.orderByDesc(HrJobPosting::getCreateTime).orderByDesc(HrJobPosting::getId);
        Page<HrJobPosting> page = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(page.getRecords(), page.getTotal(), pageNum, pageSize);
    }

    @Override
    public Long insert(HrJobPosting entity) {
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
    public int updateById(HrJobPosting entity) {
        if (entity == null || entity.getId() == null || entity.getRevision() == null) {
            return 0;
        }
        LambdaUpdateWrapper<HrJobPosting> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(HrJobPosting::getId, entity.getId())
                .eq(HrJobPosting::getRevision, entity.getRevision())
                .eq(HrJobPosting::getDelFlag, NOT_DELETED)
                .set(HrJobPosting::getRevision, entity.getRevision() + 1)
                .set(HrJobPosting::getUpdateTime, LocalDateTime.now())
                .set(HrJobPosting::getDemandId, entity.getDemandId())
                .set(HrJobPosting::getTitle, entity.getTitle())
                .set(HrJobPosting::getJd, entity.getJd())
                .set(HrJobPosting::getRequirements, entity.getRequirements())
                .set(HrJobPosting::getSalaryMin, entity.getSalaryMin())
                .set(HrJobPosting::getSalaryMax, entity.getSalaryMax())
                .set(HrJobPosting::getLocation, entity.getLocation())
                .set(HrJobPosting::getChannel, entity.getChannel())
                .set(HrJobPosting::getStatus, entity.getStatus())
                .set(HrJobPosting::getRemark, entity.getRemark())
                .set(HrJobPosting::getUpdateBy, entity.getUpdateBy());
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids, String operator) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<HrJobPosting> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(HrJobPosting::getId, ids)
                .eq(HrJobPosting::getDelFlag, NOT_DELETED)
                .set(HrJobPosting::getDelFlag, DELETED)
                .set(HrJobPosting::getUpdateBy, operator)
                .set(HrJobPosting::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public List<HrJobPosting> selectByDemandId(Long demandId) {
        if (demandId == null) {
            return List.of();
        }
        LambdaQueryWrapper<HrJobPosting> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrJobPosting::getDemandId, demandId)
                .eq(HrJobPosting::getDelFlag, NOT_DELETED)
                .orderByDesc(HrJobPosting::getCreateTime)
                .orderByDesc(HrJobPosting::getId);
        return mapper.selectList(wrapper);
    }

    private LambdaQueryWrapper<HrJobPosting> buildWrapper(HrJobPosting condition) {
        LambdaQueryWrapper<HrJobPosting> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrJobPosting::getDelFlag, NOT_DELETED);
        if (condition == null) {
            return wrapper;
        }
        wrapper
                .eq(condition.getDemandId() != null, HrJobPosting::getDemandId, condition.getDemandId())
                .eq(StringUtils.isNotBlank(condition.getTitle()), HrJobPosting::getTitle, condition.getTitle())
                .eq(StringUtils.isNotBlank(condition.getLocation()), HrJobPosting::getLocation, condition.getLocation())
                .eq(StringUtils.isNotBlank(condition.getChannel()), HrJobPosting::getChannel, condition.getChannel())
                .eq(StringUtils.isNotBlank(condition.getStatus()), HrJobPosting::getStatus, condition.getStatus());
        return wrapper;
    }
}
