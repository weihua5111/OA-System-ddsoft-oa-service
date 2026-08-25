package org.flowengine.filemanager.application.filemanager.service;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.filemanager.infrastructure.filemanager.mapper.FeFileManagerMapper;
import org.flowengine.filemanager.infrastructure.filemanager.mapper.FeFileManagerRecycleMapper;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

/**
 * 20260401-文件查询服务
 * 高性能拆分：按业务域拆分Service，单类≤300行，单方法≤30行
 */
@Slf4j
@Service
public class FeFileQueryService {

    private final FeFileManagerMapper fileMapper;
    private final FeFileManagerRecycleMapper recycleMapper;

    public FeFileQueryService(FeFileManagerMapper fileMapper,
                             FeFileManagerRecycleMapper recycleMapper) {
        this.fileMapper = fileMapper;
        this.recycleMapper = recycleMapper;
    }

    /**
     * 20260401-查询文件列表（分页）
     */
    public Map<String, Object> findFileList(String fileName, String fileType, String recycleFlag,
                                            String userId, Long libraryId, Long parentId,
                                            int pageNo, int pageSize) {
        int offset = (pageNo - 1) * pageSize;
        List<Map<String, Object>> list = fileMapper.selectFileList(
                fileName, fileType, recycleFlag, userId, libraryId, parentId, offset, pageSize);
        Integer total = fileMapper.selectFileListCount(
                fileName, fileType, recycleFlag, userId, libraryId, parentId);
        return Map.of("list", list, "total", total, "pageNo", pageNo, "pageSize", pageSize);
    }

    /**
     * 20260401-查询根目录文件
     */
    public List<Map<String, Object>> findRootFiles(String userId, String recycleFlag) {
        return fileMapper.selectRootFiles(userId, recycleFlag);
    }

    /**
     * 20260401-查询子目录文件
     */
    public List<Map<String, Object>> findChildFiles(Long parentId, String userId, String recycleFlag) {
        return fileMapper.selectChildFiles(parentId, userId, recycleFlag);
    }

    /**
     * 20260401-根据文件ID查询
     * 20260603-增加浏览时自动计数
     */
    public Map<String, Object> findById(Long fileId) {
        List<Map<String, Object>> list = fileMapper.selectFileList(null, null, null, null, null, fileId, 0, 1);
        if (!list.isEmpty()) {
            // 自动增加浏览次数
            fileMapper.incrementBrowseCount(fileId);
        }
        return list.isEmpty() ? null : list.get(0);
    }

    /**
     * 20260401-查询所有文件夹（用于树形选择）
     */
    public List<Map<String, Object>> findAllFolders(String userId) {
        return fileMapper.selectAllFolders(userId);
    }

    /**
     * 20260401-查询回收站列表
     * ✅ 20260604-100%对齐：返回结构使用 "list" 字段（与j系统一致）
     */
    public Map<String, Object> findRecycleList(String userId, int pageNo, int pageSize) {
        int offset = (pageNo - 1) * pageSize;
        List<Map<String, Object>> list = recycleMapper.selectRecycleList(userId, offset, pageSize);
        Integer total = recycleMapper.selectRecycleCount(userId);
        return Map.of("list", list, "total", total, "pageNo", pageNo, "pageSize", pageSize);
    }

    /**
     * 20260407-查询最近访问文件
     */
    public Map<String, Object> findRecentFiles(String userId, int pageNo, int pageSize) {
        int offset = (pageNo - 1) * pageSize;
        List<Map<String, Object>> list = fileMapper.selectRecentFiles(userId, offset, pageSize);
        Integer total = fileMapper.selectRecentFilesCount(userId);
        return Map.of("list", list, "total", total, "pageNo", pageNo, "pageSize", pageSize);
    }

    /**
     * 20260407-查询收藏/常用文件
     */
    public Map<String, Object> findFavoriteFiles(String userId, int pageNo, int pageSize) {
        int offset = (pageNo - 1) * pageSize;
        List<Map<String, Object>> list = fileMapper.selectFavoriteFiles(userId, offset, pageSize);
        Integer total = fileMapper.selectFavoriteFilesCount(userId);
        return Map.of("list", list, "total", total, "pageNo", pageNo, "pageSize", pageSize);
    }

    /**
     * 20260407-记录最近访问
     */
    public void recordRecentAccess(String userId, Long fileId) {
        fileMapper.insertRecentAccess(userId, fileId);
    }

    /**
     * 20260407-查询子文件夹列表
     */
    public List<Map<String, Object>> findChildFolders(Long parentId, String userId) {
        return fileMapper.selectChildFolders(parentId, userId);
    }

    /**
     * 20260407-在文库中搜索文件
     */
    public List<Map<String, Object>> searchFilesInLibrary(Long libraryId, String fileName, String userId) {
        return fileMapper.selectFilesInLibraryByName(libraryId, fileName, userId);
    }

    /**
     * 20260428-在文库中搜索文件（分页）
     */
    public Map<String, Object> searchInLibrary(Long libraryId, String keyword, String userId, int pageNo, int pageSize) {
        int offset = (pageNo - 1) * pageSize;
        List<Map<String, Object>> list = fileMapper.searchFilesInLibrary(libraryId, keyword, userId, offset, pageSize);
        Integer total = fileMapper.searchFilesInLibraryCount(libraryId, keyword, userId);
        return Map.of("list", list, "total", total, "pageNo", pageNo, "pageSize", pageSize);
    }

    /**
     * 20260428-获取树形目录
     * @param parentId 父目录ID，null表示获取根目录
     * @param userId 用户ID
     * @param recursive 是否递归获取子目录
     */
    public List<Map<String, Object>> getFileTree(Long parentId, String userId, boolean recursive) {
        List<Map<String, Object>> result = new java.util.ArrayList<>();
        List<Map<String, Object>> items = fileMapper.selectFileTree(parentId, userId);

        for (Map<String, Object> item : items) {
            if (recursive && "folder".equals(item.get("file_type"))) {
                // 递归获取子目录
                List<Map<String, Object>> children = getFileTree((Long) item.get("id"), userId, true);
                item.put("children", children);
                item.put("hasChildren", !children.isEmpty());
            }
            result.add(item);
        }
        return result;
    }

    /**
     * 20260428-获取根目录树
     */
    public List<Map<String, Object>> getRootTree(String userId) {
        return getFileTree(null, userId, true);
    }

    // ==================== 20260603 全局文件搜索 ====================

    /**
     * 20260603-全局搜索文件
     * 支持按文件名、文件描述、标签、后缀搜索
     * 支持按文件类型筛选
     * 返回分页结果
     *
     * @param keyword  搜索关键字
     * @param fileType 文件类型筛选（可选）
     * @param userId   当前用户ID
     * @param pageNo   页码
     * @param pageSize 每页条数
     * @return 分页结果
     */
    public Map<String, Object> searchAllFiles(String keyword, String fileType, String userId, int pageNo, int pageSize) {
        int offset = (pageNo - 1) * pageSize;
        List<Map<String, Object>> list = fileMapper.searchAllFiles(keyword, fileType, userId, offset, pageSize);
        Integer total = fileMapper.searchAllFilesCount(keyword, fileType, userId);
        return Map.of("list", list, "total", total, "pageNo", pageNo, "pageSize", pageSize);
    }
}
