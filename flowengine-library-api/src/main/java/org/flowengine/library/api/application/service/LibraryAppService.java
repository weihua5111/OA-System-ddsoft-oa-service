package org.flowengine.library.api.application.service;

import org.flowengine.library.api.application.dto.*;
import java.util.List;

/**
 * 知识库应用服务接口
 *
 * @author 陈伟华
 */
public interface LibraryAppService {

    // ==================== 知识库分类管理 ====================

    /**
     * 查询分类列表
     */
    List<CategoryDetailDTO> listCategories(CategoryQueryDTO query);

    /**
     * 获取分类详情
     */
    CategoryDetailDTO getCategoryDetail(String id);

    /**
     * 创建分类
     */
    String createCategory(CategoryCreateDTO dto, String username);

    /**
     * 更新分类
     */
    void updateCategory(String id, CategoryCreateDTO dto);

    /**
     * 删除分类
     */
    void deleteCategory(String id);

    // ==================== 知识库管理 ====================

    /**
     * 查询知识库列表
     */
    LibraryListResp listLibraries(LibraryQueryDTO query);

    /**
     * 获取知识库详情
     */
    LibraryDetailDTO getLibraryDetail(String id);

    /**
     * 创建知识库
     */
    String createLibrary(LibraryCreateDTO dto, String username);

    /**
     * 更新知识库
     */
    void updateLibrary(String id, LibraryCreateDTO dto);

    /**
     * 删除知识库
     */
    void deleteLibrary(String id);

    // ==================== 文档管理 ====================

    /**
     * 查询文档列表
     */
    DocumentListResp listDocuments(DocumentQueryDTO query);

    /**
     * 获取文档详情
     */
    DocumentDetailDTO getDocumentDetail(String id);

    /**
     * 创建文档
     */
    String createDocument(DocumentCreateDTO dto, String username);

    /**
     * 更新文档
     */
    void updateDocument(String id, DocumentCreateDTO dto);

    /**
     * 删除文档
     */
    void deleteDocument(String id);

    /**
     * 获取文档内容
     */
    DocumentContentDTO getDocumentContent(String id);

    /**
     * 发布文档
     */
    void publishDocument(String id);
}
