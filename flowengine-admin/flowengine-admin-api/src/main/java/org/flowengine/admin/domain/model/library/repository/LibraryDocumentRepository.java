package org.flowengine.admin.domain.model.library.repository;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.flowengine.admin.domain.model.library.entity.LibraryDocumentPO;

import java.util.List;
import java.util.Optional;

/**
 * 知识库文档仓储接口
 * 
 * 开发时间：2026-09-04
 * 职责：定义知识库文档的数据访问接口
 */
public interface LibraryDocumentRepository {

    /**
     * 根据ID查询文档
     * 
     * @param id 文档ID
     * @return 文档实体
     */
    Optional<LibraryDocumentPO> findById(Long id);

    /**
     * 根据知识库ID查询文档列表
     * 
     * @param libraryId 知识库ID
     * @return 文档列表
     */
    List<LibraryDocumentPO> findByLibraryId(Long libraryId);

    /**
     * 根据知识库ID和状态查询文档列表
     * 
     * @param libraryId 知识库ID
     * @param status 状态
     * @return 文档列表
     */
    List<LibraryDocumentPO> findByLibraryIdAndStatus(Long libraryId, String status);

    /**
     * 根据父文档ID查询子文档列表
     * 
     * @param parentId 父文档ID
     * @return 文档列表
     */
    List<LibraryDocumentPO> findByParentId(Long parentId);

    /**
     * 查询顶级文档（父文档ID为空）
     * 
     * @param libraryId 知识库ID
     * @return 文档列表
     */
    List<LibraryDocumentPO> findTopLevelByLibraryId(Long libraryId);

    /**
     * 保存文档
     * 
     * @param entity 文档实体
     * @return 保存后的ID
     */
    Long save(LibraryDocumentPO entity);

    /**
     * 更新文档
     * 
     * @param entity 文档实体
     * @return 是否更新成功
     */
    boolean updateById(LibraryDocumentPO entity);

    /**
     * 根据ID删除文档
     * 
     * @param id 文档ID
     * @return 是否删除成功
     */
    boolean deleteById(Long id);

    /**
     * 根据知识库ID删除所有文档
     * 
     * @param libraryId 知识库ID
     * @return 是否删除成功
     */
    boolean deleteByLibraryId(Long libraryId);

    /**
     * 统计知识库文档数量
     * 
     * @param libraryId 知识库ID
     * @return 文档数量
     */
    Long countByLibraryId(Long libraryId);

    /**
     * 增加浏览次数
     * 
     * @param id 文档ID
     * @return 是否更新成功
     */
    boolean incrementViewCount(Long id);

    /**
     * 增加点赞次数
     * 
     * @param id 文档ID
     * @return 是否更新成功
     */
    boolean incrementLikeCount(Long id);

    /**
     * 减少点赞次数
     * 
     * @param id 文档ID
     * @return 是否更新成功
     */
    boolean decrementLikeCount(Long id);

    /**
     * 分页查询文档
     * 
     * @param page 分页对象
     * @param libraryId 知识库ID（可选）
     * @param parentId 父文档ID（可选）
     * @param documentType 文档类型（可选）
     * @param status 状态（可选）
     * @param isTop 是否置顶（可选）
     * @param isRecommend 是否推荐（可选）
     * @param title 标题（模糊查询，可选）
     * @param startTime 开始时间（可选）
     * @param endTime 结束时间（可选）
     * @return 分页结果
     */
    IPage<LibraryDocumentPO> queryPage(Page<LibraryDocumentPO> page, Long libraryId, Long parentId,
                                       String documentType, String status, String isTop, String isRecommend,
                                       String title, java.time.LocalDateTime startTime, java.time.LocalDateTime endTime);

    /**
     * 根据知识库ID和是否置顶查询文档列表
     * 
     * @param libraryId 知识库ID
     * @param isTop 是否置顶
     * @param status 状态
     * @return 文档列表
     */
    List<LibraryDocumentPO> findByLibraryIdAndIsTop(Long libraryId, String isTop, String status);

    /**
     * 根据知识库ID和是否推荐查询文档列表
     * 
     * @param libraryId 知识库ID
     * @param isRecommend 是否推荐
     * @param status 状态
     * @return 文档列表
     */
    List<LibraryDocumentPO> findByLibraryIdAndIsRecommend(Long libraryId, String isRecommend, String status);
}
