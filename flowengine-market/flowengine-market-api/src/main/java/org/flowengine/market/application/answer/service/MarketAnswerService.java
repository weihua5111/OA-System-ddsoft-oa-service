package org.flowengine.market.application.answer.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.market.infrastructure.persistence.MarketQuestionPO;

/**
 * 问答服务接口
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface MarketAnswerService {

    /**
     * 分页查询问题
     *
     * @param keyword 关键字
     * @param categoryId 分类ID
     * @param tag 标签
     * @param sortBy 排序方式
     * @param pageNo 页码
     * @param pageSize 每页大小
     * @return 分页结果
     */
    IPage<MarketQuestionPO> findQuestionPage(String keyword, String categoryId, String tag,
                                            String sortBy, int pageNo, int pageSize);

    MarketQuestionPO findQuestionDetail(String id);

    String publishQuestion(MarketQuestionPO question, String userId);

    void updateQuestion(String id, MarketQuestionPO question);

    void deleteQuestion(String id);

    void likeQuestion(String id);

    void acceptAnswer(String questionId, String answerId);

    IPage<MarketQuestionPO> findCategoryList(int pageNo, int pageSize);

    IPage<MarketQuestionPO> findLeaderboard(int pageNo);

    IPage<MarketQuestionPO> findMyQuestions(String userId, int pageNo, int pageSize);
}
