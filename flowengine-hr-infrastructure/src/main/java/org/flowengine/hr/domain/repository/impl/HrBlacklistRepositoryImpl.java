package org.flowengine.hr.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.hr.domain.core.entity.HrBlacklist;
import org.flowengine.hr.domain.core.repository.HrBlacklistRepository;
import org.flowengine.infrastructure.hr.mapper.HrBlacklistMapper;
import org.flowengine.infrastructure.hr.persistence.HrBlacklistPO;
import org.flowengine.infrastructure.hr.persistence.converter.HrBlacklistConverter;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 人事黑名单（入职查重依据）仓储实现。
 * 显式 del_flag 条件与显式逻辑删除（不加 @TableLogic）；
 * 乐观锁显式 WHERE revision=? 且 SET revision+1（不加 @Version），返回 0 即版本冲突或已删除。
 * updateById 是整行更新（业务列全量 SET，null 覆盖），调用方必须先读后改。
 * M4 H1：Mapper 挂 HrBlacklistPO，经 HrBlacklistConverter 出入；端口签名与 SQL 口径不变。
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
        LambdaQueryWrapper<HrBlacklistPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrBlacklistPO::getId, id)
                .eq(HrBlacklistPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return HrBlacklistConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public PageResult<HrBlacklist> selectPage(int pageNum, int pageSize, HrBlacklist condition) {
        LambdaQueryWrapper<HrBlacklistPO> wrapper = buildWrapper(condition);
        wrapper.orderByDesc(HrBlacklistPO::getCreateTime).orderByDesc(HrBlacklistPO::getId);
        Page<HrBlacklistPO> page = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(page.getRecords().stream().map(HrBlacklistConverter::toDomain).toList(), page.getTotal(), pageNum, pageSize);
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
        HrBlacklistPO po = HrBlacklistConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int updateById(HrBlacklist entity) {
        if (entity == null || entity.getId() == null || entity.getRevision() == null) {
            return 0;
        }
        LambdaUpdateWrapper<HrBlacklistPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(HrBlacklistPO::getId, entity.getId())
                .eq(HrBlacklistPO::getRevision, entity.getRevision())
                .eq(HrBlacklistPO::getDelFlag, NOT_DELETED)
                .set(HrBlacklistPO::getRevision, entity.getRevision() + 1)
                .set(HrBlacklistPO::getUpdateTime, LocalDateTime.now())
                .set(HrBlacklistPO::getName, entity.getName())
                .set(HrBlacklistPO::getPhone, entity.getPhone())
                .set(HrBlacklistPO::getReason, entity.getReason())
                .set(HrBlacklistPO::getAttachments, entity.getAttachments())
                .set(HrBlacklistPO::getRemark, entity.getRemark())
                .set(HrBlacklistPO::getUpdateBy, entity.getUpdateBy());
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids, String operator) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<HrBlacklistPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(HrBlacklistPO::getId, ids)
                .eq(HrBlacklistPO::getDelFlag, NOT_DELETED)
                .set(HrBlacklistPO::getDelFlag, DELETED)
                .set(HrBlacklistPO::getUpdateBy, operator)
                .set(HrBlacklistPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    private LambdaQueryWrapper<HrBlacklistPO> buildWrapper(HrBlacklist condition) {
        LambdaQueryWrapper<HrBlacklistPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrBlacklistPO::getDelFlag, NOT_DELETED);
        if (condition == null) {
            return wrapper;
        }
        wrapper
                .like(StringUtils.isNotBlank(condition.getName()), HrBlacklistPO::getName, condition.getName())
                .eq(StringUtils.isNotBlank(condition.getPhone()), HrBlacklistPO::getPhone, condition.getPhone());
        return wrapper;
    }
}
