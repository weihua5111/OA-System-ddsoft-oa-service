package org.flowengine.oaproject.task.application.service;

import org.flowengine.oaproject.task.application.dto.OaTaskAcceptanceCreateDTO;
import org.flowengine.oaproject.task.application.dto.OaTaskAcceptanceVO;

import java.util.List;

/**
 * 任务验收服务（B-P1-01）
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface OaTaskAcceptanceService {

    /**
     * 查询任务的验收历史（按创建时间倒序）。
     */
    List<OaTaskAcceptanceVO> listByTask(Long taskId);

    /**
     * 查询验收单详情。
     */
    OaTaskAcceptanceVO detail(Long id);

    /**
     * 创建验收单（单人/会签/逐级）。
     */
    Long create(OaTaskAcceptanceCreateDTO dto, Long userId, String userName);

    /**
     * 通过验收（单人直接通过；会签/逐级累计通过人数达标后通过并完成任务）。
     *
     * @param score 质量评分 0-100
     */
    void approve(Long id, Integer score, String comment, Long userId, String userName);

    /**
     * 驳回验收（退回进行中，需填原因）。
     */
    void reject(Long id, String reason, Long userId, String userName);
}