package org.flowengine.oaproject.task.application.service;

import org.flowengine.oaproject.task.application.dto.OaTaskWorklogCreateDTO;
import org.flowengine.oaproject.task.application.dto.OaTaskWorklogVO;

import java.util.List;

/**
 * 任务工时填报与审批服务（B-P1-04）
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface OaTaskWorklogService {

    /**
     * 查询任务的工时记录（按日期倒序）。
     */
    List<OaTaskWorklogVO> listByTask(Long taskId);

    /**
     * 查询某人的工时记录（可选按审批状态过滤）。
     */
    List<OaTaskWorklogVO> listMine(Long userId, Integer status);

    /**
     * 填报工时（进入待审批），单日超标准自动标记异常预警。
     */
    Long create(OaTaskWorklogCreateDTO dto, Long userId);

    /**
     * 审批通过工时。
     */
    void approve(Long id, String comment, Long userId, String userName);

    /**
     * 审批驳回工时。
     */
    void reject(Long id, String comment, Long userId, String userName);
}