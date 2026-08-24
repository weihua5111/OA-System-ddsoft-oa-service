package org.flowengine.oaproject.task.application.service;

import org.flowengine.oaproject.task.application.dto.OaTaskRecurrenceDTO;
import org.flowengine.oaproject.task.application.dto.OaTaskRecurrenceVO;

import java.util.List;

/**
 * 周期任务服务（B-P2-06）
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface OaTaskRecurrenceService {

    List<OaTaskRecurrenceVO> listByTask(Long taskId);

    Long create(OaTaskRecurrenceDTO dto, Long userId);

    void update(Long id, OaTaskRecurrenceDTO dto, Long userId);

    void delete(Long id);

    void toggle(Long id, Integer enabled);
}