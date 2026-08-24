package org.flowengine.library.domain.repository;

import org.flowengine.library.domain.model.library.aggregate.Library;
import org.flowengine.library.domain.model.library.aggregate.LibraryCategory;
import org.flowengine.library.domain.model.library.aggregate.LibraryDocument;

import java.util.List;

/**
 * 知识库领域仓储接口
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface LibraryRepository {

    // ==================== 知识库分类 ====================

    List<LibraryCategory> findCategories(String name, String code, String parentId, Integer type, Integer status);

    LibraryCategory findCategoryById(String id);

    LibraryCategory saveCategory(LibraryCategory category);

    void updateCategory(LibraryCategory category);

    void deleteCategory(String id);

    // ==================== 知识库 ====================

    List<Library> findLibrariesPage(String name, String code, String categoryId, Integer status, Integer permissionType, int pageSize, int offset);

    long countLibraries(String name, String categoryId, Integer status);

    Library findLibraryById(String id);

    Library saveLibrary(Library library);

    void updateLibrary(Library library);

    void deleteLibrary(String id);

    void updateLibraryDocumentCount(String libraryId, long count);

    // ==================== 文档 ====================

    List<LibraryDocument> findDocumentsPage(String title, String libraryId, String categoryId, String parentId, String docType, Integer status, int pageSize, int offset);

    long countDocuments(String libraryId, Integer status);

    LibraryDocument findDocumentById(String id);

    LibraryDocument saveDocument(LibraryDocument document);

    void updateDocument(LibraryDocument document);

    void deleteDocument(String id);

    void incrementDocumentVisitCount(String id);
}
