package org.flowengine.hr.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.core.entity.HrReminder;
import org.flowengine.hr.domain.core.repository.HrReminderRepository;
import org.flowengine.infrastructure.hr.mapper.HrReminderMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 人事提醒（生日/周年/转正/合同/证照/退休）仓储实现。
 * 20261117-chenweihua：显式 del_flag 条件与显式逻辑删除（不加 @TableLogic）；
 * 乐观锁显式 WHERE revision=? 且 SET revision+1（不加 @Version），返回 0 即版本冲突或已删除。
 * updateById 是整行更新（业务列全量 SET，null 覆盖），调用方必须先读后改。
 */
@RequiredArgsConstructor
@Repository
public class HrReminderRepositoryImpl implements HrReminderRepository {

    private final HrReminderMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    @Override
    public HrReminder selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<HrReminder> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrReminder::getId, id)
                .eq(HrReminder::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return mapper.selectOne(wrapper);
    }

    @Override
    public PageResult<HrReminder> selectPage(int pageNum, int pageSize, HrReminder condition) {
        LambdaQueryWrapper<HrReminder> wrapper = buildWrapper(condition);
        wrapper.orderByDesc(HrReminder::getCreateTime).orderByDesc(HrReminder::getId);
        Page<HrReminder> page = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(page.getRecords(), page.getTotal(), pageNum, pageSize);
    }

    @Override
    public Long insert(HrReminder entity) {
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
    public int updateById(HrReminder entity) {
        if (entity == null || entity.getId() == null || entity.getRevision() == null) {
            return 0;
        }
        LambdaUpdateWrapper<HrReminder> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(HrReminder::getId, entity.getId())
                .eq(HrReminder::getRevision, entity.getRevision())
                .eq(HrReminder::getDelFlag, NOT_DELETED)
                .set(HrReminder::getRevision, entity.getRevision() + 1)
                .set(HrReminder::getUpdateTime, LocalDateTime.now())
                .set(HrReminder::getKind, entity.getKind())
                .set(HrReminder::getUserId, entity.getUserId())
                .set(HrReminder::getUserName, entity.getUserName())
                .set(HrReminder::getDueDate, entity.getDueDate())
                .set(HrReminder::getContent, entity.getContent())
                .set(HrReminder::getHandled, entity.getHandled())
                .set(HrReminder::getRemark, entity.getRemark())
                .set(HrReminder::getUpdateBy, entity.getUpdateBy());
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids, String operator) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<HrReminder> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(HrReminder::getId, ids)
                .eq(HrReminder::getDelFlag, NOT_DELETED)
                .set(HrReminder::getDelFlag, DELETED)
                .set(HrReminder::getUpdateBy, operator)
                .set(HrReminder::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    private LambdaQueryWrapper<HrReminder> buildWrapper(HrReminder condition) {
        LambdaQueryWrapper<HrReminder> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrReminder::getDelFlag, NOT_DELETED);
        if (condition == null) {
            return wrapper;
        }
        wrapper
                .eq(StringUtils.isNotBlank(condition.getKind()), HrReminder::getKind, condition.getKind())
                .eq(condition.getUserId() != null, HrReminder::getUserId, condition.getUserId())
                .like(StringUtils.isNotBlank(condition.getUserName()), HrReminder::getUserName, condition.getUserName())
                .eq(condition.getDueDate() != null, HrReminder::getDueDate, condition.getDueDate())
                .eq(condition.getHandled() != null, HrReminder::getHandled, condition.getHandled());
        return wrapper;
    }
}
