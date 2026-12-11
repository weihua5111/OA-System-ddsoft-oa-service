package org.flowengine.filemanager.application.filemanager.service;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileLibrary;
import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileUserRecord;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileManagerRepository;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileRecycleRepository;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileShareRepository;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileUserRecordRepository;
import org.flowengine.filemanager.domain.model.filemanager.value.FileSearchQuery;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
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
    // 侧栏计数需要「最近使用/收藏/常用」与「分享」的真实总数
    private final FileUserRecordRepository userRecordRepository;
    private final FileShareRepository shareRepository;

    /**
     * P1-浏览计数节流窗口：同一文件在窗口内只递增一次浏览数，
     * 避免缓存未命中的高频访问（列表轮询/预览/详情）反复刷计数。
     */
    private static final long BROWSE_COUNT_THROTTLE_SECONDS = 10 * 60;

    /** 列表缩略图地址前缀，与 FeFileManagerController /thumbnail/{fileId} 端点对应 */
    private static final String THUMBNAIL_PATH_PREFIX = "/fe/file-manager/thumbnail/";

    /** 判断后缀是否为图片（与预览服务的图片类型清单保持一致） */
    private static boolean isImageSuffix(String suffix) {
        if (suffix == null) {
            return false;
        }
        return switch (suffix.toLowerCase()) {
            case "jpg", "jpeg", "png", "gif", "bmp", "webp", "svg" -> true;
            default -> false;
        };
    }

    public FeFileQueryService(FileManagerRepository fileManagerRepository,
                             FileRecycleRepository recycleRepository,
                             FeFileManagerCacheService cacheService,
                             FileUserRecordRepository userRecordRepository,
                             FileShareRepository shareRepository) {
        this.fileManagerRepository = fileManagerRepository;
        this.recycleRepository = recycleRepository;
        this.cacheService = cacheService;
        this.userRecordRepository = userRecordRepository;
        this.shareRepository = shareRepository;
    }

    /**
     * 将访问路径列表解析为可删除（非回收站）的文件ID列表。
     *
     * <p>2026-12-12 M3 解除：原 AdminFileDeleteController.delToRecycle 内的
     * 「路径→文件ID」解析块原样下沉本方法（form 9ab1b4a62 口径），
     * 语义逐字保持：一次取回全部路径对应的文件，替代逐个 selectByFileHref（原本 N 次查询）；
     * 同一路径命中多条时取第一条，与单条查询的 LIMIT 1 一致；
     * 结果按入参路径顺序，回收站（recycleFlag=1）跳过，null 记录/null href 忽略。
     * 开发时间：2026-10-05
     * 作者：chenweihua
     *
     * @param paths 文件访问路径列表
     * @return 可删除的文件ID列表（按入参路径顺序）
     */
    public List<Long> findDeletableIdsByHrefs(List<String> paths) {
        List<FileLibrary> files = fileManagerRepository.selectByFileHrefs(paths);
        Map<String, FileLibrary> fileByHref = new HashMap<>();
        if (files != null) {
            for (FileLibrary po : files) {
                if (po != null && po.getFileHref() != null) {
                    fileByHref.putIfAbsent(po.getFileHref(), po);
                }
            }
        }
        List<Long> fileIds = new ArrayList<>();
        for (String path : paths) {
            var file = fileByHref.get(path);
            if (file != null && !"1".equals(file.getRecycleFlag())) {
                fileIds.add(file.getId());
            }
        }
        return fileIds;
    }

    /**
     * 按统一文件访问路径反查最新有效记录（预览/下载用）。
     * 未命中返回 null，与 Mapper 空值语义一致，调用方判空口径不变。
     */
    public FileLibrary findLatestByFileHref(String fileHref) {
        return fileManagerRepository.selectLatestByFileHref(fileHref).orElse(null);
    }

    /**
     * 按物理路径反查文件中心最新记录（Office 下载归属校验用）。
     * 未命中返回 null，与 Mapper 空值语义一致，调用方判空口径不变。
     */
    public FileLibrary findLatestByFilePath(String filePath) {
        return fileManagerRepository.selectLatestByFilePath(filePath).orElse(null);
    }

    /**
     * 侧栏各入口的数量（格式「全部文件(43)」）。
     *
     * <p>一次性返回 7 个计数而不是让前端逐项调用：侧栏在首屏就要渲染完，
     * 7 个请求会明显拖慢首屏且容易闪烁；这些 count 都是带索引的轻量 COUNT，
     * 合并成一个接口的代价远低于 7 次网络往返。</p>
     *
     * <p>口径说明：<br>
     * · all    —— 本人可见的全部文件（跨目录，不含回收站），与根目录列表权限条件一致；<br>
     * · recent —— 累计操作次数达到 {@link FileUserRecord#RECENT_MIN_ACCESS} 的文件数，
     *               与列表接口同口径，不能直接用 type=1 的总记录数（那含未达阈值的流水）；<br>
     * · recycle —— 回收站记录数。</p>
     *
     * <p>：recent/favorite/common 三个计数与列表严格同口径 ——
     * 底层 SQL 都带上了「软删除 + 物理缺失(file_exists=0) + 孤儿记录」过滤，
     * 因此不会出现「侧栏写着 5、点进去列表空白」。物理缺失靠列表回写 file_exists 自愈，
     * 见 {@code FeFileUserRecordService.filterMissingFiles}。</p>
     *
     * @param userId 当前登录用户ID
     * @return 各入口计数（key 与前端侧栏 key 一致）
     */
    public Map<String, Object> findSidebarCounts(String userId) {
        if (userId == null || userId.isEmpty()) {
            return Map.of();
        }
        Integer all = fileManagerRepository.countVisibleFiles(userId);
        Integer recycle = recycleRepository.selectRecycleCount(userId);

        Map<String, Object> counts = new HashMap<>();
        counts.put("all", all == null ? 0 : all);
        counts.put("recent", userRecordRepository.countRecentWithMinAccess(userId, FileUserRecord.RECENT_MIN_ACCESS));
        counts.put("favorite", userRecordRepository.countByUserIdAndType(userId, FileUserRecord.TYPE_FAVORITE));
        counts.put("common", userRecordRepository.countByUserIdAndType(userId, FileUserRecord.TYPE_COMMON));
        counts.put("share-my", shareRepository.countMyShare(userId));
        counts.put("share-to-me", shareRepository.countToMeShare(userId));
        counts.put("recycle", recycle == null ? 0 : recycle);
        return counts;
    }

    /**
     * 数据库标记不存在的不显示，无标记的检测物理文件
     * 修复分页bug：total应该为数据库总记录数，而非当前页记录数
     * P3-25 全文检索：fileName 检索词已下沉到 SQL，按
     *   文件名/标签/描述三字段匹配（pg_trgm 索引加速），并按命中字段相关度排序；
     *   本方法签名与返回结构不变，调用方零改动。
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
        
        // 使用统一的文件存在性检查和过滤逻辑
        List<Map<String, Object>> filteredList = addFileExistsStatusWithFilter(list, true);
        
        return Map.of("list", filteredList, "total", total, "pageNo", pageNo, "pageSize", pageSize);
    }

    /**
     * 过滤物理文件不存在的记录
     */
    public List<Map<String, Object>> findRootFiles(String userId, String recycleFlag) {
        log.info("查询根目录文件: userId={}, recycleFlag={}", userId, recycleFlag);
        List<Map<String, Object>> files = fileManagerRepository.selectRootFiles(userId, recycleFlag);
        log.info("查询到根目录文件数量: {}", files.size());
        
        // 添加文件存在状态并过滤掉不存在的文件
        List<Map<String, Object>> filteredFiles = addFileExistsStatusWithFilter(files, true);
        log.info("过滤后文件数量: {}", filteredFiles.size());
        
        return filteredFiles;
    }

    /**
     * P1 分页下沉 SQL——查询根目录文件（分页版）
     *   去掉「全量查询 + 逐文件磁盘 stat + 内存分页」，改为 SQL 侧 count + LIMIT/OFFSET 分页，
     *   物理缺失过滤按 findFileList 同口径在页级执行（total 取 SQL count，口径与全库一致）；
     *   权限语义（创建者/公开/授权）与 ORDER BY 与 selectRootFiles 完全一致，顺序稳定。
     */
    public Map<String, Object> findRootFiles(String userId, String recycleFlag,
                                             int pageNo, int pageSize) {
        int offset = (pageNo - 1) * pageSize;
        Integer total = fileManagerRepository.selectRootFilesCount(userId, recycleFlag);
        List<Map<String, Object>> list = fileManagerRepository.selectRootFilesPage(
                userId, recycleFlag, offset, pageSize);
        List<Map<String, Object>> filteredList = addFileExistsStatusWithFilter(list, true);
        log.info("查询根目录文件(分页): userId={}, recycleFlag={}, pageNo={}, pageSize={}, total={}, pageSize实际={}",
                userId, recycleFlag, pageNo, pageSize, total, filteredList.size());
        return Map.of("list", filteredList, "total", total, "pageNo", pageNo, "pageSize", pageSize);
    }

    /**
     * 过滤物理文件不存在的记录
     */
    public List<Map<String, Object>> findChildFiles(Long parentId, String userId, String recycleFlag) {
        log.info("查询子目录文件: parentId={}, userId={}, recycleFlag={}", parentId, userId, recycleFlag);
        List<Map<String, Object>> files = fileManagerRepository.selectChildFiles(parentId, userId, recycleFlag);
        log.info("查询到子目录文件数量: {}", files.size());
        
        // 添加文件存在状态并过滤掉不存在的文件
        List<Map<String, Object>> filteredFiles = addFileExistsStatusWithFilter(files, true);
        log.info("过滤后文件数量: {}", filteredFiles.size());
        
        return filteredFiles;
    }

    /**
     * P1 分页下沉 SQL——查询子目录文件（分页版）
     *   与 findRootFiles 同口径：SQL count + LIMIT/OFFSET 分页，页级物理缺失过滤，
     *   权限语义与 ORDER BY 与 selectChildFiles 完全一致，顺序稳定。
     */
    public Map<String, Object> findChildFiles(Long parentId, String userId, String recycleFlag,
                                              int pageNo, int pageSize) {
        int offset = (pageNo - 1) * pageSize;
        Integer total = fileManagerRepository.selectChildFilesCount(parentId, userId, recycleFlag);
        List<Map<String, Object>> list = fileManagerRepository.selectChildFilesPage(
                parentId, userId, recycleFlag, offset, pageSize);
        List<Map<String, Object>> filteredList = addFileExistsStatusWithFilter(list, true);
        log.info("查询子目录文件(分页): parentId={}, userId={}, recycleFlag={}, pageNo={}, pageSize={}, total={}, pageSize实际={}",
                parentId, userId, recycleFlag, pageNo, pageSize, total, filteredList.size());
        return Map.of("list", filteredList, "total", total, "pageNo", pageNo, "pageSize", pageSize);
    }

    /**
     * 性能优化——一次取文件夹下所有层级的文档（帮文库深度查询）。
     *
     * <p>原实现是前端逐文件夹 BFS 调 /children：每个文件夹一次请求、层间串行，
     * 且每次请求后端都要对页内每个文件做磁盘 stat，冷加载首页 = 几十个请求 × 每请求上百次 stat。
     * 改为单条递归 SQL 取全部子孙文档后，每个文件夹只需一次请求，
     * 物理存在性检测也只对最终结果做一次（≤ limit 次 stat）。</p>
     *
     * <p>limit 在 1~500 之间兜底：防止异常参数把内存和磁盘检测打爆；
     * 物理缺失过滤复用列表接口同口径的 {@code addFileExistsStatusWithFilter}（含缺失自愈回写）。</p>
     */
    public List<Map<String, Object>> findDescendantFiles(Long parentId, String userId, int limit) {
        int safeLimit = Math.min(Math.max(limit, 1), 500);
        List<Map<String, Object>> list = fileManagerRepository.selectDescendantFiles(parentId, userId, safeLimit);
        return addFileExistsStatusWithFilter(list, true);
    }

    /**
     * 群文件列表（分页）。
     * <p>与普通文件列表不同，这里不做单个文件的权限过滤——群文件的可访问性由 IM 侧
     * 「当前用户是否群成员」统一校验，否则新入群成员看不到历史文件、退群成员仍能访问。
     * 物理文件缺失的记录仍按统一口径过滤。
     */
    public Map<String, Object> findGroupFolderFiles(Long parentId, String keyword, int pageNo, int pageSize) {
        int offset = (pageNo - 1) * pageSize;
        Integer total = fileManagerRepository.selectGroupFolderFilesCount(parentId, keyword);
        List<Map<String, Object>> list = fileManagerRepository.selectGroupFolderFiles(
                parentId, keyword, offset, pageSize);
        List<Map<String, Object>> filteredList = addFileExistsStatusWithFilter(list, true);
        return Map.of("list", filteredList, "total", total, "pageNo", pageNo, "pageSize", pageSize);
    }

    /**
     * 查询目录下已有文件的访问地址，供历史群文件回填去重。
     */
    public List<String> listFileHrefs(Long parentId) {
        return fileManagerRepository.selectHrefsByParent(parentId);
    }

    /**
     * 增加缓存：先从缓存获取，缓存未命中再查询数据库
     * 修复缓存数据完整性：缓存应该包含完整的文件信息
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
            
            // 浏览计数节流——同窗口内只真实递增一次，
            // 减少缓存未命中路径的写放大（未命中本身已是高频路径，不能再每次写库）
            if (cacheService.tryAcquireBrowseCountSlot(fileId, BROWSE_COUNT_THROTTLE_SECONDS)) {
                fileManagerRepository.incrementBrowseCount(fileId);
            } else {
                log.debug("浏览计数节流跳过: fileId={}", fileId);
            }
            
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
     */
    public List<Map<String, Object>> findAllFolders(String userId) {
        return fileManagerRepository.selectAllFolders(userId);
    }

    /**
     * 侧栏「全部文件」目录树里的文件节点。
     *
     * <p>与 findAllFolders 成对使用：目录树既要子目录也要文件，
     * 前端拿同一口径的两份扁平列表在本地构树，展开任意层级都不再发请求。
     * 只取 id / fileName / fileParentId / fileType 四个字段，
     * 且不做物理文件存在性检查 —— 那是分页列表的需求，全量逐条 stat 会拖慢侧栏。</p>
     */
    public List<Map<String, Object>> findAllTreeFiles(String userId) {
        return fileManagerRepository.selectAllTreeFiles(userId);
    }

    /**
     * 返回结构使用 "list" 字段（与j系统一致）
     */
    public Map<String, Object> findRecycleList(String userId, int pageNo, int pageSize) {
        int offset = (pageNo - 1) * pageSize;
        List<Map<String, Object>> list = recycleRepository.selectRecycleList(userId, offset, pageSize);
        Integer total = recycleRepository.selectRecycleCount(userId);
        return Map.of("list", list, "total", total, "pageNo", pageNo, "pageSize", pageSize);
    }

    /**
     * 过滤物理文件不存在的记录
     */
    public Map<String, Object> findRecentFiles(String userId, int pageNo, int pageSize) {
        int offset = (pageNo - 1) * pageSize;
        List<Map<String, Object>> list = fileManagerRepository.selectRecentFiles(userId, offset, pageSize);
        Integer total = fileManagerRepository.selectRecentFilesCount(userId);
        List<Map<String, Object>> filteredList = addFileExistsStatusWithFilter(list, true);
        return Map.of("list", filteredList, "total", total, "pageNo", pageNo, "pageSize", pageSize);
    }

    /**
     * 过滤物理文件不存在的记录
     */
    public Map<String, Object> findFavoriteFiles(String userId, int pageNo, int pageSize) {
        int offset = (pageNo - 1) * pageSize;
        List<Map<String, Object>> list = fileManagerRepository.selectFavoriteFiles(userId, offset, pageSize);
        Integer total = fileManagerRepository.selectFavoriteFilesCount(userId);
        List<Map<String, Object>> filteredList = addFileExistsStatusWithFilter(list, true);
        return Map.of("list", filteredList, "total", total, "pageNo", pageNo, "pageSize", pageSize);
    }

    /**
     */
    public void recordRecentAccess(String userId, Long fileId) {
        fileManagerRepository.insertRecentAccess(userId, fileId);
    }

    /**
     */
    public List<Map<String, Object>> findChildFolders(Long parentId, String userId) {
        return fileManagerRepository.selectChildFolders(parentId, userId);
    }

    /**
     */
    public List<Map<String, Object>> searchFilesInLibrary(Long libraryId, String fileName, String userId) {
        return fileManagerRepository.selectFilesInLibraryByName(libraryId, fileName, userId);
    }

    /**
     */
    public Map<String, Object> searchInLibrary(Long libraryId, String keyword, String userId, int pageNo, int pageSize) {
        int offset = (pageNo - 1) * pageSize;
        List<Map<String, Object>> list = fileManagerRepository.searchFilesInLibrary(libraryId, keyword, userId, offset, pageSize);
        Integer total = fileManagerRepository.searchFilesInLibraryCount(libraryId, keyword, userId);
        return Map.of("list", list, "total", total, "pageNo", pageNo, "pageSize", pageSize);
    }

    /**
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
     */
    public List<Map<String, Object>> getRootTree(String userId) {
        return getFileTree(null, userId, true);
    }

    // ==================== 20260603 全局文件搜索 ====================

    /**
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
        // P1-10 旧签名保留并委托新查询对象口径，既有调用方行为不变
        FileSearchQuery query = new FileSearchQuery();
        query.setKeyword(keyword);
        query.setFileType(fileType);
        return searchAllFiles(query, userId, pageNo, pageSize);
    }

    /**
     * 10 高级筛选全局搜索（类型/时间区间/大小区间 + 服务端排序）。
     * userId 由服务端注入而非取自 query，防止前端伪造他人身份绕过 ACL。
     *
     * @param query    筛选条件（keyword/fileType/createTimeStart/createTimeEnd/sizeMin/sizeMax/sortField/sortOrder）
     * @param userId   当前用户ID
     * @param pageNo   页码
     * @param pageSize 每页条数
     * @return 分页结果
     */
    public Map<String, Object> searchAllFiles(FileSearchQuery query, String userId, int pageNo, int pageSize) {
        normalizeSearchQuery(query);
        query.setUserId(userId);
        query.setOffset((pageNo - 1) * pageSize);
        query.setLimit(pageSize);
        List<Map<String, Object>> list = fileManagerRepository.searchAllFiles(query);
        Integer total = fileManagerRepository.searchAllFilesCount(query);

        // 全局搜索结果同样过滤物理文件不存在的记录
        List<Map<String, Object>> filteredList = addFileExistsStatusWithFilter(list, true);
        return Map.of("list", filteredList, "total", total, "pageNo", pageNo, "pageSize", pageSize);
    }

    /**
     * 10 排序白名单归一化（XML choose 之外的第二道防线，双层兜底）；
     * 大小/时间区间下界大于上界时交换，避免用户填反导致恒为空结果集。
     */
    private void normalizeSearchQuery(FileSearchQuery query) {
        String field = query.getSortField();
        if (!"name".equals(field) && !"size".equals(field) && !"createTime".equals(field)) {
            query.setSortField("createTime");
        }
        query.setSortOrder("asc".equalsIgnoreCase(query.getSortOrder()) ? "asc" : "desc");
        if (query.getSizeMin() != null && query.getSizeMax() != null && query.getSizeMin() > query.getSizeMax()) {
            Long min = query.getSizeMin();
            query.setSizeMin(query.getSizeMax());
            query.setSizeMax(min);
        }
    }

    /**
     * 兼容读取 Map 字段，优先 camelCase（MyBatis SQL 别名），
     * 其次 snake_case，二者均无则返回 null。避免 SQL 返回 fileType/filePath/fileHref
     * 而代码读取 file_type/file_path/file_href 导致过滤失效。
     * 实现见 FileExistsUtils.fieldValue。
     */
    private static String fieldValue(Map<String, Object> file, String camelKey, String snakeKey) {
        return FileExistsUtils.fieldValue(file, camelKey, snakeKey);
    }

    /**
     * 判断文件物理路径是否存在（规则见 FileExistsUtils.physicalFileExists）。
     */
    private static boolean physicalFileExists(String filePath, String fileHref) {
        return FileExistsUtils.physicalFileExists(filePath, fileHref);
    }

    /**
     * 为文件列表添加文件存在状态
     * 数据库标记不存在的不显示，无标记的检测物理文件
     * 检测到物理文件不存在时更新数据库file_exists字段
     * 修复字段读取兼容 camelCase/snake_case，修复相对路径检测
     * 只对文件类型检查物理文件是否存在，文件夹跳过检查
     */
    private List<Map<String, Object>> addFileExistsStatus(List<Map<String, Object>> files) {
        if (files == null || files.isEmpty()) {
            return files;
        }

        for (Map<String, Object> file : files) {
            String fileType = fieldValue(file, "fileType", "file_type");
            // 只对文件类型进行检查，文件夹跳过
            if (fileType != null && !fileType.equals("dir") && !fileType.equals("folder")) {
                // 优先检查数据库的 file_exists 字段
                Object fileExistsObj = file.get("file_exists");
                
                // 如果数据库明确标记为不存在（file_exists=0），则直接标记为不存在
                if (fileExistsObj != null && "0".equals(String.valueOf(fileExistsObj))) {
                    file.put("fileExists", false);
                    log.debug("数据库标记物理文件不存在: id={}, fileName={}, file_exists={}",
                        file.get("id"), file.get("fileName"), fileExistsObj);
                    continue;
                }
                
                // 如果数据库标记为存在（file_exists=1）或未标记（null），则检测物理文件
                String filePath = fieldValue(file, "filePath", "file_path");
                String fileHref = fieldValue(file, "fileHref", "file_href");
                boolean fileExists = physicalFileExists(filePath, fileHref);

                file.put("fileExists", fileExists);
                
                // 如果物理文件不存在且数据库未标记，则更新数据库标记
                if (!fileExists && (fileExistsObj == null || !"0".equals(String.valueOf(fileExistsObj)))) {
                    try {
                        Long fileId = ((Number) file.get("id")).longValue();
                        fileManagerRepository.updateFileExists(fileId, 0, LocalDateTime.now());
                        log.info("更新数据库文件不存在标记: id={}, fileName={}", fileId, file.get("fileName"));
                    } catch (Exception e) {
                        log.error("更新数据库文件存在标记失败: id={}, fileName={}, error={}", 
                            file.get("id"), file.get("fileName"), e.getMessage());
                    }
                }
                
                log.debug("文件存在检查: id={}, fileName={}, fileType={}, db_mark={}, physical_exists={}",
                    file.get("id"), file.get("fileName"), fileType, fileExistsObj, fileExists);
            } else {
                // 文件夹默认存在
                file.put("fileExists", true);
            }
        }

        return files;
    }
    
    /**
     * 为文件列表添加文件存在状态（带过滤功能）
     * 可以过滤掉物理文件不存在的记录
     * 数据库标记不存在的不显示，无标记的检测物理文件
     * 检测到物理文件不存在时更新数据库file_exists字段
     * 修复字段读取兼容 camelCase/snake_case，修复相对路径检测
     * P1：图片文件附加 thumbHref（走缩略图端点，列表缩略展示不拉原图）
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
            String fileType = fieldValue(file, "fileType", "file_type");
            // 只对文件类型进行检查，文件夹跳过检查
            if (fileType != null && !fileType.equals("dir") && !fileType.equals("folder")) {
                // 图片文件附加缩略图地址（列表缩略图用，避免直接加载原图）
                Object fileIdObj = file.get("id");
                String fileSuffix = fieldValue(file, "fileSuffix", "file_suffix");
                if (fileIdObj != null && isImageSuffix(fileSuffix)) {
                    file.put("thumbHref", THUMBNAIL_PATH_PREFIX + fileIdObj);
                }
                // 优先检查数据库的 file_exists 字段
                Object fileExistsObj = file.get("file_exists");
                
                // 如果数据库明确标记为不存在（file_exists=0），则直接过滤
                if (fileExistsObj != null && "0".equals(String.valueOf(fileExistsObj))) {
                    log.warn("数据库标记物理文件不存在，过滤记录: id={}, fileName={}, file_exists={}",
                        file.get("id"), file.get("fileName"), fileExistsObj);
                    continue;
                }
                
                // 如果数据库标记为存在（file_exists=1）或未标记（null），则检测物理文件
                String filePath = fieldValue(file, "filePath", "file_path");
                String fileHref = fieldValue(file, "fileHref", "file_href");
                boolean fileExists = physicalFileExists(filePath, fileHref);

                file.put("fileExists", fileExists);
                
                // 如果物理文件不存在且数据库未标记，则更新数据库标记
                if (!fileExists && (fileExistsObj == null || !"0".equals(String.valueOf(fileExistsObj)))) {
                    try {
                        Long fileId = ((Number) file.get("id")).longValue();
                        fileManagerRepository.updateFileExists(fileId, 0, LocalDateTime.now());
                        log.info("更新数据库文件不存在标记: id={}, fileName={}", fileId, file.get("fileName"));
                    } catch (Exception e) {
                        log.error("更新数据库文件存在标记失败: id={}, fileName={}, error={}", 
                            file.get("id"), file.get("fileName"), e.getMessage());
                    }
                }
                
                // 如果启用过滤且物理文件不存在，则跳过该记录
                if (filterMissing && !fileExists) {
                    log.warn("物理文件不存在，过滤记录: id={}, fileName={}, filePath={}, fileHref={}",
                        file.get("id"), file.get("fileName"), filePath, fileHref);
                    continue;
                }
                
                log.debug("文件存在检查: id={}, fileName={}, fileType={}, db_mark={}, physical_exists={}",
                    file.get("id"), file.get("fileName"), fileType, fileExistsObj, fileExists);
            } else {
                // 文件夹默认存在
                file.put("fileExists", true);
            }
            
            result.add(file);
        }

        return result;
    }
}
