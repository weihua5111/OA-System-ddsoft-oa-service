package org.flowengine.market.application.answer.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.market.application.answer.service.MarketAnswerService;
import org.flowengine.market.infrastructure.mapper.MarketQuestionMapper;
import org.flowengine.market.infrastructure.persistence.MarketQuestionPO;
import org.springframework.stereotype.Service;

/**
 * 问答服务实现类
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MarketAnswerServiceImpl implements MarketAnswerService {

    private final MarketQuestionMapper questionMapper;

    @Override
    public IPage<MarketQuestionPO> findQuestionPage(String keyword, String categoryId, String tag,
                                                   String sortBy, int pageNo, int pageSize) {
        log.info("查询问题列表, keyword={}, categoryId={}, sortBy={}, pageNo={}, pageSize={}",
                keyword, categoryId, sortBy, pageNo, pageSize);
        return new Page<>(pageNo, pageSize);
    }

    @Override
    public MarketQuestionPO findQuestionDetail(String id) {
        log.info("查询问题详情, id={}", id);
        return questionMapper.selectById(id);
    }

    @Override
    public String publishQuestion(MarketQuestionPO question, String userId) {
        log.info("发布问题, userId={}", userId);
        return null;
    }

    @Override
    public void updateQuestion(String id, MarketQuestionPO question) {
        log.info("更新问题, id={}", id);
    }

    @Override
    public void deleteQuestion(String id) {
        log.info("删除问题, id={}", id);
    }

    @Override
    public void likeQuestion(String id) {
        log.info("点赞问题, id={}", id);
    }

    @Override
    public void acceptAnswer(String questionId, String answerId) {
        log.info("采纳答案, questionId={}, answerId={}", questionId, answerId);
    }

    @Override
    public IPage<MarketQuestionPO> findCategoryList(int pageNo, int pageSize) {
        log.info("查询分类列表, pageNo={}, pageSize={}", pageNo, pageSize);
        return new Page<>(pageNo, pageSize);
    }

    @Override
    public IPage<MarketQuestionPO> findLeaderboard(int pageNo) {
        log.info("查询排行榜, pageNo={}", pageNo);
        return new Page<>(pageNo, 10);
    }

    @Override
    public IPage<MarketQuestionPO> findMyQuestions(String userId, int pageNo, int pageSize) {
        log.info("查询我的问题, userId={}, pageNo={}, pageSize={}", userId, pageNo, pageSize);
        LambdaQueryWrapper<MarketQuestionPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(MarketQuestionPO::getAuthorId, userId);
        wrapper.orderByDesc(MarketQuestionPO::getCreateTime);
        Page<MarketQuestionPO> page = new Page<>(pageNo, pageSize);
        return questionMapper.selectPage(page, wrapper);
    }
}
