package org.flowengine.admin.domain.model.library.repository;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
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
     * 分页查询电子书
     * 
     * @param page 分页对象
     * @param ebookCode 电子书编码（可选）
     * @param ebookName 电子书名称（模糊查询，可选）
     * @param author 作者（模糊查询，可选）
     * @param category 分类（可选）
     * @param status 状态（可选）
     * @param accessLevel 访问权限（可选）
     * @param isFree 是否免费（可选）
     * @param startTime 开始时间（可选）
     * @param endTime 结束时间（可选）
     * @return 分页结果
     */
    IPage<EbookPO> queryPage(Page<EbookPO> page, String ebookCode, String ebookName, String author,
                             String category, String status, String accessLevel, Integer isFree,
                             java.time.LocalDateTime startTime, java.time.LocalDateTime endTime);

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

    /**
     * 检查电子书编码是否唯一
     * 
     * @param ebookCode 电子书编码
     * @param excludeId 排除的ID（用于更新时检查）
     * @return 是否唯一
     */
    boolean checkCodeUnique(String ebookCode, Long excludeId);
}
