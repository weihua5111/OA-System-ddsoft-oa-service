package org.flowengine.application.im.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import lombok.RequiredArgsConstructor;
import org.flowengine.im.domain.repository.ImAutoWelcomeWordRepository;
import org.springframework.stereotype.Service;

/**
 * IM 自动欢迎语服务
 *
 * JDK 25 + Lombok proc=full 兼容：手动声明 Logger
 *
 * <p>20261212 R6-7：Mapper 直连改注入 domain 端口 ImAutoWelcomeWordRepository，
 * 查询口径（userId + welcomeType + isOpen=1 + LIMIT 1、空态 null、取首行 welcomeWord）
 * 原样平移至 ImAutoWelcomeWordRepositoryImpl，零改动。</p>
 */
@Service
@RequiredArgsConstructor
public class ImAutoWelcomeService {

    private static final Logger log = LoggerFactory.getLogger(ImAutoWelcomeService.class);

    private final ImAutoWelcomeWordRepository welcomeWordRepository;

    /**
     * 获取首次欢迎语
     */
    public String getFirstWelcome(String userId) {
        return welcomeWordRepository.findWelcomeWord(userId, "first");
    }

    /**
     * 获取添加好友欢迎语
     */
    public String getFriendWelcome(String userId) {
        return welcomeWordRepository.findWelcomeWord(userId, "friend");
    }
}
