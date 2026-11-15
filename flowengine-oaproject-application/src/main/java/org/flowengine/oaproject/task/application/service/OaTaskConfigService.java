package org.flowengine.oaproject.task.application.service;

import org.flowengine.oaproject.task.infrastructure.entity.CollabTagPO;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskFieldDefPO;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskFormPO;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskSetPO;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskStatusConfigPO;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskViewPO;

import java.util.List;
import java.util.Map;

/**
 * 任务配置服务（P2-01 自定义字段 / P2-02 状态工作流 / P2-05 标签 / P2-06 任务集 /
 * P3-08 保存视图 / P2-15 收集表单）
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface OaTaskConfigService {

    // ---- 自定义字段（P2-01） ----
    List<CollabTaskFieldDefPO> listFields(Long projectId);

    Long saveField(CollabTaskFieldDefPO po, Long userId);

    void deleteField(Long id);

    /** 校验并按定义规范化字段值（必填/类型/选项），返回可落库的 JSON 文本 */
    String validateCustomFields(Long projectId, Map<String, Object> values);

    // ---- 状态工作流（P2-02） ----
    List<CollabTaskStatusConfigPO> listStatusConfig(Long projectId);

    void saveStatusConfig(List<CollabTaskStatusConfigPO> configs, Long userId);

    /** 项目是否允许 from→to 流转；无配置时回退默认 9 态状态机 */
    boolean canTransition(Long projectId, Integer from, Integer to);

    /** 项目当前合法目标态（表单下拉用）；无配置回退默认状态机 */
    List<Integer> nextStatuses(Long projectId, Integer from);

    // ---- 标签字典（P2-05） ----
    List<CollabTagPO> listTags();

    Long saveTag(CollabTagPO po, Long userId);

    void deleteTag(Long id);

    /** 任务打标签（全量替换），维护使用计数 */
    void tagTask(Long taskId, List<Long> tagIds);

    List<Long> taskTagIds(Long taskId);

    // ---- 任务集（P2-06） ----
    List<CollabTaskSetPO> listSets(Long projectId);

    Long saveSet(CollabTaskSetPO po, Long userId);

    void deleteSet(Long id);

    // ---- 保存视图（P3-08） ----
    List<CollabTaskViewPO> listViews(Long userId);

    Long saveView(CollabTaskViewPO po, Long userId);

    void deleteView(Long id, Long userId);

    // ---- 收集表单（P2-15） ----
    List<CollabTaskFormPO> listForms();

    Long saveForm(CollabTaskFormPO po, Long userId);

    void deleteForm(Long id);

    CollabTaskFormPO formByToken(String token);
}