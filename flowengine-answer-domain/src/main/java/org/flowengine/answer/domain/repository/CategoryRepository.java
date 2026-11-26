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

    /**
     * 全部未删除分类（含停用），按 sort 升序——管理端分类列表用（Task 10）。
     * 20261126-chenweihua：selectEnabled 只给元数据/发布侧，管理端必须能看到停用项才能重新启用。
     */
    List<QaCategory> selectAll();

    QaCategory selectById(Long id);

    /**
     * 批量取未删除分类：列表页组装 categoryName 用，禁 N+1（Task 6 消费）。
     * ids 为空时返回空列表；含停用分类（历史问题可能挂在已停用分类下，名称仍要可显示）。
     */
    List<QaCategory> selectByIds(List<Long> ids);

    int insert(QaCategory c);

    int update(QaCategory c);

    int softDeleteById(Long id);

    /** 同名未删除分类是否存在（新增/改名查重） */
    boolean existsByName(String name);
}
