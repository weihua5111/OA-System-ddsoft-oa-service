package org.flowengine.hr.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.core.entity.HrBlacklist;
import org.flowengine.hr.domain.core.repository.HrBlacklistRepository;
import org.flowengine.infrastructure.hr.mapper.HrBlacklistMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 人事黑名单（入职查重依据）仓储实现。
 * 20261117-chenweihua：显式 del_flag 条件与显式逻辑删除（不加 @TableLogic）；
 * 乐观锁显式 WHERE revision=? 且 SET revision+1（不加 @Version），返回 0 即版本冲突或已删除。
 * updateById 是整行更新（业务列全量 SET，null 覆盖），调用方必须先读后改。
 */
@RequiredArgsConstructor
@Repository
public class HrBlacklistRepositoryImpl implements HrBlacklistRepository {

    private final HrBlacklistMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    @Override
    public HrBlacklist selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<HrBlacklist> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrBlacklist::getId, id)
                .eq(HrBlacklist::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return mapper.selectOne(wrapper);
    }

    @Override
    public PageResult<HrBlacklist> selectPage(int pageNum, int pageSize, HrBlacklist condition) {
        LambdaQueryWrapper<HrBlacklist> wrapper = buildWrapper(condition);
        wrapper.orderByDesc(HrBlacklist::getCreateTime).orderByDesc(HrBlacklist::getId);
        Page<HrBlacklist> page = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(page.getRecords(), page.getTotal(), pageNum, pageSize);
    }

    @Override
    public Long insert(HrBlacklist entity) {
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
    public int updateById(HrBlacklist entity) {
        if (entity == null || entity.getId() == null || entity.getRevision() == null) {
            return 0;
        }
        LambdaUpdateWrapper<HrBlacklist> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(HrBlacklist::getId, entity.getId())
                .eq(HrBlacklist::getRevision, entity.getRevision())
                .eq(HrBlacklist::getDelFlag, NOT_DELETED)
                .set(HrBlacklist::getRevision, entity.getRevision() + 1)
                .set(HrBlacklist::getUpdateTime, LocalDateTime.now())
                .set(HrBlacklist::getName, entity.getName())
                .set(HrBlacklist::getPhone, entity.getPhone())
                .set(HrBlacklist::getReason, entity.getReason())
                .set(HrBlacklist::getAttachments, entity.getAttachments())
                .set(HrBlacklist::getRemark, entity.getRemark())
                .set(HrBlacklist::getUpdateBy, entity.getUpdateBy());
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids, String operator) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<HrBlacklist> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(HrBlacklist::getId, ids)
                .eq(HrBlacklist::getDelFlag, NOT_DELETED)
                .set(HrBlacklist::getDelFlag, DELETED)
                .set(HrBlacklist::getUpdateBy, operator)
                .set(HrBlacklist::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    private LambdaQueryWrapper<HrBlacklist> buildWrapper(HrBlacklist condition) {
        LambdaQueryWrapper<HrBlacklist> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrBlacklist::getDelFlag, NOT_DELETED);
        if (condition == null) {
            return wrapper;
        }
        wrapper
                .like(StringUtils.isNotBlank(condition.getName()), HrBlacklist::getName, condition.getName())
                .eq(StringUtils.isNotBlank(condition.getPhone()), HrBlacklist::getPhone, condition.getPhone());
        return wrapper;
    }
}
