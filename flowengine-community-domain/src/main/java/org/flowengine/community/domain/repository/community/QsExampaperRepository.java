package org.flowengine.community.domain.repository.community;

import org.flowengine.community.domain.model.community.aggregate.QsExampaper;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 试卷仓储接口
 */
public interface QsExampaperRepository {

    /**
     * 根据ID查询试卷
     */
    Optional<QsExampaper> findById(Long id);

    /**
     * 分页查询试卷列表
     */
    List<Map<String, Object>> findList(String keyword, Integer state, int offset, int limit);

    /**
     * 统计试卷数量
     */
    int count(String keyword, Integer state);

    /**
     * 获取试卷详情
     */
    Map<String, Object> findDetail(Long id);

    /**
     * 保存试卷
     */
    QsExampaper save(QsExampaper testpaper);

    /**
     * 更新试卷状态
     */
    int updateState(Long id, Integer state, String updateBy, LocalDateTime updateTime);

    /**
     * 删除试卷（软删除）
     */
    int deleteById(Long id, String updateBy, LocalDateTime updateTime);

    /**
     * 查询我参与的试卷
     */
    List<Map<String, Object>> findMyInvolvedList(String userId, Integer state, int offset, int limit);

    /**
     * 统计我参与的试卷数量
     */
    int countMyInvolved(String userId, Integer state);

    /**
     * 查询我发起的试卷
     */
    List<Map<String, Object>> findMyInitiatedList(String userId, int offset, int limit);

    /**
     * 统计我发起的试卷数量
     */
    int countMyInitiated(String userId);

    /**
     * 检查用户是否有权限访问试卷
     */
    boolean checkUserAccess(String testpaperId, String userId);

    /**
     * 检查用户是否已提交过答案
     */
    boolean checkUserSubmitted(String testpaperId, String userId);

    /**
     * 增加试卷提交人数
     */
    int incrementSubmitCount(String testpaperId, LocalDateTime updateTime);
}
