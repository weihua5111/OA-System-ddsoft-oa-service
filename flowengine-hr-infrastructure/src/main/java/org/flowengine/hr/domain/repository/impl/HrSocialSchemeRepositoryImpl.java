package org.flowengine.hr.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.payroll.entity.HrSocialScheme;
import org.flowengine.hr.domain.payroll.repository.HrSocialSchemeRepository;
import org.flowengine.infrastructure.hr.mapper.HrSocialSchemeMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 社保公积金方案仓储实现。
 * 20261117-chenweihua：显式 del_flag 条件与显式逻辑删除（不加 @TableLogic）；
 * 乐观锁显式 WHERE revision=? 且 SET revision+1（不加 @Version），返回 0 即版本冲突或已删除。
 * updateById 是整行更新（业务列全量 SET，null 覆盖），调用方必须先读后改。
 * 比率列为 0~1 小数 BigDecimal（DTO 嵌套 {unit, personal} 拍平列），基数上下限钳位由应用层规则承接。
 */
@RequiredArgsConstructor
@Repository
public class HrSocialSchemeRepositoryImpl implements HrSocialSchemeRepository {

    private final HrSocialSchemeMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    @Override
    public HrSocialScheme selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<HrSocialScheme> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrSocialScheme::getId, id)
                .eq(HrSocialScheme::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return mapper.selectOne(wrapper);
    }

    @Override
    public PageResult<HrSocialScheme> selectPage(int pageNum, int pageSize, HrSocialScheme condition) {
        LambdaQueryWrapper<HrSocialScheme> wrapper = buildWrapper(condition);
        wrapper.orderByDesc(HrSocialScheme::getCreateTime).orderByDesc(HrSocialScheme::getId);
        Page<HrSocialScheme> page = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(page.getRecords(), page.getTotal(), pageNum, pageSize);
    }

    @Override
    public Long insert(HrSocialScheme entity) {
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
    public int updateById(HrSocialScheme entity) {
        if (entity == null || entity.getId() == null || entity.getRevision() == null) {
            return 0;
        }
        LambdaUpdateWrapper<HrSocialScheme> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(HrSocialScheme::getId, entity.getId())
                .eq(HrSocialScheme::getRevision, entity.getRevision())
                .eq(HrSocialScheme::getDelFlag, NOT_DELETED)
                .set(HrSocialScheme::getRevision, entity.getRevision() + 1)
                .set(HrSocialScheme::getUpdateTime, LocalDateTime.now())
                .set(HrSocialScheme::getCity, entity.getCity())
                .set(HrSocialScheme::getYear, entity.getYear())
                .set(HrSocialScheme::getPensionUnit, entity.getPensionUnit())
                .set(HrSocialScheme::getPensionPersonal, entity.getPensionPersonal())
                .set(HrSocialScheme::getMedicalUnit, entity.getMedicalUnit())
                .set(HrSocialScheme::getMedicalPersonal, entity.getMedicalPersonal())
                .set(HrSocialScheme::getUnemploymentUnit, entity.getUnemploymentUnit())
                .set(HrSocialScheme::getUnemploymentPersonal, entity.getUnemploymentPersonal())
                .set(HrSocialScheme::getInjuryUnit, entity.getInjuryUnit())
                .set(HrSocialScheme::getMaternityUnit, entity.getMaternityUnit())
                .set(HrSocialScheme::getHousingFundUnit, entity.getHousingFundUnit())
                .set(HrSocialScheme::getHousingFundPersonal, entity.getHousingFundPersonal())
                .set(HrSocialScheme::getBaseMin, entity.getBaseMin())
                .set(HrSocialScheme::getBaseMax, entity.getBaseMax())
                .set(HrSocialScheme::getRemark, entity.getRemark())
                .set(HrSocialScheme::getUpdateBy, entity.getUpdateBy());
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids, String operator) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<HrSocialScheme> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(HrSocialScheme::getId, ids)
                .eq(HrSocialScheme::getDelFlag, NOT_DELETED)
                .set(HrSocialScheme::getDelFlag, DELETED)
                .set(HrSocialScheme::getUpdateBy, operator)
                .set(HrSocialScheme::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    private LambdaQueryWrapper<HrSocialScheme> buildWrapper(HrSocialScheme condition) {
        LambdaQueryWrapper<HrSocialScheme> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrSocialScheme::getDelFlag, NOT_DELETED);
        if (condition == null) {
            return wrapper;
        }
        wrapper
                .like(StringUtils.isNotBlank(condition.getCity()), HrSocialScheme::getCity, condition.getCity())
                .eq(condition.getYear() != null, HrSocialScheme::getYear, condition.getYear());
        return wrapper;
    }
}
