package org.flowengine.hr.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.hr.domain.talent.entity.HrCourse;
import org.flowengine.hr.domain.talent.repository.HrCourseRepository;
import org.flowengine.infrastructure.hr.mapper.HrCourseMapper;
import org.flowengine.infrastructure.hr.persistence.HrCoursePO;
import org.flowengine.infrastructure.hr.persistence.converter.HrCourseConverter;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 培训课程仓储实现。
 * 显式 del_flag 条件与显式逻辑删除（不加 @TableLogic）；
 * 乐观锁显式 WHERE revision=? 且 SET revision+1（不加 @Version），返回 0 即版本冲突或已删除。
 * updateById 是整行更新（业务列全量 SET，null 覆盖），调用方必须先读后改。
 * attachments 为 JSON 整块 text，整块读写不作查询过滤。
 * M4 H2：Mapper 挂 HrCoursePO，经 HrCourseConverter 出入；端口签名与 SQL 口径不变。
 */
@RequiredArgsConstructor
@Repository
public class HrCourseRepositoryImpl implements HrCourseRepository {

    private final HrCourseMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    @Override
    public HrCourse selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<HrCoursePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrCoursePO::getId, id)
                .eq(HrCoursePO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return HrCourseConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public PageResult<HrCourse> selectPage(int pageNum, int pageSize, HrCourse condition) {
        LambdaQueryWrapper<HrCoursePO> wrapper = buildWrapper(condition);
        wrapper.orderByDesc(HrCoursePO::getCreateTime).orderByDesc(HrCoursePO::getId);
        Page<HrCoursePO> page = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(page.getRecords().stream().map(HrCourseConverter::toDomain).toList(), page.getTotal(), pageNum, pageSize);
    }

    @Override
    public Long insert(HrCourse entity) {
        if (entity.getDelFlag() == null) {
            entity.setDelFlag(NOT_DELETED);
        }
        if (entity.getRevision() == null) {
            entity.setRevision(0);
        }
        if (entity.getCreateTime() == null) {
            entity.setCreateTime(LocalDateTime.now());
        }
        HrCoursePO po = HrCourseConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int updateById(HrCourse entity) {
        if (entity == null || entity.getId() == null || entity.getRevision() == null) {
            return 0;
        }
        LambdaUpdateWrapper<HrCoursePO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(HrCoursePO::getId, entity.getId())
                .eq(HrCoursePO::getRevision, entity.getRevision())
                .eq(HrCoursePO::getDelFlag, NOT_DELETED)
                .set(HrCoursePO::getRevision, entity.getRevision() + 1)
                .set(HrCoursePO::getUpdateTime, LocalDateTime.now())
                .set(HrCoursePO::getName, entity.getName())
                .set(HrCoursePO::getCategory, entity.getCategory())
                .set(HrCoursePO::getLecturer, entity.getLecturer())
                .set(HrCoursePO::getHours, entity.getHours())
                .set(HrCoursePO::getCredits, entity.getCredits())
                .set(HrCoursePO::getDescription, entity.getDescription())
                .set(HrCoursePO::getAttachments, entity.getAttachments())
                .set(HrCoursePO::getRemark, entity.getRemark())
                .set(HrCoursePO::getUpdateBy, entity.getUpdateBy());
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids, String operator) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<HrCoursePO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(HrCoursePO::getId, ids)
                .eq(HrCoursePO::getDelFlag, NOT_DELETED)
                .set(HrCoursePO::getDelFlag, DELETED)
                .set(HrCoursePO::getUpdateBy, operator)
                .set(HrCoursePO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    private LambdaQueryWrapper<HrCoursePO> buildWrapper(HrCourse condition) {
        LambdaQueryWrapper<HrCoursePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrCoursePO::getDelFlag, NOT_DELETED);
        if (condition == null) {
            return wrapper;
        }
        wrapper
                .eq(StringUtils.isNotBlank(condition.getName()), HrCoursePO::getName, condition.getName())
                .eq(StringUtils.isNotBlank(condition.getCategory()), HrCoursePO::getCategory, condition.getCategory())
                .eq(StringUtils.isNotBlank(condition.getLecturer()), HrCoursePO::getLecturer, condition.getLecturer());
        return wrapper;
    }
}
