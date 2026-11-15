package org.flowengine.oaproject.task.application.service;

import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskTemplatePO;

import java.util.List;

/**
 * 任务模板服务（P2-03）
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface OaTaskTemplateService {

    List<CollabTaskTemplatePO> list(Long projectId);

    /** 从任务保存模板（含子树/检查项/参与人/相对日期偏移） */
    Long saveFromTask(Long taskId, String name, String description, Long userId);

    /** 从模板实例化任务树，日期按偏移重算，返回新根任务 ID */
    Long instantiate(Long templateId, Long userId, String userName);

    void delete(Long id);
}