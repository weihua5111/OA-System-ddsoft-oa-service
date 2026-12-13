package org.flowengine.hr.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.hr.domain.core.entity.HrReminder;
import org.flowengine.hr.domain.core.repository.HrReminderRepository;
import org.flowengine.infrastructure.hr.mapper.HrReminderMapper;
import org.flowengine.infrastructure.hr.persistence.HrReminderPO;
import org.flowengine.infrastructure.hr.persistence.converter.HrReminderConverter;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 人事提醒（生日/周年/转正/合同/证照/退休）仓储实现。
 * 显式 del_flag 条件与显式逻辑删除（不加 @TableLogic）；
 * 乐观锁显式 WHERE revision=? 且 SET revision+1（不加 @Version），返回 0 即版本冲突或已删除。
 * updateById 是整行更新（业务列全量 SET，null 覆盖），调用方必须先读后改。
 * M4 H2：Mapper 挂 HrReminderPO，经 HrReminderConverter 出入；端口签名与 SQL 口径不变。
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
        LambdaQueryWrapper<HrReminderPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrReminderPO::getId, id)
                .eq(HrReminderPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return HrReminderConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public PageResult<HrReminder> selectPage(int pageNum, int pageSize, HrReminder condition) {
        LambdaQueryWrapper<HrReminderPO> wrapper = buildWrapper(condition);
        wrapper.orderByDesc(HrReminderPO::getCreateTime).orderByDesc(HrReminderPO::getId);
        Page<HrReminderPO> page = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(page.getRecords().stream().map(HrReminderConverter::toDomain).toList(), page.getTotal(), pageNum, pageSize);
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
        HrReminderPO po = HrReminderConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int updateById(HrReminder entity) {
        if (entity == null || entity.getId() == null || entity.getRevision() == null) {
            return 0;
        }
        LambdaUpdateWrapper<HrReminderPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(HrReminderPO::getId, entity.getId())
                .eq(HrReminderPO::getRevision, entity.getRevision())
                .eq(HrReminderPO::getDelFlag, NOT_DELETED)
                .set(HrReminderPO::getRevision, entity.getRevision() + 1)
                .set(HrReminderPO::getUpdateTime, LocalDateTime.now())
                .set(HrReminderPO::getKind, entity.getKind())
                .set(HrReminderPO::getUserId, entity.getUserId())
                .set(HrReminderPO::getUserName, entity.getUserName())
                .set(HrReminderPO::getDueDate, entity.getDueDate())
                .set(HrReminderPO::getContent, entity.getContent())
                .set(HrReminderPO::getHandled, entity.getHandled())
                .set(HrReminderPO::getRemark, entity.getRemark())
                .set(HrReminderPO::getUpdateBy, entity.getUpdateBy());
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids, String operator) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<HrReminderPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(HrReminderPO::getId, ids)
                .eq(HrReminderPO::getDelFlag, NOT_DELETED)
                .set(HrReminderPO::getDelFlag, DELETED)
                .set(HrReminderPO::getUpdateBy, operator)
                .set(HrReminderPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    private LambdaQueryWrapper<HrReminderPO> buildWrapper(HrReminder condition) {
        LambdaQueryWrapper<HrReminderPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrReminderPO::getDelFlag, NOT_DELETED);
        if (condition == null) {
            return wrapper;
        }
        wrapper
                .eq(StringUtils.isNotBlank(condition.getKind()), HrReminderPO::getKind, condition.getKind())
                .eq(condition.getUserId() != null, HrReminderPO::getUserId, condition.getUserId())
                .like(StringUtils.isNotBlank(condition.getUserName()), HrReminderPO::getUserName, condition.getUserName())
                .eq(condition.getDueDate() != null, HrReminderPO::getDueDate, condition.getDueDate())
                .eq(condition.getHandled() != null, HrReminderPO::getHandled, condition.getHandled());
        return wrapper;
    }
}
