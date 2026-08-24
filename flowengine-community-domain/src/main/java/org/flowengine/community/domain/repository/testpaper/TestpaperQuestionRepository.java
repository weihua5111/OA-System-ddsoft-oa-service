package org.flowengine.community.domain.repository.testpaper;

import org.flowengine.community.domain.model.testpaper.aggregate.TestpaperQuestion;

import java.util.List;
import java.util.Optional;

/**
 * 试卷题目仓储接口
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface TestpaperQuestionRepository {

    /**
     * 根据ID查询题目
     *
     * @param id 题目ID
     * @return 题目
     */
    Optional<TestpaperQuestion> findById(Long id);

    /**
     * 根据试卷ID查询所有题目
     *
     * @param testpaperId 试卷ID
     * @return 题目列表
     */
    List<TestpaperQuestion> findByTestpaperId(String testpaperId);

    /**
     * 根据试卷ID查询题目（按排序号升序）
     *
     * @param testpaperId 试卷ID
     * @return 题目列表
     */
    List<TestpaperQuestion> findByTestpaperIdOrderBySort(String testpaperId);

    /**
     * 根据试卷ID和题目类型查询题目
     *
     * @param testpaperId  试卷ID
     * @param questionType 题目类型
     * @return 题目列表
     */
    List<TestpaperQuestion> findByTestpaperIdAndType(String testpaperId, Integer questionType);

    /**
     * 分页查询题目列表
     *
     * @param testpaperId 试卷ID
     * @param keyword     关键词
     * @param questionType 题目类型
     * @param pageNo       页码
     * @param pageSize     每页数量
     * @return 题目列表
     */
    List<TestpaperQuestion> findList(String testpaperId, String keyword, Integer questionType, int pageNo, int pageSize);

    /**
     * 统计题目数量
     *
     * @param testpaperId  试卷ID
     * @param keyword      关键词
     * @param questionType 题目类型
     * @return 数量
     */
    int count(String testpaperId, String keyword, Integer questionType);

    /**
     * 保存题目
     *
     * @param question 题目
     * @return 保存后的题目
     */
    TestpaperQuestion save(TestpaperQuestion question);

    /**
     * 批量保存题目
     *
     * @param questions 题目列表
     * @return 保存数量
     */
    int batchSave(List<TestpaperQuestion> questions);

    /**
     * 更新题目
     *
     * @param question 题目
     * @return 更新后的题目
     */
    TestpaperQuestion update(TestpaperQuestion question);

    /**
     * 根据ID删除题目（逻辑删除）
     *
     * @param id       题目ID
     * @param updateBy 更新人
     */
    void deleteById(Long id, String updateBy);

    /**
     * 根据试卷ID删除所有题目（逻辑删除）
     *
     * @param testpaperId 试卷ID
     * @param updateBy   更新人
     * @return 删除数量
     */
    int deleteByTestpaperId(String testpaperId, String updateBy);

    /**
     * 批量删除题目（逻辑删除）
     *
     * @param ids      题目ID列表
     * @param updateBy 更新人
     * @return 删除数量
     */
    int batchDelete(List<Long> ids, String updateBy);

    /**
     * 统计试卷各类型题目数量
     *
     * @param testpaperId  试卷ID
     * @param questionType 题目类型
     * @return 数量
     */
    int countByType(String testpaperId, Integer questionType);

    /**
     * 计算试卷总分
     *
     * @param testpaperId 试卷ID
     * @return 总分
     */
    int calculateTotalScore(String testpaperId);

    /**
     * 批量更新题目排序
     *
     * @param questionSorts 题目ID和排序的映射
     */
    void updateSorts(List<Object> questionSorts);

    /**
     * 检查题目是否属于指定试卷
     *
     * @param questionId  题目ID
     * @param testpaperId 试卷ID
     * @return 是否属于
     */
    boolean belongsTo(String questionId, String testpaperId);
}