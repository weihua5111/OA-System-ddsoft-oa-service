package org.flowengine.topic.application.topic.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import lombok.RequiredArgsConstructor;
import org.flowengine.topic.domain.model.topic.entity.TopicServiceTopics;
import org.flowengine.topic.infrastructure.topic.mapper.TopicServiceTopicsMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 20260329-陈伟华-服务专题应用服务
 * 迁移自 jeespring-framework/serviceTopics/
 */
@Service
@RequiredArgsConstructor
public class TopicServiceTopicsApplicationService {

    private final TopicServiceTopicsMapper serviceTopicsMapper;

    public List<TopicServiceTopics> list(String name, String type) {
        LambdaQueryWrapper<TopicServiceTopics> w = Wrappers.lambdaQuery();
        if (name != null && !name.isBlank()) {
            w.like(TopicServiceTopics::getComprehensiveName, name);
        }
        if (type != null && !type.isBlank()) {
            w.eq(TopicServiceTopics::getComprehensiveType, type);
        }
        w.orderByDesc(TopicServiceTopics::getCreateTime);
        return serviceTopicsMapper.selectList(w);
    }

    public TopicServiceTopics getById(String id) {
        return serviceTopicsMapper.selectById(id);
    }

    @Transactional(rollbackFor = Exception.class)
    public TopicServiceTopics save(TopicServiceTopics topics, String userId) {
        LocalDateTime now = LocalDateTime.now();
        if (topics.getId() == null || topics.getId().isBlank()) {
            topics.setCreateBy(userId);
            topics.setCreateTime(now);
            topics.setUpdateBy(userId);
            topics.setUpdateTime(now);
            if (topics.getDelFlag() == null) {
                topics.setDelFlag("0");
            }
            serviceTopicsMapper.insert(topics);
        } else {
            topics.setUpdateBy(userId);
            topics.setUpdateTime(now);
            serviceTopicsMapper.updateById(topics);
        }
        return topics;
    }

    @Transactional(rollbackFor = Exception.class)
    public boolean delete(String id) {
        return serviceTopicsMapper.deleteById(id) > 0;
    }
}
