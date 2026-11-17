package org.flowengine.hr.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.payroll.entity.HrSalaryProfileVersion;
import org.flowengine.hr.domain.payroll.repository.HrSalaryProfileVersionRepository;
import org.flowengine.infrastructure.hr.mapper.HrSalaryProfileVersionMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 定薪版本仓储实现。
 * 20261117-chenweihua：显式 del_flag 条件与显式逻辑删除（不加 @TableLogic）；
 * 乐观锁显式 WHERE revision=? 且 SET revision+1（不加 @Version），返回 0 即版本冲突或已删除。
 * updateById 是整行更新（业务列全量 SET，null 覆盖），调用方必须先读后改。
 * items 为 JSON 整块 text，整块读写不作查询过滤；版本链按 profile_id + effect_date 时序（契约无 parentId）。
 */
@RequiredArgsConstructor
@Repository
public class HrSalaryProfileVersionRepositoryImpl implements HrSalaryProfileVersionRepository {

    private final HrSalaryProfileVersionMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    @Override
    public HrSalaryProfileVersion selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<HrSalaryProfileVersion> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrSalaryProfileVersion::getId, id)
                .eq(HrSalaryProfileVersion::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return mapper.selectOne(wrapper);
    }

    @Override
    public PageResult<HrSalaryProfileVersion> selectPage(int pageNum, int pageSize, HrSalaryProfileVersion condition) {
        LambdaQueryWrapper<HrSalaryProfileVersion> wrapper = buildWrapper(condition);
        wrapper.orderByDesc(HrSalaryProfileVersion::getCreateTime).orderByDesc(HrSalaryProfileVersion::getId);
        Page<HrSalaryProfileVersion> page = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(page.getRecords(), page.getTotal(), pageNum, pageSize);
    }

    @Override
    public Long insert(HrSalaryProfileVersion entity) {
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
    public int updateById(HrSalaryProfileVersion entity) {
        if (entity == null || entity.getId() == null || entity.getRevision() == null) {
            return 0;
        }
        LambdaUpdateWrapper<HrSalaryProfileVersion> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(HrSalaryProfileVersion::getId, entity.getId())
                .eq(HrSalaryProfileVersion::getRevision, entity.getRevision())
                .eq(HrSalaryProfileVersion::getDelFlag, NOT_DELETED)
                .set(HrSalaryProfileVersion::getRevision, entity.getRevision() + 1)
                .set(HrSalaryProfileVersion::getUpdateTime, LocalDateTime.now())
                .set(HrSalaryProfileVersion::getProfileId, entity.getProfileId())
                .set(HrSalaryProfileVersion::getEffectDate, entity.getEffectDate())
                .set(HrSalaryProfileVersion::getItems, entity.getItems())
                .set(HrSalaryProfileVersion::getSourceDoc, entity.getSourceDoc())
                .set(HrSalaryProfileVersion::getRemark, entity.getRemark())
                .set(HrSalaryProfileVersion::getUpdateBy, entity.getUpdateBy());
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids, String operator) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<HrSalaryProfileVersion> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(HrSalaryProfileVersion::getId, ids)
                .eq(HrSalaryProfileVersion::getDelFlag, NOT_DELETED)
                .set(HrSalaryProfileVersion::getDelFlag, DELETED)
                .set(HrSalaryProfileVersion::getUpdateBy, operator)
                .set(HrSalaryProfileVersion::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public List<HrSalaryProfileVersion> selectByProfileId(Long profileId) {
        if (profileId == null) {
            return List.of();
        }
        LambdaQueryWrapper<HrSalaryProfileVersion> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrSalaryProfileVersion::getProfileId, profileId)
                .eq(HrSalaryProfileVersion::getDelFlag, NOT_DELETED)
                .orderByDesc(HrSalaryProfileVersion::getEffectDate)
                .orderByDesc(HrSalaryProfileVersion::getId);
        return mapper.selectList(wrapper);
    }

    private LambdaQueryWrapper<HrSalaryProfileVersion> buildWrapper(HrSalaryProfileVersion condition) {
        LambdaQueryWrapper<HrSalaryProfileVersion> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrSalaryProfileVersion::getDelFlag, NOT_DELETED);
        if (condition == null) {
            return wrapper;
        }
        wrapper
                .eq(condition.getProfileId() != null, HrSalaryProfileVersion::getProfileId, condition.getProfileId())
                .eq(condition.getEffectDate() != null, HrSalaryProfileVersion::getEffectDate, condition.getEffectDate())
                .eq(StringUtils.isNotBlank(condition.getSourceDoc()), HrSalaryProfileVersion::getSourceDoc, condition.getSourceDoc());
        return wrapper;
    }
}
