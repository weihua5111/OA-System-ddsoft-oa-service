package org.flowengine.oaproject.task.application.service;

import org.flowengine.oaproject.task.application.dto.OaTaskRelationCreateDTO;
import org.flowengine.oaproject.task.application.dto.OaTaskRelationVO;

import java.util.List;

/**
 * 关联单据服务（B-P4-03：前置/后置/阻塞/引用/同类 + 外部单据聚合）
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface OaTaskRelationService {

    /**
     * 新增关联。
     */
    Long add(OaTaskRelationCreateDTO dto, Long userId);

    /**
     * 关联列表（任务内关联 + 外部单据聚合）。
     */
    List<OaTaskRelationVO> list(Long taskId);

    /**
     * 删除关联。
     */
    void delete(Long id);
}