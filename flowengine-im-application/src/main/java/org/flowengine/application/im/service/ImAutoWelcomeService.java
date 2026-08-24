package org.flowengine.application.im.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import lombok.RequiredArgsConstructor;
import org.flowengine.infrastructure.im.cache.ImCacheService;
import org.flowengine.infrastructure.im.mapper.ImAutoWelcomeMapper;
import org.flowengine.infrastructure.im.po.ImAutoWelcomePO;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * IM 自动欢迎语服务
 *
 * @author ChenWeihua
 * @note JDK 25 + Lombok proc=full 兼容：手动声明 Logger
 */
@Service
@RequiredArgsConstructor
public class ImAutoWelcomeService {

    private static final Logger log = LoggerFactory.getLogger(ImAutoWelcomeService.class);

    private final ImAutoWelcomeMapper welcomeMapper;
    private final ImCacheService cacheService;

    /**
     * 获取首次欢迎语
     */
    public String getFirstWelcome(String userId) {
        List<ImAutoWelcomePO> list = welcomeMapper.selectList(
            new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<ImAutoWelcomePO>()
                .eq(ImAutoWelcomePO::getUserId, userId)
                .eq(ImAutoWelcomePO::getWelcomeType, "first")
                .eq(ImAutoWelcomePO::getIsOpen, 1)
                .last("LIMIT 1")
        );
        if (list.isEmpty()) {
            return null;
        }
        return list.get(0).getWelcomeWord();
    }

    /**
     * 获取添加好友欢迎语
     */
    public String getFriendWelcome(String userId) {
        List<ImAutoWelcomePO> list = welcomeMapper.selectList(
            new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<ImAutoWelcomePO>()
                .eq(ImAutoWelcomePO::getUserId, userId)
                .eq(ImAutoWelcomePO::getWelcomeType, "friend")
                .eq(ImAutoWelcomePO::getIsOpen, 1)
                .last("LIMIT 1")
        );
        if (list.isEmpty()) {
            return null;
        }
        return list.get(0).getWelcomeWord();
    }
}
