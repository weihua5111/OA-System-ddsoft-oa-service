package org.flowengine.oaproject.task.application.service;

import org.flowengine.oaproject.task.application.dto.OaTaskAuditCreateDTO;
import org.flowengine.oaproject.task.application.dto.OaTaskAuditVO;

import java.util.List;

/**
 * 任务提交审计服务（B-P1-02）
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface OaTaskAuditService {

    /**
     * 提交审计（自动校验交付物、留痕快照与轨迹），返回审计ID。
     */
    Long submit(OaTaskAuditCreateDTO dto, Long userId, String userName);

    /**
     * 查询任务的提交审计记录（按提交时间倒序）。
     */
    List<OaTaskAuditVO> listByTask(Long taskId);

    /**
     * 查询审计详情。
     */
    OaTaskAuditVO detail(Long id);
}