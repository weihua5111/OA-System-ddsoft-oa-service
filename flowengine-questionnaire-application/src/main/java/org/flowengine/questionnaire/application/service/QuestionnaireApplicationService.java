package org.flowengine.questionnaire.application.service;

import org.flowengine.questionnaire.application.dto.*;
import org.flowengine.common.core.domain.R;

import java.util.List;

/**
 * 问卷应用服务接口
 *
 * @author 陈伟华
 * @since 2026-04-17
 */
public interface QuestionnaireApplicationService {

    /**
     * 创建问卷
     */
    R<QuestionnaireDetailVO> create(QuestionnaireRequestDTO request);

    /**
     * 更新问卷
     */
    R<QuestionnaireDetailVO> update(QuestionnaireRequestDTO request);

    /**
     * 删除问卷
     */
    R<Void> delete(String id);

    /**
     * 获取问卷详情
     */
    R<QuestionnaireDetailVO> getDetail(String id);

    /**
     * 分页查询问卷列表
     */
    R<List<QuestionnaireDetailVO>> queryPage(QuestionnaireQueryDTO query);

    /**
     * 发布问卷
     */
    R<Void> publish(String id);

    /**
     * 关闭问卷
     */
    R<Void> close(String id);

    /**
     * 添加题目
     */
    R<QuestionVO> addQuestion(String questionnaireId, QuestionRequestDTO request);

    /**
     * 更新题目
     */
    R<QuestionVO> updateQuestion(String questionnaireId, QuestionRequestDTO request);

    /**
     * 删除题目
     */
    R<Void> deleteQuestion(String questionnaireId, String questionId);

    /**
     * 获取问卷统计
     */
    R<QuestionnaireStatisticsVO> getStatistics(String questionnaireId);

    /**
     * 提交问卷响应
     */
    R<Void> submitResponse(ResponseSubmitRequestDTO request);

    /**
     * 导出问卷数据（Excel）
     */
    R<byte[]> exportExcel(String questionnaireId);

    /**
     * 设置置顶
     */
    R<Void> setTop(String id, Boolean topFlag);

    /**
     * 设置加精
     */
    R<Void> setElite(String id, Boolean eliteFlag);
}
