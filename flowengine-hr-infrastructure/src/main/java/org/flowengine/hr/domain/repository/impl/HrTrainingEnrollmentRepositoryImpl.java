package org.flowengine.hr.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.talent.entity.HrTrainingEnrollment;
import org.flowengine.hr.domain.talent.repository.HrTrainingEnrollmentRepository;
import org.flowengine.infrastructure.hr.mapper.HrTrainingEnrollmentMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 培训报名仓储实现。
 * 20261117-chenweihua：显式 del_flag 条件与显式逻辑删除（不加 @TableLogic）；
 * 乐观锁显式 WHERE revision=? 且 SET revision+1（不加 @Version），返回 0 即版本冲突或已删除——
 * 状态机推进并发安全靠它兜底，调用方对返回 0 必须重读重试或报错，不得静默吞掉。
 * updateById 是整行更新（业务列全量 SET，null 覆盖），调用方必须先读后改。
 * certificate 为 JSON 整块 text，整块读写不作查询过滤；
 * 防重口径为三键唯一 (plan_id, course_id, user_id) WHERE del_flag='0' 部分唯一索引库级兜底
 * （以冻结种子「同人同计划 3 门课」为准，见 V20261117_11 头注释差异 1），
 * 报名前重查防重（selectByPlanId/selectByUserId 供其消费）与 completed 学分沉淀由应用层；
 * 学分汇总口径：应用层对 selectByUserId 结果中 status='completed' 行的 credits 求和得 creditsSum。
 */
@RequiredArgsConstructor
@Repository
public class HrTrainingEnrollmentRepositoryImpl implements HrTrainingEnrollmentRepository {

    private final HrTrainingEnrollmentMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    @Override
    public HrTrainingEnrollment selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<HrTrainingEnrollment> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrTrainingEnrollment::getId, id)
                .eq(HrTrainingEnrollment::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return mapper.selectOne(wrapper);
    }

    @Override
    public PageResult<HrTrainingEnrollment> selectPage(int pageNum, int pageSize, HrTrainingEnrollment condition) {
        LambdaQueryWrapper<HrTrainingEnrollment> wrapper = buildWrapper(condition);
        wrapper.orderByDesc(HrTrainingEnrollment::getCreateTime).orderByDesc(HrTrainingEnrollment::getId);
        Page<HrTrainingEnrollment> page = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(page.getRecords(), page.getTotal(), pageNum, pageSize);
    }

    @Override
    public Long insert(HrTrainingEnrollment entity) {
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
    public int updateById(HrTrainingEnrollment entity) {
        if (entity == null || entity.getId() == null || entity.getRevision() == null) {
            return 0;
        }
        LambdaUpdateWrapper<HrTrainingEnrollment> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(HrTrainingEnrollment::getId, entity.getId())
                .eq(HrTrainingEnrollment::getRevision, entity.getRevision())
                .eq(HrTrainingEnrollment::getDelFlag, NOT_DELETED)
                .set(HrTrainingEnrollment::getRevision, entity.getRevision() + 1)
                .set(HrTrainingEnrollment::getUpdateTime, LocalDateTime.now())
                .set(HrTrainingEnrollment::getPlanId, entity.getPlanId())
                .set(HrTrainingEnrollment::getCourseId, entity.getCourseId())
                .set(HrTrainingEnrollment::getUserId, entity.getUserId())
                .set(HrTrainingEnrollment::getStatus, entity.getStatus())
                .set(HrTrainingEnrollment::getScore, entity.getScore())
                .set(HrTrainingEnrollment::getCredits, entity.getCredits())
                .set(HrTrainingEnrollment::getCertificate, entity.getCertificate())
                .set(HrTrainingEnrollment::getRemark, entity.getRemark())
                .set(HrTrainingEnrollment::getUpdateBy, entity.getUpdateBy());
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids, String operator) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<HrTrainingEnrollment> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(HrTrainingEnrollment::getId, ids)
                .eq(HrTrainingEnrollment::getDelFlag, NOT_DELETED)
                .set(HrTrainingEnrollment::getDelFlag, DELETED)
                .set(HrTrainingEnrollment::getUpdateBy, operator)
                .set(HrTrainingEnrollment::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public List<HrTrainingEnrollment> selectByPlanId(Long planId) {
        if (planId == null) {
            return List.of();
        }
        LambdaQueryWrapper<HrTrainingEnrollment> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrTrainingEnrollment::getPlanId, planId)
                .eq(HrTrainingEnrollment::getDelFlag, NOT_DELETED)
                .orderByDesc(HrTrainingEnrollment::getCreateTime)
                .orderByDesc(HrTrainingEnrollment::getId);
        return mapper.selectList(wrapper);
    }

    @Override
    public List<HrTrainingEnrollment> selectByUserId(Long userId) {
        if (userId == null) {
            return List.of();
        }
        LambdaQueryWrapper<HrTrainingEnrollment> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrTrainingEnrollment::getUserId, userId)
                .eq(HrTrainingEnrollment::getDelFlag, NOT_DELETED)
                .orderByDesc(HrTrainingEnrollment::getCreateTime)
                .orderByDesc(HrTrainingEnrollment::getId);
        return mapper.selectList(wrapper);
    }

    private LambdaQueryWrapper<HrTrainingEnrollment> buildWrapper(HrTrainingEnrollment condition) {
        LambdaQueryWrapper<HrTrainingEnrollment> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrTrainingEnrollment::getDelFlag, NOT_DELETED);
        if (condition == null) {
            return wrapper;
        }
        wrapper
                .eq(condition.getPlanId() != null, HrTrainingEnrollment::getPlanId, condition.getPlanId())
                .eq(condition.getCourseId() != null, HrTrainingEnrollment::getCourseId, condition.getCourseId())
                .eq(condition.getUserId() != null, HrTrainingEnrollment::getUserId, condition.getUserId())
                .eq(StringUtils.isNotBlank(condition.getStatus()), HrTrainingEnrollment::getStatus, condition.getStatus());
        return wrapper;
    }
}
