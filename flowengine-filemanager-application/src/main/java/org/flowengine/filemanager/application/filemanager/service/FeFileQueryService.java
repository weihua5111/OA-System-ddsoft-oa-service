package org.flowengine.filemanager.application.filemanager.service;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileManagerRepository;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileRecycleRepository;
import org.springframework.stereotype.Service;

import java.io.File;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 20260401-文件查询服务
 * 高性能拆分：按业务域拆分Service，单类≤300行，单方法≤30行
 * 
 * 2026-09-07-DDD整改：使用 Repository 接口替代直接依赖 Mapper
 * 2026-09-09-chenweihua-增加缓存使用：集成FeFileManagerCacheService
 */
@Slf4j
@Service
public class FeFileQueryService {

    private final FileManagerRepository fileManagerRepository;
    private final FileRecycleRepository recycleRepository;
    private final FeFileManagerCacheService cacheService;

    public FeFileQueryService(FileManagerRepository fileManagerRepository,
                             FileRecycleRepository recycleRepository,
                             FeFileManagerCacheService cacheService) {
        this.fileManagerRepository = fileManagerRepository;
        this.recycleRepository = recycleRepository;
        this.cacheService = cacheService;
    }

    /**
     * 20260401-查询文件列表（分页）
     * ✅ 20260909-使用数据库file_exists字段过滤物理文件不存在的记录
     * 20260909-chenweihua-修复分页bug：total应该为数据库总记录数，而非当前页记录数
     */
    public Map<String, Object> findFileList(String fileName, String fileType, String recycleFlag,
                                            String userId, Long libraryId, Long parentId,
                                            int pageNo, int pageSize) {
        int offset = (pageNo - 1) * pageSize;
        
        // 先获取总记录数
        Integer total = fileManagerRepository.selectFileListCount(
                fileName, fileType, recycleFlag, userId, libraryId, parentId);
        
        List<Map<String, Object>> list = fileManagerRepository.selectFileList(
                fileName, fileType, recycleFlag, userId, libraryId, parentId, offset, pageSize);
        
        // 从数据库读取file_exists字段，过滤掉不存在的记录
        List<Map<String, Object>> filteredList = new java.util.ArrayList<>();
        for (Map<String, Object> file : list) {
            Object fileExists = file.get("file_exists");
            // file_exists=1表示存在，=0表示不存在，null表示未检查（默认视为存在）
            if (fileExists == null || "1".equals(String.valueOf(fileExists))) {
                filteredList.add(file);
            } else {
                log.debug("过滤物理文件不存在的记录: id={}, fileName={}, file_exists={}",
                    file.get("id"), file.get("file_name"), fileExists);
            }
        }
        
        return Map.of("list", filteredList, "total", total, "pageNo", pageNo, "pageSize", pageSize);
    }

    /**
     * 20260401-查询根目录文件
     */
    public List<Map<String, Object>> findRootFiles(String userId, String recycleFlag) {
        List<Map<String, Object>> files = fileManagerRepository.selectRootFiles(userId, recycleFlag);
        // 添加文件存在状态
        return addFileExistsStatus(files);
    }

    /**
     * 20260401-查询子目录文件
     */
    public List<Map<String, Object>> findChildFiles(Long parentId, String userId, String recycleFlag) {
        List<Map<String, Object>> files = fileManagerRepository.selectChildFiles(parentId, userId, recycleFlag);
        // 添加文件存在状态
        return addFileExistsStatus(files);
    }

    /**
     * 20260401-根据文件ID查询
     * 20260603-增加浏览时自动计数
     * 20260909-chenweihua-增加缓存：先从缓存获取，缓存未命中再查询数据库
     * 20260909-chenweihua-修复缓存数据完整性：缓存应该包含完整的文件信息
     */
    public Map<String, Object> findById(Long fileId) {
        // 先从缓存获取
        Object cached = cacheService.getCachedFileDetail(fileId);
        if (cached != null) {
            log.debug("缓存命中文件详情: fileId={}", fileId);
            return (Map<String, Object>) cached;
        }
        
        // 缓存未命中，查询数据库
        var file = fileManagerRepository.findById(fileId);
        if (file.isPresent()) {
            var fileLibrary = file.get();
            
            // 自动增加浏览次数
            fileManagerRepository.incrementBrowseCount(fileId);
            
            // 构建完整的文件详情缓存数据
            Map<String, Object> result = new HashMap<>();
            result.put("id", fileLibrary.getId());
            result.put("fileName", fileLibrary.getFileName());
            result.put("fileSize", fileLibrary.getFileSize());
            result.put("fileType", fileLibrary.getFileType());
            result.put("fileSuffix", fileLibrary.getFileSuffix());
            result.put("fileHref", fileLibrary.getFileHref());
            result.put("filePath", fileLibrary.getFilePath());
            result.put("fileParentId", fileLibrary.getFileParentId());
            result.put("fileFloor", fileLibrary.getFileFloor());
            result.put("versionNum", fileLibrary.getVersionNum());
            result.put("recycleFlag", fileLibrary.getRecycleFlag());
            result.put("fileNum", fileLibrary.getFileNum());
            result.put("libraryFlag", fileLibrary.getLibraryFlag());
            result.put("libraryId", fileLibrary.getLibraryId());
            result.put("isPublic", fileLibrary.getIsPublic());
            result.put("description", fileLibrary.getDescription());
            result.put("tags", fileLibrary.getTags());
            result.put("delFlag", fileLibrary.getDelFlag());
            result.put("createBy", fileLibrary.getCreateBy());
            result.put("createTime", fileLibrary.getCreateTime());
            result.put("updateBy", fileLibrary.getUpdateBy());
            result.put("updateTime", fileLibrary.getUpdateTime());
            
            // 缓存结果
            cacheService.cacheFileDetail(fileId, result);
            
            return result;
        }
        return null;
    }

    /**
     * 20260401-查询所有文件夹（用于树形选择）
     */
    public List<Map<String, Object>> findAllFolders(String userId) {
        return fileManagerRepository.selectAllFolders(userId);
    }

    /**
     * 20260401-查询回收站列表
     * ✅ 20260604-100%对齐：返回结构使用 "list" 字段（与j系统一致）
     */
    public Map<String, Object> findRecycleList(String userId, int pageNo, int pageSize) {
        int offset = (pageNo - 1) * pageSize;
        List<Map<String, Object>> list = recycleRepository.selectRecycleList(userId, offset, pageSize);
        Integer total = recycleRepository.selectRecycleCount(userId);
        return Map.of("list", list, "total", total, "pageNo", pageNo, "pageSize", pageSize);
    }

    /**
     * 20260407-查询最近访问文件
     */
    public Map<String, Object> findRecentFiles(String userId, int pageNo, int pageSize) {
        int offset = (pageNo - 1) * pageSize;
        List<Map<String, Object>> list = fileManagerRepository.selectRecentFiles(userId, offset, pageSize);
        Integer total = fileManagerRepository.selectRecentFilesCount(userId);
        return Map.of("list", list, "total", total, "pageNo", pageNo, "pageSize", pageSize);
    }

    /**
     * 20260407-查询收藏/常用文件
     */
    public Map<String, Object> findFavoriteFiles(String userId, int pageNo, int pageSize) {
        int offset = (pageNo - 1) * pageSize;
        List<Map<String, Object>> list = fileManagerRepository.selectFavoriteFiles(userId, offset, pageSize);
        Integer total = fileManagerRepository.selectFavoriteFilesCount(userId);
        return Map.of("list", list, "total", total, "pageNo", pageNo, "pageSize", pageSize);
    }

    /**
     * 20260407-记录最近访问
     */
    public void recordRecentAccess(String userId, Long fileId) {
        fileManagerRepository.insertRecentAccess(userId, fileId);
    }

    /**
     * 20260407-查询子文件夹列表
     */
    public List<Map<String, Object>> findChildFolders(Long parentId, String userId) {
        return fileManagerRepository.selectChildFolders(parentId, userId);
    }

    /**
     * 20260407-在文库中搜索文件
     */
    public List<Map<String, Object>> searchFilesInLibrary(Long libraryId, String fileName, String userId) {
        return fileManagerRepository.selectFilesInLibraryByName(libraryId, fileName, userId);
    }

    /**
     * 20260428-在文库中搜索文件（分页）
     */
    public Map<String, Object> searchInLibrary(Long libraryId, String keyword, String userId, int pageNo, int pageSize) {
        int offset = (pageNo - 1) * pageSize;
        List<Map<String, Object>> list = fileManagerRepository.searchFilesInLibrary(libraryId, keyword, userId, offset, pageSize);
        Integer total = fileManagerRepository.searchFilesInLibraryCount(libraryId, keyword, userId);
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
        List<Map<String, Object>> items = fileManagerRepository.selectFileTree(parentId, userId);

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
        List<Map<String, Object>> list = fileManagerRepository.searchAllFiles(keyword, fileType, userId, offset, pageSize);
        Integer total = fileManagerRepository.searchAllFilesCount(keyword, fileType, userId);
        return Map.of("list", list, "total", total, "pageNo", pageNo, "pageSize", pageSize);
    }

    /**
     * 为文件列表添加文件存在状态
     * 只对文件类型检查物理文件是否存在，文件夹跳过检查
     */
    private List<Map<String, Object>> addFileExistsStatus(List<Map<String, Object>> files) {
        if (files == null || files.isEmpty()) {
            return files;
        }

        for (Map<String, Object> file : files) {
            String fileType = (String) file.get("file_type");
            // 只对文件类型进行检查，文件夹跳过
            if (fileType != null && !fileType.equals("dir") && !fileType.equals("folder")) {
                String filePath = (String) file.get("file_path");
                String fileHref = (String) file.get("file_href");
                // 检查物理文件是否存在
                boolean fileExists = false;
                if (filePath != null && !filePath.isEmpty()) {
                    fileExists = new File(filePath).exists();
                } else if (fileHref != null && !fileHref.isEmpty()) {
                    // 如果filePath为空，尝试使用fileHref
                    fileExists = new File(fileHref).exists();
                }

                file.put("fileExists", fileExists);
                log.debug("文件存在检查: id={}, fileName={}, fileType={}, filePath={}, fileHref={}, exists={}",
                    file.get("id"), file.get("file_name"), fileType, filePath, fileHref, fileExists);
            } else {
                // 文件夹默认存在
                file.put("fileExists", true);
            }
        }

        return files;
    }
    
    /**
     * 为文件列表添加文件存在状态（带过滤功能）
     * ✅ 20260909-添加过滤功能：可以过滤掉物理文件不存在的记录
     * 
     * @param files 文件列表
     * @param filterMissing 是否过滤掉物理文件不存在的记录
     * @return 处理后的文件列表
     */
    private List<Map<String, Object>> addFileExistsStatusWithFilter(List<Map<String, Object>> files, boolean filterMissing) {
        if (files == null || files.isEmpty()) {
            return files;
        }

        List<Map<String, Object>> result = new java.util.ArrayList<>();

        for (Map<String, Object> file : files) {
            String fileType = (String) file.get("file_type");
            // 只对文件类型进行检查，文件夹跳过检查
            if (fileType != null && !fileType.equals("dir") && !fileType.equals("folder")) {
                String filePath = (String) file.get("file_path");
                String fileHref = (String) file.get("file_href");
                // 检查物理文件是否存在
                boolean fileExists = false;
                if (filePath != null && !filePath.isEmpty()) {
                    fileExists = new File(filePath).exists();
                } else if (fileHref != null && !fileHref.isEmpty()) {
                    // 如果filePath为空，尝试使用fileHref
                    fileExists = new File(fileHref).exists();
                }

                file.put("fileExists", fileExists);
                
                // 如果启用过滤且文件不存在，则跳过该记录
                if (filterMissing && !fileExists) {
                    log.warn("过滤物理文件不存在的记录: id={}, fileName={}, filePath={}, fileHref={}",
                        file.get("id"), file.get("file_name"), filePath, fileHref);
                    continue;
                }
                
                log.debug("文件存在检查: id={}, fileName={}, fileType={}, filePath={}, fileHref={}, exists={}",
                    file.get("id"), file.get("file_name"), fileType, filePath, fileHref, fileExists);
            } else {
                // 文件夹默认存在
                file.put("fileExists", true);
            }
            
            result.add(file);
        }

        return result;
    }
}
