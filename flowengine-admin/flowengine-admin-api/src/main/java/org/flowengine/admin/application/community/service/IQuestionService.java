package org.flowengine.admin.application.community.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.admin.application.community.dto.*;
import org.flowengine.admin.application.community.vo.AnswerVO;
import org.flowengine.admin.application.community.vo.QuestionVO;

/**
 * 问题管理服务接口
 *
 * @author 陈伟华
 */
public interface IQuestionService {

    /**
     * 分页查询问题列表
     */
    IPage<QuestionVO> listPage(QuestionQueryDTO dto, Long userId);

    /**
     * 获取问题详情
     */
    QuestionVO getDetail(Long id, Long userId);

    /**
     * 提问
     */
    Long ask(QuestionCreateDTO dto);

    /**
     * 更新问题
     */
    boolean update(Long id, QuestionUpdateDTO dto);

    /**
     * 删除问题
     */
    boolean delete(Long id);

    /**
     * 回答问题
     */
    Long answer(Long questionId, AnswerCreateDTO dto);

    /**
     * 获取回答列表
     */
    IPage<AnswerVO> getAnswerList(Long questionId, int pageNo, int pageSize);

    /**
     * 采纳最佳答案
     */
    boolean acceptAnswer(Long questionId, Long answerId);

    /**
     * 点赞问题
     */
    boolean like(Long questionId);

    /**
     * 取消点赞问题
     */
    boolean unlike(Long questionId);

    /**
     * 收藏问题
     */
    boolean collect(Long questionId);

    /**
     * 取消收藏问题
     */
    boolean uncollect(Long questionId);

    /**
     * 获取我的提问列表
     */
    IPage<QuestionVO> getMyQuestions(QuestionQueryDTO dto);
}
