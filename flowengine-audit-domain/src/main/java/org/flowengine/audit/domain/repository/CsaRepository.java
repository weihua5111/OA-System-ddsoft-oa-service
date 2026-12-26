package org.flowengine.audit.domain.repository;

import org.flowengine.audit.domain.model.entity.CsaItem;
import org.flowengine.audit.domain.model.entity.CsaQuestion;
import org.flowengine.audit.domain.model.entity.CsaResponse;
import org.flowengine.audit.domain.model.entity.CsaScheme;
import org.flowengine.audit.domain.model.entity.CsaTask;
import org.flowengine.audit.domain.model.query.CsaSchemeQuery;
import org.flowengine.audit.domain.model.query.CsaTaskQuery;
import org.flowengine.audit.domain.model.query.PageData;

import java.util.List;

/**
 * CSA 聚合仓储端口（方案 / 题目 / 任务 / 响应 / 缺陷候选）。
 */
public interface CsaRepository {

    // ---- 方案 ----
    PageData<CsaScheme> pageScheme(CsaSchemeQuery query);

    CsaScheme findSchemeById(String id);

    CsaScheme findSchemeByCode(String code);

    void insertScheme(CsaScheme scheme);

    void updateScheme(CsaScheme scheme);

    void softDeleteScheme(String id);

    // ---- 题目 ----
    List<CsaQuestion> listQuestions(String schemeId);

    CsaQuestion findQuestionById(String id);

    void insertQuestion(CsaQuestion question);

    void updateQuestion(CsaQuestion question);

    void softDeleteQuestion(String id);

    void deleteQuestionsByScheme(String schemeId);

    // ---- 任务 ----
    PageData<CsaTask> pageTask(CsaTaskQuery query);

    CsaTask findTaskById(String id);

    List<CsaTask> listTasks(String schemeId);

    void insertTask(CsaTask task);

    void updateTask(CsaTask task);

    void softDeleteTask(String id);

    // ---- 响应 ----
    List<CsaResponse> listResponses(String taskId);

    List<CsaResponse> listResponsesByScheme(String schemeId);

    CsaResponse findResponseByTaskAndQuestion(String taskId, String questionId);

    void insertResponse(CsaResponse response);

    void updateResponse(CsaResponse response);

    void deleteResponsesByTask(String taskId);

    // ---- 缺陷候选 ----
    List<CsaItem> listItems(String schemeId);

    List<CsaItem> listItemCandidates(String status);

    CsaItem findItemById(String id);

    void insertItem(CsaItem item);

    void updateItem(CsaItem item);
}
