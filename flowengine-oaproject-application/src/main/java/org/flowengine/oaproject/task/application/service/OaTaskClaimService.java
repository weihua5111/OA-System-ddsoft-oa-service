package org.flowengine.oaproject.task.application.service;

import org.flowengine.oaproject.task.application.dto.OaTaskClaimCreateDTO;
import org.flowengine.oaproject.task.application.dto.OaTaskClaimVO;
import org.flowengine.oaproject.task.application.dto.OaTaskRecommendVO;

import java.util.List;

/**
 * 智能分配与抢单池服务（B-P3-03）
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface OaTaskClaimService {

    /**
     * 发布开抢：为任务创建抢单池条目，并写入任务技能要求。
     *
     * @return 池条目ID
     */
    Long openPool(OaTaskClaimCreateDTO dto, Long userId);

    /**
     * 查询抢单池（status 为空=全部）。
     */
    List<OaTaskClaimVO> listPool(Integer status);

    /**
     * 认领：仅可认领(status=1)时允许，认领后置为已领取并落认领人。
     */
    void claim(Long id, Long userId, String userName);

    /**
     * 智能推荐：按任务技能要求召回候选用户，结合负载排序返回。
     */
    List<OaTaskRecommendVO> recommend(Long taskId, int limit);

    /**
     * 保存/更新用户技能标签（覆盖式）。
     */
    void saveUserSkills(Long userId, List<String> tags);

    /**
     * 查询用户技能标签。
     */
    List<String> listUserSkills(Long userId);

    /**
     * 查询任务技能要求。
     */
    List<String> listTaskSkills(Long taskId);
}