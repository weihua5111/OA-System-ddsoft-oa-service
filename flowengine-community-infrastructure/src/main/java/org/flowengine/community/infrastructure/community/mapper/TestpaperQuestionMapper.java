package org.flowengine.community.infrastructure.community.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.community.infrastructure.community.persistence.TestpaperQuestionPO;

import java.util.List;
import java.util.Map;

/**
 * 试卷题目Mapper接口
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface TestpaperQuestionMapper extends BaseMapper<TestpaperQuestionPO> {

    /**
     * 根据试卷ID查询题目列表
     *
     * @param testpaperId 试卷ID
     * @return 题目列表
     */
    List<Map<String, Object>> selectQuestionsByTestpaperId(@Param("testpaperId") String testpaperId);

    /**
     * 批量插入题目
     *
     * @param questions 题目列表
     * @return 影响行数
     */
    int batchInsertQuestions(@Param("questions") List<TestpaperQuestionPO> questions);

    /**
     * 根据试卷ID删除所有题目（逻辑删除）
     *
     * @param testpaperId 试卷ID
     * @param updateBy    更新人
     * @param updateTime  更新时间
     * @return 影响行数
     */
    int deleteQuestionsByTestpaperId(
            @Param("testpaperId") String testpaperId,
            @Param("updateBy") String updateBy,
            @Param("updateTime") java.time.LocalDateTime updateTime);

    /**
     * 批量删除题目（逻辑删除）
     *
     * @param ids       题目ID列表
     * @param updateBy  更新人
     * @param updateTime 更新时间
     * @return 影响行数
     */
    int batchDeleteQuestions(
            @Param("ids") List<String> ids,
            @Param("updateBy") String updateBy,
            @Param("updateTime") java.time.LocalDateTime updateTime);

    /**
     * 更新题目
     *
     * @param question 题目
     * @return 影响行数
     */
    int updateQuestion(@Param("question") TestpaperQuestionPO question);

    /**
     * 统计试卷单选题数量
     *
     * @param testpaperId 试卷ID
     * @param questionType 题目类型
     * @return 数量
     */
    int countQuestionsByType(
            @Param("testpaperId") String testpaperId,
            @Param("questionType") Integer questionType);
}
