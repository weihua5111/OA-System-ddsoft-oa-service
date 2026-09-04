package org.flowengine.admin.domain.model.library.repository;

import org.flowengine.admin.domain.model.library.entity.EbookPO;

import java.util.List;
import java.util.Optional;

/**
 * 电子书仓储接口
 * 
 * 开发时间：2026-09-04
 * 职责：定义电子书的数据访问接口
 */
public interface EbookRepository {

    /**
     * 根据ID查询电子书
     * 
     * @param id 电子书ID
     * @return 电子书实体
     */
    Optional<EbookPO> findById(Long id);

    /**
     * 根据编码查询电子书
     * 
     * @param ebookCode 电子书编码
     * @return 电子书实体
     */
    Optional<EbookPO> findByEbookCode(String ebookCode);

    /**
     * 查询所有电子书
     * 
     * @return 电子书列表
     */
    List<EbookPO> findAll();

    /**
     * 查询已发布的电子书
     * 
     * @return 电子书列表
     */
    List<EbookPO> findAllPublished();

    /**
     * 根据分类查询电子书
     * 
     * @param category 分类
     * @return 电子书列表
     */
    List<EbookPO> findByCategory(String category);

    /**
     * 保存电子书
     * 
     * @param entity 电子书实体
     * @return 保存后的ID
     */
    Long save(EbookPO entity);

    /**
     * 更新电子书
     * 
     * @param entity 电子书实体
     * @return 是否更新成功
     */
    boolean updateById(EbookPO entity);

    /**
     * 根据ID删除电子书
     * 
     * @param id 电子书ID
     * @return 是否删除成功
     */
    boolean deleteById(Long id);

    /**
     * 增加浏览次数
     * 
     * @param id 电子书ID
     * @return 是否更新成功
     */
    boolean incrementViewCount(Long id);

    /**
     * 增加阅读次数
     * 
     * @param id 电子书ID
     * @return 是否更新成功
     */
    boolean incrementReadCount(Long id);

    /**
     * 增加下载次数
     * 
     * @param id 电子书ID
     * @return 是否更新成功
     */
    boolean incrementDownloadCount(Long id);

    /**
     * 更新评分
     * 
     * @param id 电子书ID
     * @param score 新评分
     * @param scoreCount 评分人数
     * @return 是否更新成功
     */
    boolean updateScore(Long id, Double score, Integer scoreCount);

    /**
     * 更新章节数量
     * 
     * @param id 电子书ID
     * @param chapterCount 章节数量
     * @return 是否更新成功
     */
    boolean updateChapterCount(Long id, Integer chapterCount);
}
