package org.flowengine.hr.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.hr.domain.attendance.entity.HrPunchRecord;
import org.flowengine.hr.domain.attendance.repository.HrPunchRecordRepository;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.infrastructure.hr.mapper.HrPunchRecordMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 打卡记录仓储实现。
 * 20261117-chenweihua：显式 del_flag 条件与显式逻辑删除（不加 @TableLogic）；
 * 乐观锁显式 WHERE revision=? 且 SET revision+1（不加 @Version），返回 0 即版本冲突或已删除。
 * updateById 是整行更新（业务列全量 SET，null 覆盖），调用方必须先读后改。
 */
@RequiredArgsConstructor
@Repository
public class HrPunchRecordRepositoryImpl implements HrPunchRecordRepository {

    private final HrPunchRecordMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    @Override
    public HrPunchRecord selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<HrPunchRecord> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrPunchRecord::getId, id)
                .eq(HrPunchRecord::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return mapper.selectOne(wrapper);
    }

    @Override
    public PageResult<HrPunchRecord> selectPage(int pageNum, int pageSize, HrPunchRecord condition) {
        LambdaQueryWrapper<HrPunchRecord> wrapper = buildWrapper(condition);
        wrapper.orderByDesc(HrPunchRecord::getCreateTime).orderByDesc(HrPunchRecord::getId);
        Page<HrPunchRecord> page = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(page.getRecords(), page.getTotal(), pageNum, pageSize);
    }

    @Override
    public Long insert(HrPunchRecord entity) {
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
    public int updateById(HrPunchRecord entity) {
        if (entity == null || entity.getId() == null || entity.getRevision() == null) {
            return 0;
        }
        LambdaUpdateWrapper<HrPunchRecord> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(HrPunchRecord::getId, entity.getId())
                .eq(HrPunchRecord::getRevision, entity.getRevision())
                .eq(HrPunchRecord::getDelFlag, NOT_DELETED)
                .set(HrPunchRecord::getRevision, entity.getRevision() + 1)
                .set(HrPunchRecord::getUpdateTime, LocalDateTime.now())
                .set(HrPunchRecord::getUserId, entity.getUserId())
                .set(HrPunchRecord::getPunchTime, entity.getPunchTime())
                .set(HrPunchRecord::getSource, entity.getSource())
                .set(HrPunchRecord::getRemark, entity.getRemark())
                .set(HrPunchRecord::getUpdateBy, entity.getUpdateBy());
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids, String operator) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<HrPunchRecord> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(HrPunchRecord::getId, ids)
                .eq(HrPunchRecord::getDelFlag, NOT_DELETED)
                .set(HrPunchRecord::getDelFlag, DELETED)
                .set(HrPunchRecord::getUpdateBy, operator)
                .set(HrPunchRecord::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public List<HrPunchRecord> selectByUserDateRange(Long userId, LocalDateTime from, LocalDateTime to) {
        if (userId == null || from == null || to == null) {
            return List.of();
        }
        LambdaQueryWrapper<HrPunchRecord> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrPunchRecord::getUserId, userId)
                .between(HrPunchRecord::getPunchTime, from, to)
                .eq(HrPunchRecord::getDelFlag, NOT_DELETED)
                .orderByAsc(HrPunchRecord::getPunchTime)
                .orderByAsc(HrPunchRecord::getId);
        return mapper.selectList(wrapper);
    }

    private LambdaQueryWrapper<HrPunchRecord> buildWrapper(HrPunchRecord condition) {
        LambdaQueryWrapper<HrPunchRecord> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrPunchRecord::getDelFlag, NOT_DELETED);
        if (condition == null) {
            return wrapper;
        }
        wrapper
                .eq(condition.getUserId() != null, HrPunchRecord::getUserId, condition.getUserId())
                .eq(StringUtils.isNotBlank(condition.getSource()), HrPunchRecord::getSource, condition.getSource());
        return wrapper;
    }
}
