package org.flowengine.oaproject.task.application.service;

import org.flowengine.oaproject.task.application.dto.OaTaskCostCreateDTO;
import org.flowengine.oaproject.task.application.dto.OaTaskCostSummaryVO;
import org.flowengine.oaproject.task.application.dto.OaTaskCostVO;

import java.util.List;

/**
 * 成本台账服务（B-P4-02：人工/物资/外包 + 超支预警）
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface OaTaskCostService {

    /**
     * 新增成本记录。
     */
    Long add(OaTaskCostCreateDTO dto, Long userId);

    /**
     * 查询任务成本明细。
     */
    List<OaTaskCostVO> list(Long taskId);

    /**
     * 成本汇总（含按类型分布与超支预警）。
     */
    OaTaskCostSummaryVO summary(Long taskId);

    /**
     * 删除成本记录。
     */
    void delete(Long id);
}