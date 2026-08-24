package org.flowengine.community.domain.service.testpaper;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 试卷用户答案服务（Domain Service）
 * <p>
 * 提供试卷用户答案的查询和操作接口，
 * 解耦 Application 层与 Infrastructure 层的 Mapper 依赖。
 * </p>
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface TestpaperUserAnswerService {

    /**
     * 批量保存用户答案
     * @param answers 答案数据（Map包含字段：testpaperId, questionId, userId, userName, userAnswer, isCorrect, score, answerDate等）
     */
    int batchSaveAnswers(List<Map<String, Object>> answers);

    /**
     * 查询用户提交的答案
     */
    List<Map<String, Object>> findUserAnswers(String testpaperId, String userId);

    /**
     * 查询所有用户答案（用于统计）
     */
    List<Map<String, Object>> findAllUserAnswers(String testpaperId);

    /**
     * 删除用户的所有答案
     */
    int deleteByUserId(String userId);

    /**
     * 删除试卷的所有答案
     */
    int deleteByTestpaperId(String testpaperId);

    /**
     * 查询用户排名数据
     */
    List<Map<String, Object>> findUserRanking(String testpaperId, int offset, int limit);

    /**
     * 统计参与人数
     */
    int countParticipants(String testpaperId);

    /**
     * 更新用户总分
     */
    void updateUserTotalScore(String testpaperId, String userId, Integer totalScore, LocalDateTime updateTime);
}