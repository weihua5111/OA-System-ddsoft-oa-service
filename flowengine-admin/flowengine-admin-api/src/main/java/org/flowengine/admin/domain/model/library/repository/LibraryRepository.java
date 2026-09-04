package org.flowengine.admin.domain.model.library.repository;

import org.flowengine.admin.domain.model.library.entity.LibraryPO;

import java.util.List;
import java.util.Optional;

/**
 * 知识库仓储接口
 * 
 * 开发时间：2026-09-04
 * 职责：定义知识库的数据访问接口
 */
public interface LibraryRepository {

    /**
     * 根据ID查询知识库
     * 
     * @param id 知识库ID
     * @return 知识库实体
     */
    Optional<LibraryPO> findById(Long id);

    /**
     * 根据编码查询知识库
     * 
     * @param libraryCode 知识库编码
     * @return 知识库实体
     */
    Optional<LibraryPO> findByLibraryCode(String libraryCode);

    /**
     * 查询所有知识库
     * 
     * @return 知识库列表
     */
    List<LibraryPO> findAll();

    /**
     * 查询已发布的知识库
     * 
     * @return 知识库列表
     */
    List<LibraryPO> findAllPublished();

    /**
     * 根据分类查询知识库
     * 
     * @param category 分类
     * @return 知识库列表
     */
    List<LibraryPO> findByCategory(String category);

    /**
     * 保存知识库
     * 
     * @param entity 知识库实体
     * @return 保存后的ID
     */
    Long save(LibraryPO entity);

    /**
     * 更新知识库
     * 
     * @param entity 知识库实体
     * @return 是否更新成功
     */
    boolean updateById(LibraryPO entity);

    /**
     * 根据ID删除知识库
     * 
     * @param id 知识库ID
     * @return 是否删除成功
     */
    boolean deleteById(Long id);

    /**
     * 增加浏览次数
     * 
     * @param id 知识库ID
     * @return 是否更新成功
     */
    boolean incrementViewCount(Long id);

    /**
     * 增加点赞次数
     * 
     * @param id 知识库ID
     * @return 是否更新成功
     */
    boolean incrementLikeCount(Long id);

    /**
     * 减少点赞次数
     * 
     * @param id 知识库ID
     * @return 是否更新成功
     */
    boolean decrementLikeCount(Long id);

    /**
     * 增加收藏次数
     * 
     * @param id 知识库ID
     * @return 是否更新成功
     */
    boolean incrementCollectCount(Long id);

    /**
     * 减少收藏次数
     * 
     * @param id 知识库ID
     * @return 是否更新成功
     */
    boolean decrementCollectCount(Long id);

    /**
     * 更新文档数量
     * 
     * @param id 知识库ID
     * @param count 文档数量
     * @return 是否更新成功
     */
    boolean updateDocumentCount(Long id, Integer count);
}
