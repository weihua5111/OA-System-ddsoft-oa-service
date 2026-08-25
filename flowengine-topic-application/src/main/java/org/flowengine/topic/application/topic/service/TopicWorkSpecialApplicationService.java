package org.flowengine.topic.application.topic.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import lombok.RequiredArgsConstructor;
import org.flowengine.topic.domain.model.topic.entity.TopicWorkSpecial;
import org.flowengine.topic.infrastructure.topic.mapper.TopicWorkSpecialMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 20260329-陈伟华-办事专题应用服务
 * 迁移自 jeespring-framework/workSpecial/
 */
@Service
@RequiredArgsConstructor
public class TopicWorkSpecialApplicationService {

    private final TopicWorkSpecialMapper workSpecialMapper;

    public List<TopicWorkSpecial> list(String name, String type, String classification) {
        LambdaQueryWrapper<TopicWorkSpecial> w = Wrappers.lambdaQuery();
        if (name != null && !name.isBlank()) {
            w.like(TopicWorkSpecial::getName, name);
        }
        if (type != null && !type.isBlank()) {
            w.eq(TopicWorkSpecial::getType, type);
        }
        if (classification != null && !classification.isBlank()) {
            w.eq(TopicWorkSpecial::getClassification, classification);
        }
        w.orderByDesc(TopicWorkSpecial::getCreateTime);
        return workSpecialMapper.selectList(w);
    }

    public TopicWorkSpecial getById(String id) {
        return workSpecialMapper.selectById(id);
    }

    @Transactional(rollbackFor = Exception.class)
    public TopicWorkSpecial save(TopicWorkSpecial special, String userId) {
        LocalDateTime now = LocalDateTime.now();
        if (special.getId() == null || special.getId().isBlank()) {
            special.setCreateBy(userId);
            special.setCreateTime(now);
            special.setUpdateBy(userId);
            special.setUpdateTime(now);
            if (special.getDelFlag() == null) {
                special.setDelFlag("0");
            }
            workSpecialMapper.insert(special);
        } else {
            special.setUpdateBy(userId);
            special.setUpdateTime(now);
            workSpecialMapper.updateById(special);
        }
        return special;
    }

    @Transactional(rollbackFor = Exception.class)
    public boolean delete(String id) {
        return workSpecialMapper.deleteById(id) > 0;
    }
}
