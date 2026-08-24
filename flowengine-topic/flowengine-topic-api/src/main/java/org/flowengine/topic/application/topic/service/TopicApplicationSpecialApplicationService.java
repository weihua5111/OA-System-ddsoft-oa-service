package org.flowengine.topic.application.topic.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import lombok.RequiredArgsConstructor;
import org.flowengine.topic.domain.model.topic.entity.TopicApplicationSpecial;
import org.flowengine.topic.infrastructure.topic.mapper.TopicApplicationSpecialMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 20260329-陈伟华-应用专题应用服务
 * 迁移自 jeespring-framework/applicationSpecial/
 */
@Service
@RequiredArgsConstructor
public class TopicApplicationSpecialApplicationService {

    private final TopicApplicationSpecialMapper applicationSpecialMapper;

    public List<TopicApplicationSpecial> list(String name, String type, String classification) {
        LambdaQueryWrapper<TopicApplicationSpecial> w = Wrappers.lambdaQuery();
        if (name != null && !name.isBlank()) {
            w.like(TopicApplicationSpecial::getName, name);
        }
        if (type != null && !type.isBlank()) {
            w.eq(TopicApplicationSpecial::getType, type);
        }
        if (classification != null && !classification.isBlank()) {
            w.eq(TopicApplicationSpecial::getClassification, classification);
        }
        w.orderByDesc(TopicApplicationSpecial::getCreateTime);
        return applicationSpecialMapper.selectList(w);
    }

    public TopicApplicationSpecial getById(String id) {
        return applicationSpecialMapper.selectById(id);
    }

    @Transactional(rollbackFor = Exception.class)
    public TopicApplicationSpecial save(TopicApplicationSpecial special, String userId) {
        LocalDateTime now = LocalDateTime.now();
        if (special.getId() == null || special.getId().isBlank()) {
            special.setCreateBy(userId);
            special.setCreateTime(now);
            special.setUpdateBy(userId);
            special.setUpdateTime(now);
            if (special.getDelFlag() == null) {
                special.setDelFlag("0");
            }
            applicationSpecialMapper.insert(special);
        } else {
            special.setUpdateBy(userId);
            special.setUpdateTime(now);
            applicationSpecialMapper.updateById(special);
        }
        return special;
    }

    @Transactional(rollbackFor = Exception.class)
    public boolean delete(String id) {
        return applicationSpecialMapper.deleteById(id) > 0;
    }
}
