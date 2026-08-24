package org.flowengine.workflow.application.workflow.service;

import org.springframework.stereotype.Service;

import java.util.*;

/**
 * 意见评分服务 - 兼容oa-jees…系统接口
 */
@Service
public class OpinionScoreService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(OpinionScoreService.class);

    /**
     * 添加意见评分
     */
    public void addOpinionScore(Map<String, Object> scoreData) {
        log.info("添加意见评分: {}", scoreData);
    }
}
