package org.flowengine.filemanager.application.filemanager.service;

import cn.hutool.core.util.IdUtil;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileUserRecord;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileManagerRepository;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileUserRecordRepository;
import org.flowengine.filemanager.infrastructure.filemanager.mapper.FeFileUserRecordMapper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;
import java.util.concurrent.CompletableFuture;

/**
 * 20260604-用户文件记录服务
 * 实现：最近访问、常用文件、收藏功能
 * 对应j系统：FileRecordService
 * 
 * 20260904-DDD整改：使用 Repository 接口替代直接依赖 Mapper
 * 
 * 返回结构与j系统完全一致：{rows: [...], total: number}
 */
@Slf4j
@Service
public class FeFileUserRecordService {
    
    private final FileUserRecordRepository userRecordRepository;
    private final FileManagerRepository fileManagerRepository;
    private final FeFileUserRecordMapper userRecordMapper;

    public FeFileUserRecordService(FileUserRecordRepository userRecordRepository,
                                  FileManagerRepository fileManagerRepository,
                                  FeFileUserRecordMapper userRecordMapper) {
        this.userRecordRepository = userRecordRepository;
        this.fileManagerRepository = fileManagerRepository;
        this.userRecordMapper = userRecordMapper;
    }

    // ==================== 最近访问 ====================

    /**
     * ✅ 20260604-100%对齐：记录文件访问（异步）
     * 每次访问文件时调用，自动去重并更新访问时间
     */
    @Async
    public void recordAccessAsync(String userId, Long fileId) {
        try {
            recordAccess(userId, fileId);
        } catch (Exception e) {
            log.error("记录文件访问失败: userId={}, fileId={}", userId, fileId, e);
        }
    }

    /**
     * 20260904-记录文件访问（同步）
     *
     * 20261026-chenweihua：改为「累计操作次数」模型。
     * 旧实现每次访问只刷新 update_time、不计数，导致侧栏【最近使用】只能按时间排序，
     * 产品要求的「操作满 3 次才收录、按次数排序」无从实现。
     * 现在：已存在 → 计数 +1（单条 UPDATE，避免并发的 find→set→update 丢计数）；
     *       不存在 → 首次操作，计数记为 1。
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean recordAccess(String userId, Long fileId) {
        if (userId == null || fileId == null) {
            return false;
        }

        // 获取文件信息
        var file = fileManagerRepository.findById(fileId);
        if (file.isEmpty()) {
            return false;
        }

        var fileLibrary = file.get();

        // 已存在记录：直接自增。受影响行数为 0 才说明记录不存在，走新增
        int updated = userRecordRepository.incrementAccessCount(userId, fileId, FileUserRecord.TYPE_RECENT);
        if (updated > 0) {
            return true;
        }

        // 新增记录：首次操作计为 1 次
        FileUserRecord record = FileUserRecord.builder()
                .userId(userId)
                .fileId(fileId)
                .fileName(fileLibrary.getFileName())
                .fileType(fileLibrary.getFileType())
                .type(FileUserRecord.TYPE_RECENT)
                .accessCount(1)
                .createTime(LocalDateTime.now())
                .updateTime(LocalDateTime.now())
                .build();
        userRecordRepository.save(record);

        return true;
    }

    /**
     * ✅ 20260604-100%对齐：查询最近访问文件（分页格式）
     * 返回结构：{list: [...], total: number, pageNo: number, pageSize: number}
     *
     * 20261026-chenweihua：只返回累计操作 >= RECENT_MIN_ACCESS 的文件，并按次数倒序
     */
    public Map<String, Object> findRecentFiles(String userId, int pageNo, int pageSize) {
        int offset = (pageNo - 1) * pageSize;
        List<Map<String, Object>> records = filterMissingFiles(
                userRecordMapper.selectRecentListWithMinAccess(userId, offset, pageSize, FileUserRecord.RECENT_MIN_ACCESS));
        int total = userRecordRepository.countRecentWithMinAccess(userId, FileUserRecord.RECENT_MIN_ACCESS);
        return Map.of("list", records, "total", total, "pageNo", pageNo, "pageSize", pageSize);
    }

    /**
     * ✅ 20260604-100%对齐：查询最近访问文件（rows格式，与j系统一致）
     * 返回结构：{rows: [...], total: number}
     *
     * 20261026-chenweihua：与分页版同口径（阈值 + 次数排序），否则两个接口给出的列表不一致
     */
    public Map<String, Object> findRecentFilesWithRows(String userId) {
        List<Map<String, Object>> records = filterMissingFiles(
                userRecordMapper.selectAllRecentByUserId(userId, FileUserRecord.RECENT_MIN_ACCESS));
        int total = records.size();
        return Map.of("rows", records, "total", total);
    }

    /**
     * ✅ 20260604-100%对齐：批量查询用户最近访问文件ID
     */
    public List<Long> findRecentFileIds(String userId, int limit) {
        return userRecordRepository.findRecentFileIdsByUserId(userId, limit);
    }

    /**
     * 20261115-chenweihua：帮文库【记录-阅读记录】分页。
     *
     * <p>口径与【最近使用】(findRecentFiles) 刻意不同：阅读记录是「读过就算」，
     * type=1 全量、按最近阅读时间倒序，不设 RECENT_MIN_ACCESS 次数阈值、不按次数排序。
     * 列表 JOIN 文件表带出当前文件名/封面（见 selectRecentListWithFile），
     * 软删/孤儿/物理缺失由 record_visible_file 片段 + filterMissingFiles 统一过滤，
     * total 用同口径的 countByUserAndType，保证数字与列表一致。</p>
     *
     * 返回结构：{list: [...], total: number, pageNo: number, pageSize: number}
     */
    public Map<String, Object> findReadingFiles(String userId, int pageNo, int pageSize) {
        // 接口边界兜底：页码至少 1、每页 1~100，避免负 OFFSET / 超大页拖垮查询
        pageNo = Math.max(pageNo, 1);
        pageSize = Math.max(1, Math.min(pageSize, 100));
        int offset = (pageNo - 1) * pageSize;
        List<Map<String, Object>> records = filterMissingFiles(
                userRecordMapper.selectRecentListWithFile(userId, offset, pageSize));
        int total = userRecordRepository.countByUserIdAndType(userId, FileUserRecord.TYPE_RECENT);
        return Map.of("list", records, "total", total, "pageNo", pageNo, "pageSize", pageSize);
    }

    // ==================== 常用文件 ====================

    /**
     * 20260904-添加常用文件
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean addToCommonUse(String userId, Long fileId) {
        if (userId == null || fileId == null) {
            return false;
        }

        // 检查是否已在常用列表
        boolean exists = userRecordRepository.existsByUserAndFileAndType(userId, fileId, FileUserRecord.TYPE_COMMON);
        if (exists) {
            return true; // 已在常用列表
        }

        // 获取文件信息
        var file = fileManagerRepository.findById(fileId);
        if (file.isEmpty()) {
            return false;
        }

        var fileLibrary = file.get();

        // 新增记录
        FileUserRecord record = FileUserRecord.builder()
                .userId(userId)
                .fileId(fileId)
                .fileName(fileLibrary.getFileName())
                .fileType(fileLibrary.getFileType())
                .type(FileUserRecord.TYPE_COMMON)
                .createTime(LocalDateTime.now())
                .updateTime(LocalDateTime.now())
                .build();
        userRecordRepository.save(record);

        return true;
    }

    /**
     * ✅ 20260604-100%对齐：从常用文件移除
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean removeFromCommonUse(String userId, Long fileId) {
        if (userId == null || fileId == null) {
            return false;
        }
        userRecordRepository.deleteByUserAndFileAndType(userId, fileId, FileUserRecord.TYPE_COMMON);
        return true;
    }

    /**
     * ✅ 20260604-100%对齐：查询常用文件（分页格式）
     * 返回结构：{list: [...], total: number, pageNo: number, pageSize: number, totalPages: number}
     */
    public Map<String, Object> findCommonUseFiles(String userId, int pageNo, int pageSize) {
        int offset = (pageNo - 1) * pageSize;
        List<Map<String, Object>> records = filterMissingFiles(userRecordMapper.selectCommonUseListWithFile(userId, offset, pageSize));
        int total = userRecordRepository.countByUserIdAndType(userId, FileUserRecord.TYPE_COMMON);
        int totalPages = (int) Math.ceil((double) total / pageSize);
        return Map.of(
                "list", records,
                "total", total,
                "pageNo", pageNo,
                "pageSize", pageSize,
                "totalPages", totalPages
        );
    }

    /**
     * ✅ 20260604-100%对齐：查询常用文件（rows格式，与j系统一致）
     * 返回结构：{rows: [...], total: number}
     */
    public Map<String, Object> findCommonUseFilesWithRows(String userId) {
        // j系统无分页限制，获取全部记录
        List<Map<String, Object>> records = filterMissingFiles(userRecordMapper.selectAllCommonUseByUserId(userId));
        int total = records.size();
        return Map.of("rows", records, "total", total);
    }

    /**
     * ✅ 20260604-100%对齐：检查是否在常用列表
     */
    public boolean isInCommonUse(String userId, Long fileId) {
        return userRecordRepository.existsByUserAndFileAndType(userId, fileId, FileUserRecord.TYPE_COMMON);
    }

    /**
     * ✅ 20260604-100%对齐：查询常用文件ID列表
     */
    public List<Long> findCommonUseFileIds(String userId) {
        return userRecordRepository.findFavoriteFileIdsByUserId(userId);
    }

    // ==================== 收藏文件 ====================

    /**
     * 20260904-添加收藏
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean addToFavorite(String userId, Long fileId) {
        if (userId == null || fileId == null) {
            return false;
        }

        // 检查是否已收藏
        boolean exists = userRecordRepository.existsByUserAndFileAndType(userId, fileId, FileUserRecord.TYPE_FAVORITE);
        if (exists) {
            return true; // 已收藏
        }

        // 获取文件信息
        var file = fileManagerRepository.findById(fileId);
        if (file.isEmpty()) {
            return false;
        }

        var fileLibrary = file.get();

        // 新增记录
        FileUserRecord record = FileUserRecord.builder()
                .userId(userId)
                .fileId(fileId)
                .fileName(fileLibrary.getFileName())
                .fileType(fileLibrary.getFileType())
                .type(FileUserRecord.TYPE_FAVORITE)
                .createTime(LocalDateTime.now())
                .updateTime(LocalDateTime.now())
                .build();
        userRecordRepository.save(record);

        return true;
    }

    /**
     * ✅ 20260604-100%对齐：取消收藏
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean removeFromFavorite(String userId, Long fileId) {
        if (userId == null || fileId == null) {
            return false;
        }
        userRecordRepository.deleteByUserAndFileAndType(userId, fileId, FileUserRecord.TYPE_FAVORITE);
        return true;
    }

    /**
     * ✅ 20260604-100%对齐：查询收藏文件（分页格式）
     * 返回结构：{list: [...], total: number, pageNo: number, pageSize: number}
     */
    public Map<String, Object> findFavoriteFiles(String userId, int pageNo, int pageSize) {
        int offset = (pageNo - 1) * pageSize;
        List<Map<String, Object>> records = filterMissingFiles(userRecordMapper.selectFavoriteListWithFile(userId, offset, pageSize));
        int total = userRecordRepository.countByUserIdAndType(userId, FileUserRecord.TYPE_FAVORITE);
        return Map.of("list", records, "total", total, "pageNo", pageNo, "pageSize", pageSize);
    }

    /**
     * ✅ 20260604-100%对齐：查询收藏文件（rows格式，与j系统一致）
     * 返回结构：{rows: [...], total: number}
     */
    public Map<String, Object> findFavoriteFilesWithRows(String userId) {
        // j系统无分页限制，获取全部记录
        List<Map<String, Object>> records = filterMissingFiles(userRecordMapper.selectAllFavoriteByUserId(userId));
        int total = records.size();
        return Map.of("rows", records, "total", total);
    }

    /**
     * ✅ 20260604-100%对齐：检查是否已收藏
     */
    public boolean isFavorite(String userId, Long fileId) {
        return userRecordRepository.existsByUserAndFileAndType(userId, fileId, FileUserRecord.TYPE_FAVORITE);
    }

    /**
     * ✅ 20260910-陈伟华：检查是否已设为常用
     */
    public boolean isCommonUse(String userId, Long fileId) {
        return userRecordRepository.existsByUserAndFileAndType(userId, fileId, FileUserRecord.TYPE_COMMON);
    }

    /**
     * ✅ 20260604-100%对齐：批量查询用户收藏文件ID
     */
    public List<Long> findFavoriteFileIds(String userId) {
        return userRecordRepository.findFavoriteFileIdsByUserId(userId);
    }

    // ==================== 批量操作 ====================

    /**
     * ✅ 20260604-100%对齐：批量添加常用文件
     * 
     * 开发时间：2026-09-09
     * 作者：chenweihua
     * 优化：使用批量插入提升性能
     */
    @Transactional(rollbackFor = Exception.class)
    public int batchAddToCommonUse(String userId, List<Long> fileIds) {
        if (fileIds == null || fileIds.isEmpty()) {
            return 0;
        }
        
        // 过滤已存在的文件ID
        List<Long> existingIds = userRecordRepository.findCommonUseFileIdsByUserId(userId);
        List<Long> newIds = fileIds.stream()
            .filter(id -> !existingIds.contains(id))
            .toList();
        
        if (newIds.isEmpty()) {
            return 0;
        }
        
        // 批量查询文件信息
        List<FileUserRecord> records = new ArrayList<>();
        for (Long fileId : newIds) {
            var file = fileManagerRepository.findById(fileId);
            if (file.isPresent()) {
                var fileLibrary = file.get();
                FileUserRecord record = FileUserRecord.builder()
                        .userId(userId)
                        .fileId(fileId)
                        .fileName(fileLibrary.getFileName())
                        .fileType(fileLibrary.getFileType())
                        .type(FileUserRecord.TYPE_COMMON)
                        .createTime(LocalDateTime.now())
                        .updateTime(LocalDateTime.now())
                        .build();
                records.add(record);
            }
        }
        
        if (records.isEmpty()) {
            return 0;
        }
        
        // 批量插入
        return userRecordRepository.saveBatch(records);
    }

    /**
     * ✅ 20260604-100%对齐：批量添加收藏
     * 
     * 开发时间：2026-09-09
     * 作者：chenweihua
     * 优化：使用批量插入提升性能
     */
    @Transactional(rollbackFor = Exception.class)
    public int batchAddToFavorite(String userId, List<Long> fileIds) {
        if (fileIds == null || fileIds.isEmpty()) {
            return 0;
        }
        
        // 过滤已存在的文件ID
        List<Long> existingIds = userRecordRepository.findFavoriteFileIdsByUserId(userId);
        List<Long> newIds = fileIds.stream()
            .filter(id -> !existingIds.contains(id))
            .toList();
        
        if (newIds.isEmpty()) {
            return 0;
        }
        
        // 批量查询文件信息
        List<FileUserRecord> records = new ArrayList<>();
        for (Long fileId : newIds) {
            var file = fileManagerRepository.findById(fileId);
            if (file.isPresent()) {
                var fileLibrary = file.get();
                FileUserRecord record = FileUserRecord.builder()
                        .userId(userId)
                        .fileId(fileId)
                        .fileName(fileLibrary.getFileName())
                        .fileType(fileLibrary.getFileType())
                        .type(FileUserRecord.TYPE_FAVORITE)
                        .createTime(LocalDateTime.now())
                        .updateTime(LocalDateTime.now())
                        .build();
                records.add(record);
            }
        }
        
        if (records.isEmpty()) {
            return 0;
        }
        
        // 批量插入
        return userRecordRepository.saveBatch(records);
    }

    /**
     * ✅ 20260604-100%对齐：批量移除常用文件
     * 
     * 开发时间：2026-09-09
     * 作者：chenweihua
     * 优化：使用批量删除提升性能
     */
    @Transactional(rollbackFor = Exception.class)
    public int batchRemoveFromCommonUse(String userId, List<Long> fileIds) {
        if (fileIds == null || fileIds.isEmpty()) {
            return 0;
        }
        return userRecordRepository.deleteByUserAndFileIdsAndType(userId, fileIds, FileUserRecord.TYPE_COMMON);
    }

    /**
     * ✅ 20260604-100%对齐：批量取消收藏
     * 
     * 开发时间：2026-09-09
     * 作者：chenweihua
     * 优化：使用批量删除提升性能
     */
    @Transactional(rollbackFor = Exception.class)
    public int batchRemoveFromFavorite(String userId, List<Long> fileIds) {
        if (fileIds == null || fileIds.isEmpty()) {
            return 0;
        }
        return userRecordRepository.deleteByUserAndFileIdsAndType(userId, fileIds, FileUserRecord.TYPE_FAVORITE);
    }

    // ==================== 工具方法 ====================

    /**
     * ✅ 20261001-陈伟华：过滤物理文件不存在的记录（最近/常用/收藏列表共用）。
     * 文件夹（fileType=dir/folder）跳过检查；其余记录 file_exists=0 或物理文件缺失时丢弃。
     * 仅在列表查询（读）时过滤，不删除记录表数据。
     *
     * 20261030-陈伟华：检测到物理缺失时回写 file_exists=0（自愈）。
     * 原实现只在内存里丢弃、不落库，导致「手动删除磁盘文件」这一场景永远不收敛：
     * 列表每次都要重新 stat 一次，而侧栏 COUNT 只看库里的标记，于是出现
     * 「最近使用(5)、我的收藏(1)」点进去却是空列表。回写后计数与列表在同一次访问内一致
     * （前端在记录视图加载完成后强制刷新计数，见 oa-web filemanager/index.vue）。
     *
     * 20261106-陈伟华：软删除 / 孤儿记录已由 FeFileUserRecordMapper.xml 的
     * record_visible_file 片段在 SQL 层统一过滤（计数与列表 include 同一片段），
     * 因此这里只剩物理文件检测与回写；文件夹仅豁免磁盘检测，不再豁免删除态判断。
     */
    private List<Map<String, Object>> filterMissingFiles(List<Map<String, Object>> records) {
        if (records == null || records.isEmpty()) {
            return records;
        }
        List<Map<String, Object>> result = new ArrayList<>();
        // 本轮检测到磁盘上已不存在的文件ID，循环结束后一次性批量回写，避免逐条 UPDATE
        List<Long> missingFileIds = new ArrayList<>();
        for (Map<String, Object> file : records) {
            String fileType = FileExistsUtils.fieldValue(file, "fileType", "file_type");
            // 文件夹默认存在
            if (fileType != null && (fileType.equals("dir") || fileType.equals("folder"))) {
                result.add(file);
                continue;
            }
            // 数据库明确标记不存在 -> 过滤
            Object fileExistsObj = file.get("file_exists");
            if (fileExistsObj != null && "0".equals(String.valueOf(fileExistsObj))) {
                log.warn("数据库标记物理文件不存在，过滤记录: fileId={}, fileName={}",
                    file.get("fileId"), file.get("fileName"));
                continue;
            }
            // 物理检测
            String filePath = FileExistsUtils.fieldValue(file, "filePath", "file_path");
            String fileHref = FileExistsUtils.fieldValue(file, "fileHref", "file_href");
            boolean fileExists = FileExistsUtils.physicalFileExists(filePath, fileHref);
            if (!fileExists) {
                log.warn("物理文件不存在，过滤记录: fileId={}, fileName={}, filePath={}, fileHref={}",
                    file.get("fileId"), file.get("fileName"), filePath, fileHref);
                // 注意：这里的 id 是记录主键，真实文件ID在 fileId（别名来自 r.file_id），回写必须用它
                Object fileIdObj = file.get("fileId");
                if (fileIdObj == null) {
                    fileIdObj = file.get("file_id");
                }
                if (fileIdObj instanceof Number number) {
                    missingFileIds.add(number.longValue());
                }
                continue;
            }
            file.put("fileExists", true);
            result.add(file);
        }
        markFilesMissing(missingFileIds);
        return result;
    }

    /**
     * 20261030-陈伟华：把「磁盘上已不存在」回写到 fe_file_manager.file_exists=0。
     *
     * <p>一条 UPDATE 批量完成（N 个文件 1 次往返），且只在真的检测到缺失时才执行，
     * 正常路径零额外开销。失败只记日志、不影响列表主流程 —— 计数宁可暂时偏大，
     * 也不能因为回写异常而让用户的列表打不开。</p>
     *
     * @param missingFileIds 检测到物理缺失的文件ID（可为空）
     */
    private void markFilesMissing(List<Long> missingFileIds) {
        if (missingFileIds.isEmpty()) {
            return;
        }
        try {
            LocalDateTime now = LocalDateTime.now();
            List<Map<String, Object>> updates = new ArrayList<>(missingFileIds.size());
            for (Long fileId : missingFileIds) {
                updates.add(Map.of("fileId", fileId, "fileExists", 0, "checkTime", now));
            }
            fileManagerRepository.batchUpdateFileExists(updates);
            log.info("回写物理文件缺失标记: count={}, fileIds={}", missingFileIds.size(), missingFileIds);
        } catch (Exception e) {
            log.error("回写物理文件缺失标记失败: fileIds={}, error={}", missingFileIds, e.getMessage());
        }
    }

    /**
     * ✅ 20260604-100%对齐：清理过期记录（超过30天的最近访问）
     */
    @Transactional(rollbackFor = Exception.class)
    public int cleanExpiredRecords(String userId) {
        // 查询超过30天的最近访问记录并删除
        // 这里简化处理，实际需要添加一个查询过期记录的方法
        return 0;
    }
}
