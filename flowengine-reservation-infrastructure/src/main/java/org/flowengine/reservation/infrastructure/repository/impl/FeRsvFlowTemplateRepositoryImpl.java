package org.flowengine.reservation.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.reservation.domain.common.PageResult;
import org.flowengine.reservation.domain.entity.FeRsvFlowTemplate;
import org.flowengine.reservation.domain.repository.FeRsvFlowTemplateRepository;
import org.flowengine.reservation.infrastructure.mapper.FeRsvFlowTemplateMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import org.flowengine.reservation.infrastructure.persistence.FeRsvFlowTemplatePO;
import org.flowengine.reservation.infrastructure.persistence.converter.FeRsvFlowTemplateConverter;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

/**
 * 流程模板仓储实现。
 * 20261007-chenweihua：模板带 del_flag，显式条件过滤，理由同维保计划仓储。
 */
@RequiredArgsConstructor
@Repository
public class FeRsvFlowTemplateRepositoryImpl implements FeRsvFlowTemplateRepository {

    private final FeRsvFlowTemplateMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    @Override
    public FeRsvFlowTemplate selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FeRsvFlowTemplatePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvFlowTemplatePO::getId, id)
                .eq(FeRsvFlowTemplatePO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FeRsvFlowTemplateConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public FeRsvFlowTemplate selectByCode(String code) {
        if (StringUtils.isBlank(code)) {
            return null;
        }
        LambdaQueryWrapper<FeRsvFlowTemplatePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvFlowTemplatePO::getCode, code)
                .eq(FeRsvFlowTemplatePO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FeRsvFlowTemplateConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public PageResult<FeRsvFlowTemplate> selectPage(int pageNum, int pageSize, String status, String keyword) {
        LambdaQueryWrapper<FeRsvFlowTemplatePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvFlowTemplatePO::getDelFlag, NOT_DELETED)
                .eq(StringUtils.isNotBlank(status), FeRsvFlowTemplatePO::getStatus, status)
                .and(StringUtils.isNotBlank(keyword), w -> w.like(FeRsvFlowTemplatePO::getName, keyword)
                        .or().like(FeRsvFlowTemplatePO::getCode, keyword))
                .orderByDesc(FeRsvFlowTemplatePO::getUpdateTime);
        Page<FeRsvFlowTemplatePO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FeRsvFlowTemplateConverter::toDomain).toList(), poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public Long insert(FeRsvFlowTemplate template) {
        FeRsvFlowTemplatePO _po = FeRsvFlowTemplateConverter.toPO(template);
        mapper.insert(_po);
        template.setId(_po.getId());
        return template.getId();
    }

    @Override
    public int update(FeRsvFlowTemplate template) {
        return mapper.updateById(FeRsvFlowTemplateConverter.toPO(template));
    }

    @Override
    public int deleteById(Long id) {
        LambdaUpdateWrapper<FeRsvFlowTemplatePO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeRsvFlowTemplatePO::getId, id)
                .eq(FeRsvFlowTemplatePO::getDelFlag, NOT_DELETED)
                .set(FeRsvFlowTemplatePO::getDelFlag, DELETED)
                .set(FeRsvFlowTemplatePO::getUpdateTime, LocalDateTime.now());
        return mapper.update(FeRsvFlowTemplateConverter.toPO(null), wrapper);
    }
}
