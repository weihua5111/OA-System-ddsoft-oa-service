package org.flowengine.community.infrastructure.community.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.community.infrastructure.community.persistence.TestpaperUserAnswerPO;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 试卷用户答案Mapper接口
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface TestpaperUserAnswerMapper extends BaseMapper<TestpaperUserAnswerPO> {

    /**
     * 批量保存用户答案
     *
     * @param answers 答案列表
     * @return 影响行数
     */
    int batchInsertAnswers(@Param("answers") List<TestpaperUserAnswerPO> answers);

    /**
     * 查询用户提交的答案
     *
     * @param testpaperId 试卷ID
     * @param userId      用户ID
     * @return 答案列表
     */
    List<Map<String, Object>> selectUserAnswers(
            @Param("testpaperId") String testpaperId,
            @Param("userId") String userId);

    /**
     * 查询所有用户答案（用于统计）
     *
     * @param testpaperId 试卷ID
     * @return 答案列表
     */
    List<Map<String, Object>> selectAllUserAnswers(@Param("testpaperId") String testpaperId);

    /**
     * 删除用户的所有答案
     *
     * @param testpaperId 试卷ID
     * @param userId      用户ID
     * @return 影响行数
     */
    int deleteUserAnswers(
            @Param("testpaperId") String testpaperId,
            @Param("userId") String userId);

    /**
     * 查询用户排名数据
     *
     * @param testpaperId 试卷ID
     * @param offset      偏移量
     * @param limit       每页数量
     * @return 排名列表
     */
    List<Map<String, Object>> selectUserRanking(
            @Param("testpaperId") String testpaperId,
            @Param("offset") int offset,
            @Param("limit") int limit);

    /**
     * 统计参与人数
     *
     * @param testpaperId 试卷ID
     * @return 参与人数
     */
    int countParticipants(@Param("testpaperId") String testpaperId);

    /**
     * 获取用户最高分
     *
     * @param testpaperId 试卷ID
     * @param userId      用户ID
     * @return 最高分
     */
    Integer selectMaxScore(
            @Param("testpaperId") String testpaperId,
            @Param("userId") String userId);

    /**
     * 检查用户是否已答题
     *
     * @param testpaperId 试卷ID
     * @param userId      用户ID
     * @return 是否已答题
     */
    int checkUserAnswered(
            @Param("testpaperId") String testpaperId,
            @Param("userId") String userId);

    /**
     * 更新用户总分
     *
     * @param testpaperId  试卷ID
     * @param userId      用户ID
     * @param totalScore  总分
     * @param updateTime  更新时间
     * @return 影响行数
     */
    int updateUserTotalScore(
            @Param("testpaperId") String testpaperId,
            @Param("userId") String userId,
            @Param("totalScore") Integer totalScore,
            @Param("updateTime") LocalDateTime updateTime);
}
