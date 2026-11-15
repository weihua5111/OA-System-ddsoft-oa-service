package org.flowengine.oaproject.task.application.service;

import org.flowengine.oaproject.task.application.dto.OaTaskBaselineCompareVO;
import org.flowengine.oaproject.task.application.dto.OaTaskBaselineCreateDTO;
import org.flowengine.oaproject.task.application.dto.OaTaskBaselineVO;

import java.util.List;

/**
 * 多版本基线服务（B-P2-05）
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface OaTaskBaselineService {

    /**
     * 保存当前状态为一份新基线（自动版本号 +1，并置为当前生效）。
     *
     * @return 新基线ID
     */
    Long save(OaTaskBaselineCreateDTO dto, Long userId);

    /**
     * 查询某项目（或全局）的基线版本列表。
     */
    List<OaTaskBaselineVO> list(Long projectId);

    /**
     * 切换基线为当前生效（同范围内唯一当前）。
     */
    void switchTo(Long id);

    /**
     * 对比两版基线差异（字段级）。
     */
    List<OaTaskBaselineCompareVO> compare(Long baseId, Long targetId);

    /** 基线快照明细（P2-07：前端双条对比渲染用） */
    java.util.List<org.flowengine.oaproject.task.application.dto.OaTaskBaselineItemVO> items(Long baselineId);

    /**
     * 删除基线版本。
     */
    void delete(Long id);
}