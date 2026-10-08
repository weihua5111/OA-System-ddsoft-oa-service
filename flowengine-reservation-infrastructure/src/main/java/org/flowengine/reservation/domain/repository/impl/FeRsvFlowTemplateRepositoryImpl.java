package org.flowengine.reservation.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.reservation.domain.entity.FeRsvFlowTemplate;
import org.flowengine.reservation.domain.repository.FeRsvFlowTemplateRepository;
import org.flowengine.reservation.infrastructure.mapper.FeRsvFlowTemplateMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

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
        LambdaQueryWrapper<FeRsvFlowTemplate> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvFlowTemplate::getId, id)
                .eq(FeRsvFlowTemplate::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return mapper.selectOne(wrapper);
    }

    @Override
    public FeRsvFlowTemplate selectByCode(String code) {
        if (StringUtils.isBlank(code)) {
            return null;
        }
        LambdaQueryWrapper<FeRsvFlowTemplate> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvFlowTemplate::getCode, code)
                .eq(FeRsvFlowTemplate::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return mapper.selectOne(wrapper);
    }

    @Override
    public IPage<FeRsvFlowTemplate> selectPage(IPage<FeRsvFlowTemplate> page, String status, String keyword) {
        LambdaQueryWrapper<FeRsvFlowTemplate> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvFlowTemplate::getDelFlag, NOT_DELETED)
                .eq(StringUtils.isNotBlank(status), FeRsvFlowTemplate::getStatus, status)
                .and(StringUtils.isNotBlank(keyword), w -> w.like(FeRsvFlowTemplate::getName, keyword)
                        .or().like(FeRsvFlowTemplate::getCode, keyword))
                .orderByDesc(FeRsvFlowTemplate::getUpdateTime);
        return mapper.selectPage(page, wrapper);
    }

    @Override
    public Long insert(FeRsvFlowTemplate template) {
        mapper.insert(template);
        return template.getId();
    }

    @Override
    public int update(FeRsvFlowTemplate template) {
        return mapper.updateById(template);
    }

    @Override
    public int deleteById(Long id) {
        LambdaUpdateWrapper<FeRsvFlowTemplate> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeRsvFlowTemplate::getId, id)
                .eq(FeRsvFlowTemplate::getDelFlag, NOT_DELETED)
                .set(FeRsvFlowTemplate::getDelFlag, DELETED)
                .set(FeRsvFlowTemplate::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }
}