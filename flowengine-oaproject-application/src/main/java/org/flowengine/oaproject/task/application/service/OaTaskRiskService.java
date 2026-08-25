package org.flowengine.oaproject.task.application.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.oaproject.task.application.dto.OaTaskRiskVO;

/**
 * 任务风险事件服务（B-P2-01）
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface OaTaskRiskService {

    /**
     * 分页查询风险事件。
     *
     * @param taskId   任务ID（可空）
     * @param status   状态 0待处理/1已督办/2已解决（可空=全部）
     * @param riskType 风险类型（可空=全部）
     * @param pageNo   页码
     * @param pageSize 页大小
     */
    IPage<OaTaskRiskVO> listRisk(Long taskId, Integer status, String riskType,
                                 long pageNo, long pageSize);

    /**
     * 一键督办：标记风险为已督办并记录督办意见。
     */
    void urge(Long id, String comment, Long userId, String userName);

    /**
     * 一键解决：标记风险为已解决。
     */
    void resolve(Long id, Long userId);

    /**
     * 定时扫描任务，自动识别并落库风险事件（幂等，待处理风险不重复生成）。
     *
     * @return 本次新生成的风险事件数
     */
    int scanRisks();
}