package org.flowengine.filemanager.domain.model.filemanager.repository;

import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileLibrary;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 文件管理仓储接口
 * 
 * 开发时间：2026-09-04
 * 职责：文件管理的持久化操作，不包含业务逻辑
 */
public interface FileManagerRepository {

    /**
     * 根据ID查询文件
     * @param id 文件ID
     * @return 文件库实体，不存在时返回空
     */
    Optional<FileLibrary> findById(Long id);

    /**
     * 保存文件
     * @param fileLibrary 文件库实体
     * @return 保存后的文件库实体
     */
    FileLibrary save(FileLibrary fileLibrary);

    /**
     * 更新文件
     * @param fileLibrary 文件库实体
     * @return 更新后的文件库实体
     */
    FileLibrary update(FileLibrary fileLibrary);

    /**
     * 删除文件
     * @param id 文件ID
     */
    void deleteById(Long id);

    /**
     * 根据文件路径查询文件
     * @param filePath 文件路径
     * @return 文件库实体，不存在时返回空
     */
    Optional<FileLibrary> findByPath(String filePath);

    /**
     * 根据父目录ID查询文件列表
     * @param parentId 父目录ID
     * @return 文件列表
     */
    List<FileLibrary> findByParentId(Long parentId);

    /**
     * 根据文件名查询文件
     * @param fileName 文件名
     * @return 文件列表
     */
    List<FileLibrary> findByName(String fileName);

    /**
     * 检查文件是否存在
     * @param filePath 文件路径
     * @return 是否存在
     */
    boolean existsByPath(String filePath);

    /**
     * 查询文库列表
     * @param userId 用户ID
     * @return 文库列表
     */
    List<Map<String, Object>> selectLibraryList(String userId);

    /**
     * 查询文件列表
     * @param fileName 文件名
     * @param fileType 文件类型
     * @param recycleFlag 回收站标志
     * @param createBy 创建者
     * @param libraryId 库ID
     * @param fileParentId 父目录ID
     * @param offset 偏移量
     * @param limit 限制数量
     * @return 文件列表
     */
    List<Map<String, Object>> selectFileList(String fileName, String fileType, String recycleFlag,
                                              String createBy, Long libraryId, Long fileParentId,
                                              int offset, int limit);
}