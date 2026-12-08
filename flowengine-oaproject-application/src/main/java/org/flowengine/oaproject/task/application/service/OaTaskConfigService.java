package org.flowengine.oaproject.task.application.service;

import org.flowengine.oaproject.task.domain.model.CollabTag;
import org.flowengine.oaproject.task.domain.model.CollabTaskFieldDef;
import org.flowengine.oaproject.task.domain.model.CollabTaskForm;
import org.flowengine.oaproject.task.domain.model.CollabTaskSet;
import org.flowengine.oaproject.task.domain.model.CollabTaskStatusConfig;
import org.flowengine.oaproject.task.domain.model.CollabTaskView;

import java.util.List;
import java.util.Map;

/**
 * 任务配置服务（P2-01 自定义字段 / P2-02 状态工作流 / P2-05 标签 / P2-06 任务集 /
 * P3-08 保存视图 / P2-15 收集表单）
 *
 */
public interface OaTaskConfigService {

    // ---- 自定义字段（P2-01） ----
    List<CollabTaskFieldDef> listFields(Long projectId);

    Long saveField(CollabTaskFieldDef po, Long userId);

    void deleteField(Long id);

    /** 校验并按定义规范化字段值（必填/类型/选项），返回可落库的 JSON 文本 */
    String validateCustomFields(Long projectId, Map<String, Object> values);

    // ---- 状态工作流（P2-02） ----
    List<CollabTaskStatusConfig> listStatusConfig(Long projectId);

    void saveStatusConfig(List<CollabTaskStatusConfig> configs, Long userId);

    /** 项目是否允许 from→to 流转；无配置时回退默认 9 态状态机 */
    boolean canTransition(Long projectId, Integer from, Integer to);

    /** 项目当前合法目标态（表单下拉用）；无配置回退默认状态机 */
    List<Integer> nextStatuses(Long projectId, Integer from);

    // ---- 标签字典（P2-05） ----
    List<CollabTag> listTags();

    Long saveTag(CollabTag po, Long userId);

    void deleteTag(Long id);

    /** 任务打标签（全量替换），维护使用计数 */
    void tagTask(Long taskId, List<Long> tagIds);

    List<Long> taskTagIds(Long taskId);

    // ---- 任务集（P2-06） ----
    List<CollabTaskSet> listSets(Long projectId);

    Long saveSet(CollabTaskSet po, Long userId);

    void deleteSet(Long id);

    // ---- 保存视图（P3-08） ----
    List<CollabTaskView> listViews(Long userId);

    Long saveView(CollabTaskView po, Long userId);

    void deleteView(Long id, Long userId);

    // ---- 收集表单（P2-15） ----
    List<CollabTaskForm> listForms();

    Long saveForm(CollabTaskForm po, Long userId);

    void deleteForm(Long id);

    CollabTaskForm formByToken(String token);
}