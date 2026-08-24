package org.flowengine.oaproject.task.application.service;

import org.flowengine.oaproject.task.application.dto.OaTaskSegmentDTO;
import org.flowengine.oaproject.task.application.dto.OaTaskSegmentVO;

import java.util.List;

/**
 * 任务拆分段服务（B-P2-06 甘特拆条）
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface OaTaskSegmentService {

    List<OaTaskSegmentVO> listByTask(Long taskId);

    Long create(OaTaskSegmentDTO dto, Long userId);

    void update(Long id, OaTaskSegmentDTO dto, Long userId);

    void delete(Long id);
}