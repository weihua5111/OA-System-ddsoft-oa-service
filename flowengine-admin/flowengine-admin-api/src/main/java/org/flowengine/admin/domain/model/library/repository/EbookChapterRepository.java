package org.flowengine.admin.domain.model.library.repository;

import org.flowengine.admin.domain.model.library.entity.EbookChapterPO;

import java.util.List;
import java.util.Optional;

/**
 * 电子书章节仓储接口
 * 
 * 开发时间：2026-09-04
 * 职责：定义电子书章节的数据访问接口
 */
public interface EbookChapterRepository {

    /**
     * 根据ID查询章节
     * 
     * @param id 章节ID
     * @return 章节实体
     */
    Optional<EbookChapterPO> findById(Long id);

    /**
     * 根据电子书ID查询章节列表
     * 
     * @param ebookId 电子书ID
     * @return 章节列表
     */
    List<EbookChapterPO> findByEbookId(Long ebookId);

    /**
     * 根据父章节ID查询子章节列表
     * 
     * @param parentId 父章节ID
     * @return 章节列表
     */
    List<EbookChapterPO> findByParentId(Long parentId);

    /**
     * 查询顶级章节（父章节ID为空）
     * 
     * @param ebookId 电子书ID
     * @return 章节列表
     */
    List<EbookChapterPO> findTopLevelByEbookId(Long ebookId);

    /**
     * 保存章节
     * 
     * @param entity 章节实体
     * @return 保存后的ID
     */
    Long save(EbookChapterPO entity);

    /**
     * 更新章节
     * 
     * @param entity 章节实体
     * @return 是否更新成功
     */
    boolean updateById(EbookChapterPO entity);

    /**
     * 根据ID删除章节
     * 
     * @param id 章节ID
     * @return 是否删除成功
     */
    boolean deleteById(Long id);

    /**
     * 根据电子书ID删除所有章节
     * 
     * @param ebookId 电子书ID
     * @return 是否删除成功
     */
    boolean deleteByEbookId(Long ebookId);

    /**
     * 统计电子书章节数量
     * 
     * @param ebookId 电子书ID
     * @return 章节数量
     */
    Long countByEbookId(Long ebookId);

    /**
     * 增加阅读次数
     * 
     * @param id 章节ID
     * @return 是否更新成功
     */
    boolean incrementViewCount(Long id);

    /**
     * 批量保存章节
     * 
     * @param entities 章节实体列表
     * @return 是否保存成功
     */
    boolean saveBatch(List<EbookChapterPO> entities);

    /**
     * 统计电子书字数
     * 
     * @param ebookId 电子书ID
     * @return 总字数
     */
    Long sumWordCountByEbookId(Long ebookId);
}
