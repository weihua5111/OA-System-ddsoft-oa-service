package org.flowengine.community.domain.repository.community;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 题型仓储接口
 *
 * 题型是题库系统中的基础数据，用于分类题目的类型（如单选、多选、判断、问答等）
 */
public interface QsTypeRepository {

    /**
     * 根据ID查询题型
     */
    Optional<Map<String, Object>> findById(Long id);

    /**
     * 查询所有题型列表
     */
    List<Map<String, Object>> findAll();

    /**
     * 根据状态查询题型列表
     */
    List<Map<String, Object>> findByStatus(String status);

    /**
     * 查询题型列表（分页）
     */
    List<Map<String, Object>> findList(int offset, int limit);

    /**
     * 统计题型数量
     */
    int count();
}
