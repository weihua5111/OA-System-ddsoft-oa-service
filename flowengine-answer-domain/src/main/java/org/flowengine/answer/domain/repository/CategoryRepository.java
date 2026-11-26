package org.flowengine.answer.domain.repository;

import org.flowengine.answer.domain.entity.QaCategory;

import java.util.List;

/**
 * 分类仓储接口。
 * 20261126-chenweihua：实现在 infrastructure.repository.impl（Task 4）。
 * 删除保护（分类下有题禁删）由应用层调 QuestionRepository.countByCategory 判定，本接口不做级联。
 */
public interface CategoryRepository {

    /** 启用分类（status='0'），按 sort 升序 */
    List<QaCategory> selectEnabled();

    QaCategory selectById(Long id);

    int insert(QaCategory c);

    int update(QaCategory c);

    int softDeleteById(Long id);

    /** 同名未删除分类是否存在（新增/改名查重） */
    boolean existsByName(String name);
}
