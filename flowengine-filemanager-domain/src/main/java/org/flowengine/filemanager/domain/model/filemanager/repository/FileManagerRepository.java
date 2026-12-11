package org.flowengine.filemanager.domain.model.filemanager.repository;

import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileLibrary;
import org.flowengine.filemanager.domain.model.filemanager.value.FileSearchQuery;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 文件管理仓储接口
 *
 * 开发时间：2026-09-07
 * 作者：chenweihua
 * 职责：文件管理的持久化操作，不包含业务逻辑
 */
public interface FileManagerRepository {

    /**
     * 根据ID查询文件
     * @param id 文件ID
     * @return 文件库实体，不存在时返回空
     */
    Optional<FileLibrary> findById(Long id);

    /** 20261129 P1：批量按 ID 查询，避免列表场景逐条查库。 */
    List<FileLibrary> findByIds(List<Long> ids);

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
     * 查询文库列表
     * @param userId 用户ID
     * @return 文库列表
     */
    List<Map<String, Object>> selectLibraryList(String userId);

    /**
     * 查询栏目列表
     * @param libraryId 库ID
     * @param userId 用户ID
     * @return 栏目列表
     */
    List<Map<String, Object>> selectColumnList(Long libraryId, String userId);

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

    /**
     * 查询文件列表总数
     * @param fileName 文件名
     * @param fileType 文件类型
     * @param recycleFlag 回收站标志
     * @param createBy 创建者
     * @param libraryId 库ID
     * @param fileParentId 父目录ID
     * @return 总数
     */
    Integer selectFileListCount(String fileName, String fileType, String recycleFlag,
                                 String createBy, Long libraryId, Long fileParentId);

    /**
     * 按 MD5 查询文件（秒传去重，限定创建者）
     * @param fileMd5 文件 MD5
     * @param createBy 创建者 ID
     * @return 匹配的文件列表（最多 1 条）
     */
    List<Map<String, Object>> selectFileByMd5(String fileMd5, String createBy);

    /**
     * 查询根目录文件
     * @param userId 用户ID
     * @param recycleFlag 回收站标志
     * @return 文件列表
     */
    List<Map<String, Object>> selectRootFiles(String userId, String recycleFlag);

    /**
     * 分页查询根目录文件（P1-列表分页下沉 SQL）
     * @param userId 用户ID
     * @param recycleFlag 回收站标志
     * @param offset 偏移量
     * @param limit 每页条数
     * @return 当前页文件列表（顺序与 selectRootFiles 一致）
     */
    List<Map<String, Object>> selectRootFilesPage(String userId, String recycleFlag, int offset, int limit);

    /**
     * 查询根目录文件总数（P1-列表分页下沉 SQL，与 selectRootFilesPage 同 WHERE）
     * @param userId 用户ID
     * @param recycleFlag 回收站标志
     * @return 总数
     */
    Integer selectRootFilesCount(String userId, String recycleFlag);

    /**
     * 统计本人可见的全部文件数（跨目录，不含回收站），供侧栏「全部文件」计数。
     * @param userId 用户ID
     * @return 文件总数
     */
    Integer countVisibleFiles(String userId);

    /**
     * 查询子目录文件
     * @param parentId 父目录ID
     * @param userId 用户ID
     * @param recycleFlag 回收站标志
     * @return 文件列表
     */
    List<Map<String, Object>> selectChildFiles(Long parentId, String userId, String recycleFlag);

    /**
     * 分页查询子目录文件（P1-列表分页下沉 SQL）
     * @param parentId 父目录ID
     * @param userId 用户ID
     * @param recycleFlag 回收站标志
     * @param offset 偏移量
     * @param limit 每页条数
     * @return 当前页文件列表（顺序与 selectChildFiles 一致）
     */
    List<Map<String, Object>> selectChildFilesPage(Long parentId, String userId, String recycleFlag, int offset, int limit);

    /**
     * 查询子目录文件总数（P1-列表分页下沉 SQL，与 selectChildFilesPage 同 WHERE）
     * @param parentId 父目录ID
     * @param userId 用户ID
     * @param recycleFlag 回收站标志
     * @return 总数
     */
    Integer selectChildFilesCount(Long parentId, String userId, String recycleFlag);

    /**
     * 性能优化——递归查询文件夹下所有层级的文档（不含文件夹）。
     * 单条递归 SQL 替代前端逐文件夹 BFS 的请求瀑布，权限口径与 selectChildFilesPage 一致。
     * @param parentId 起始文件夹ID
     * @param userId 用户ID
     * @param limit 最多返回条数
     * @return 子孙文档列表（层级浅→深，同层创建时间倒序）
     */
    List<Map<String, Object>> selectDescendantFiles(Long parentId, String userId, int limit);

    /**
     * 群文件列表（不做单文件权限过滤，权限由 IM 群成员校验控制）。
     * @param parentId 群文件夹目录ID
     * @param keyword  文件名关键字（可空）
     * @param offset   偏移量
     * @param limit    每页条数
     * @return 当前页文件
     */
    List<Map<String, Object>> selectGroupFolderFiles(Long parentId, String keyword, int offset, int limit);

    /**
     * 群文件总数（与 selectGroupFolderFiles 同 WHERE）。
     */
    Integer selectGroupFolderFilesCount(Long parentId, String keyword);

    /**
     * 目录下已有文件的访问地址，供历史群文件回填去重。
     */
    List<String> selectHrefsByParent(Long parentId);

    /**
     * 查询所有文件夹
     * @param userId 用户ID
     * @return 文件夹列表
     */
    List<Map<String, Object>> selectAllFolders(String userId);

    /**
     * 查询侧栏目录树用的可见文件扁平列表。
     * 只返回树渲染需要的最小字段，不做物理文件存在性检查。
     * @param userId 用户ID
     * @return 文件节点列表
     */
    List<Map<String, Object>> selectAllTreeFiles(String userId);

    /**
     * 查询最近访问文件
     * @param userId 用户ID
     * @param offset 偏移量
     * @param limit 限制数量
     * @return 文件列表
     */
    List<Map<String, Object>> selectRecentFiles(String userId, int offset, int limit);

    /**
     * 查询最近访问文件总数
     * @param userId 用户ID
     * @return 总数
     */
    Integer selectRecentFilesCount(String userId);

    /**
     * 查询收藏文件
     * @param userId 用户ID
     * @param offset 偏移量
     * @param limit 限制数量
     * @return 文件列表
     */
    List<Map<String, Object>> selectFavoriteFiles(String userId, int offset, int limit);

    /**
     * 查询收藏文件总数
     * @param userId 用户ID
     * @return 总数
     */
    Integer selectFavoriteFilesCount(String userId);

    /**
     * 记录最近访问
     * @param userId 用户ID
     * @param fileId 文件ID
     */
    void insertRecentAccess(String userId, Long fileId);

    /**
     * 查询子文件夹列表
     * @param parentId 父目录ID
     * @param userId 用户ID
     * @return 文件夹列表
     */
    List<Map<String, Object>> selectChildFolders(Long parentId, String userId);

    /**
     * 在文库中搜索文件
     * @param libraryId 库ID
     * @param fileName 文件名
     * @param userId 用户ID
     * @return 文件列表
     */
    List<Map<String, Object>> selectFilesInLibraryByName(Long libraryId, String fileName, String userId);

    /**
     * 在文库中搜索文件（分页）
     * @param libraryId 库ID
     * @param keyword 关键字
     * @param userId 用户ID
     * @param offset 偏移量
     * @param limit 限制数量
     * @return 文件列表
     */
    List<Map<String, Object>> searchFilesInLibrary(Long libraryId, String keyword, String userId, int offset, int limit);

    /**
     * 在文库中搜索文件总数
     * @param libraryId 库ID
     * @param keyword 关键字
     * @param userId 用户ID
     * @return 总数
     */
    Integer searchFilesInLibraryCount(Long libraryId, String keyword, String userId);

    /**
     * 获取树形目录
     * @param parentId 父目录ID
     * @param userId 用户ID
     * @return 文件树
     */
    List<Map<String, Object>> selectFileTree(Long parentId, String userId);

    /**
     * 全局搜索文件
     * @param keyword 关键字
     * @param fileType 文件类型
     * @param userId 用户ID
     * @param offset 偏移量
     * @param limit 限制数量
     * @return 文件列表
     * @deprecated ：P1-10 高级筛选改用查询对象重载；保留旧签名委托新方法，避免破坏既有调用方
     */
    @Deprecated
    default List<Map<String, Object>> searchAllFiles(String keyword, String fileType, String userId, int offset, int limit) {
        FileSearchQuery query = new FileSearchQuery();
        query.setKeyword(keyword);
        query.setFileType(fileType);
        query.setUserId(userId);
        query.setOffset(offset);
        query.setLimit(limit);
        return searchAllFiles(query);
    }

    /**
     * 10 全局搜索（高级筛选：类型/时间区间/大小区间 + 服务端排序）
     * @param query 查询条件（含 ACL 用 userId、分页 offset/limit）
     * @return 文件列表
     */
    List<Map<String, Object>> searchAllFiles(FileSearchQuery query);

    /**
     * 全局搜索文件总数
     * @param keyword 关键字
     * @param fileType 文件类型
     * @param userId 用户ID
     * @return 总数
     * @deprecated ：P1-10 高级筛选改用查询对象重载；保留旧签名委托新方法
     */
    @Deprecated
    default Integer searchAllFilesCount(String keyword, String fileType, String userId) {
        FileSearchQuery query = new FileSearchQuery();
        query.setKeyword(keyword);
        query.setFileType(fileType);
        query.setUserId(userId);
        return searchAllFilesCount(query);
    }

    /**
     * 10 全局搜索总数（与 searchAllFiles(query) 使用同一套筛选条件，保证分页 total 一致）
     * @param query 查询条件
     * @return 总数
     */
    Integer searchAllFilesCount(FileSearchQuery query);

    /**
     * 增加浏览次数
     * @param fileId 文件ID
     */
    void incrementBrowseCount(Long fileId);

    /**
     * 获取文件浏览次数
     * @param fileId 文件ID
     * @return 浏览次数
     */
    Integer getBrowseCount(Long fileId);

    /**
     * 重置文件浏览次数
     * @param fileId 文件ID
     * @return 影响行数
     */
    int resetBrowseCount(Long fileId);

    /**
     * 获取热门文件列表（按浏览次数排序）
     * @param pageNo 页码
     * @param pageSize 每页大小
     * @return 热门文件列表
     */
    List<Map<String, Object>> getHotFiles(int pageNo, int pageSize);

    /**
     * 批量更新回收标识
     * @param ids 文件ID列表
     * @param recycleFlag 回收站标志
     * @return 影响行数
     */
    int batchUpdateRecycleFlag(List<Long> ids, String recycleFlag);

    /**
     * 更新文件置顶状态
     * @param fileId 文件ID
     * @param isTop 是否置顶 (0=取消置顶, 1=置顶)
     * @param userId 操作者ID
     * @return 影响行数
     */
    int updateFileTop(Long fileId, String isTop, String userId);

    /**
     * 聚合当前用户文件上的标签及计数（标签为 tags 逗号串，无独立标签表）
     * @param userId 用户ID
     * @return [{tag, cnt}...]，按文件数降序
     */
    List<Map<String, Object>> selectTagsWithCount(String userId);

    /**
     * 定向更新文件标签列（单列更新，避免整行覆盖并发改 other 字段）
     * @param fileId 文件ID
     * @param tags 逗号分隔标签串
     * @param userId 操作者ID
     * @return 影响行数
     */
    int updateTags(Long fileId, String tags, String userId);

    /**
     * 覆盖保存后定向更新内容列（路径/大小/md5/版本号），不整行覆盖
     * @return 影响行数
     */
    int updateContent(Long fileId, String fileHref, String filePath, Long fileSize,
                      String fileMd5, Integer versionNum, String userId);

    /**
     * 增加下载次数
     * @param fileId 文件ID
     * @return 影响行数
     */
    int incrementDownloadCount(Long fileId);

    /**
     * 更新版本号
     * @param fileId 文件ID
     * @param versionNum 新版本号
     * @param userId 操作者ID
     * @return 影响行数
     */
    int updateVersionNum(Long fileId, Integer versionNum, String userId);

    /**
     * 根据文件路径查询
     * @param fileHref 文件路径
     * @return 文件库实体
     */
    Optional<FileLibrary> selectByFileHref(String fileHref);

    /**
     * 批量按访问路径查询（回收站删除按路径定位文件）。
     * 过滤条件与 selectByFileHref 完全一致；同一 href 有多条时由调用方取其中一条，
     * 与单条查询的 LIMIT 1 语义相同。
     * @param fileHrefs 文件访问路径列表
     * @return 文件库实体列表（顺序与查询结果一致，调用方依赖 null 元素空值语义）
     */
    List<FileLibrary> selectByFileHrefs(List<String> fileHrefs);

    /**
     * 按统一文件访问路径查询最新有效记录（id 倒序取首条），供图片在线预览/下载反查。
     * @param fileHref 文件访问路径
     * @return 文件库实体，不存在时返回空
     */
    Optional<FileLibrary> selectLatestByFileHref(String fileHref);

    /**
     * 按物理路径反查文件中心最新记录（id 倒序取首条），用于 Office 下载的归属校验。
     * @param filePath 文件物理路径
     * @return 文件库实体，不存在时返回空
     */
    Optional<FileLibrary> selectLatestByFilePath(String filePath);

    /**
     * 按物理路径或 href 解析文件ID。
     *
     * @param path 文件路径
     * @return 文件ID，未命中返回 null
     */
    Long findIdByPathOrHref(String path);

    /**
     * 批量删除文件
     * @param ids 文件ID列表
     * @return 影响行数
     */
    int batchDeleteByIds(List<Long> ids);

    /**
     * 查询所有文件（用于定时任务全量检查）
     * @return 所有文件列表
     */
    List<Map<String, Object>> selectAllFiles();

    /**
     * 更新文件存在状态
     * @param fileId 文件ID
     * @param fileExists 文件是否存在 (1=存在, 0=不存在)
     * @param checkTime 检查时间
     * @return 影响行数
     */
    int updateFileExists(Long fileId, int fileExists, LocalDateTime checkTime);

    /**
     * 批量更新文件存在状态
     * @param updates 更新数据列表
     * @return 影响行数
     */
    int batchUpdateFileExists(List<Map<String, Object>> updates);

    /**
     * 分批查询文件
     * @param offset 偏移量
     * @param batchSize 批次大小
     * @return 文件列表
     */
    List<Map<String, Object>> selectFilesBatch(int offset, int batchSize);

    /**
     * 仅更新排序相关字段
     * 开发时间：2026-09-11
     * 作者：chenweihua
     */
    int updateSortOrder(Long fileId, Integer sortOrder, String updateBy, LocalDateTime updateTime);

    /**
     * 01/P0-07 递归取子树全部节点ID（含根）
     * @param rootId 子树根节点ID
     * @return 子树节点ID列表
     */
    List<Long> selectDescendantIds(Long rootId);

    /**
     * 07 递归取子树节点最小落位字段（含根）
     * @param rootId 子树根节点ID
     * @return [{id, fileParentId, fileName, fileType}...]
     */
    List<Map<String, Object>> selectTreeNodesByRoot(Long rootId);

    /**
     * 01 批量取物理路径（到期清理联动删磁盘文件）
     * @param ids 文件ID列表
     * @return [{id, filePath, fileHref, fileType}...]
     */
    List<Map<String, Object>> selectPhysicalPathsByIds(List<Long> ids);

    /**
     * 07 定向更新落位派生列（层级/父路径）
     * @return 影响行数
     */
    int updatePlacement(Long fileId, Integer fileFloor, String fileParentPath, String updateBy, LocalDateTime updateTime);

    /**
     * 03 用户已用容量（不含回收站/已删除/文件夹）
     * @param createBy 创建者ID
     * @return 已用字节数
     */
    Long sumFileSizeByCreateBy(String createBy);

    /**
     * 12 存储总览（文件数/总大小/文件夹数/用户数）
     */
    java.util.Map<String, Object> selectStorageOverview();

    /**
     * 12 按用户容量排行（前 N）
     */
    java.util.List<java.util.Map<String, Object>> selectCapacityByUser(int limit);
}