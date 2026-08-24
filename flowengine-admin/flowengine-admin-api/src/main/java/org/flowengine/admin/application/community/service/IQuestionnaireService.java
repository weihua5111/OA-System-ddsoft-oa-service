package org.flowengine.admin.application.community.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.fasterxml.jackson.core.JsonProcessingException;
import org.flowengine.admin.application.community.dto.*;
import org.flowengine.admin.application.community.vo.*;

/**
 * 问卷管理服务接口
 *
 * @author 陈伟华
 */
public interface IQuestionnaireService {

    /**
     * 分页查询问卷列表
     */
    IPage<QuestionnaireVO> listPage(QuestionnaireQueryDTO dto);

    /**
     * 获取问卷详情
     */
    QuestionnaireDetailVO getDetail(Long id);

    /**
     * 创建问卷
     */
    Long create(QuestionnaireCreateDTO dto);

    /**
     * 更新问卷
     */
    boolean update(Long id, QuestionnaireUpdateDTO dto);

    /**
     * 删除问卷
     */
    boolean delete(Long id);

    /**
     * 发布问卷
     */
    boolean publish(Long id);

    /**
     * 关闭问卷
     */
    boolean close(Long id);

    /**
     * 添加问题
     */
    Long addQuestion(Long questionnaireId, QuestionDTO dto);

    /**
     * 更新问题
     */
    boolean updateQuestion(Long questionnaireId, Long questionId, QuestionDTO dto);

    /**
     * 删除问题
     */
    boolean deleteQuestion(Long questionnaireId, Long questionId);

    /**
     * 获取问题列表
     */
    java.util.List<QuestionVO> getQuestions(Long questionnaireId);

    /**
     * 获取问卷统计
     */
    QuestionnaireStatisticsVO getStatistics(Long id) throws JsonProcessingException;

    /**
     * 获取我的问卷
     */
    IPage<QuestionnaireVO> getMyQuestionnaires(QuestionnaireQueryDTO dto);

    /**
     * 增加浏览次数
     */
    void incrementViewCount(Long id);
}
