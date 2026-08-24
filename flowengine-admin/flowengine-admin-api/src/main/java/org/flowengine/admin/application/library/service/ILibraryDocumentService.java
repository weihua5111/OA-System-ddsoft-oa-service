package org.flowengine.admin.application.library.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.flowengine.admin.web.library.dto.LibraryDocumentCreateDTO;
import org.flowengine.admin.web.library.dto.LibraryDocumentQueryDTO;
import org.flowengine.admin.web.library.dto.LibraryDocumentUpdateDTO;
import org.flowengine.admin.web.library.vo.DocumentTreeVO;
import org.flowengine.admin.web.library.vo.LibraryDocumentVO;

import java.util.List;

/**
 * 知识库文档管理 服务接口
 *
 * @author 陈伟华
 */
public interface ILibraryDocumentService {

    /**
     * 创建文档
     *
     * @param dto 创建参数
     * @return 文档ID
     */
    Long create(LibraryDocumentCreateDTO dto);

    /**
     * 更新文档
     *
     * @param dto 更新参数
     */
    void update(LibraryDocumentUpdateDTO dto);

    /**
     * 删除文档
     *
     * @param id 文档ID
     */
    void delete(Long id);

    /**
     * 获取文档详情
     *
     * @param id 文档ID
     * @return 文档VO
     */
    LibraryDocumentVO getById(Long id);

    /**
     * 分页查询文档列表
     *
     * @param dto 查询参数
     * @return 分页结果
     */
    Page<LibraryDocumentVO> queryPage(LibraryDocumentQueryDTO dto);

    /**
     * 获取文档树形结构
     *
     * @param libraryId 知识库ID
     * @return 树形列表
     */
    List<DocumentTreeVO> getTree(Long libraryId);

    /**
     * 预览文档
     *
     * @param id 文档ID
     * @return 文档内容
     */
    LibraryDocumentVO preview(Long id);

    /**
     * 增量浏览次数
     *
     * @param id 文档ID
     */
    void incrementViewCount(Long id);

    /**
     * 增量点赞次数
     *
     * @param id 文档ID
     */
    void incrementLikeCount(Long id);

    /**
     * 获取置顶文档
     *
     * @param libraryId 知识库ID
     * @return 文档列表
     */
    List<LibraryDocumentVO> getTopDocuments(Long libraryId);

    /**
     * 获取推荐文档
     *
     * @param libraryId 知识库ID
     * @return 文档列表
     */
    List<LibraryDocumentVO> getRecommendDocuments(Long libraryId);
}
