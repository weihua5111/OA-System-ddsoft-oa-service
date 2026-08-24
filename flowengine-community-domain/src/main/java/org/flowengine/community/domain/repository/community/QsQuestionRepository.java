package org.flowengine.community.domain.repository.community;

import org.flowengine.community.domain.model.community.aggregate.QsQuestion;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 题库问题仓储接口
 */
public interface QsQuestionRepository {

    /**
     * 根据ID查询问题
     */
    Optional<QsQuestion> findById(Long id);

    /**
     * 分页查询问题列表
     */
    List<Map<String, Object>> findList(String keyword, String columnId, String classId, String tag,
                                       String topFlag, String eliteFlag, int offset, int limit);

    /**
     * 统计问题列表数量
     */
    int count(String keyword, String columnId, String classId, String tag, String topFlag, String eliteFlag);

    /**
     * 根据用户ID查询问题列表
     */
    List<Map<String, Object>> findByUserId(String userId, int offset, int limit);

    /**
     * 根据用户ID统计问题数量
     */
    int countByUserId(String userId);

    /**
     * 保存问题
     */
    QsQuestion save(QsQuestion question);

    /**
     * 删除问题（软删除）
     */
    int deleteById(Long id);

    /**
     * 原子递减回答数
     */
    int decrementAnswerCount(Long id);
}
