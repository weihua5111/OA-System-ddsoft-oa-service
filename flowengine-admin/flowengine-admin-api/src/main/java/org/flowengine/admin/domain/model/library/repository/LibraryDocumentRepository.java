package org.flowengine.admin.domain.model.library.repository;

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
}
