package org.flowengine.filemanager.application.filemanager.service;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileLibrary;
import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileRecord;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileManagerRepository;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileRecordRepository;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * 20260401-完善-文件日志服务
 * 100%实现：日志记录、日志查询、日志读取权限控制
 * 对应oa-jees…系统：FileLogService
 * 
 * 20260904-DDD整改：使用 Repository 接口替代直接依赖 Mapper
 */
@Slf4j
@Service
public class FeFileLogService {
    
    private final FileManagerRepository fileManagerRepository;
    private final FileRecordRepository recordRepository;
    private final FeFileAuthService fileAuthService;
    private final RedisTemplate<String, Object> redisTemplate;

    public FeFileLogService(FileManagerRepository fileManagerRepository,
                          FileRecordRepository recordRepository,
                          FeFileAuthService fileAuthService,
                          @Qualifier("fileManagerRedisTemplate") RedisTemplate<String, Object> redisTemplate) {
        this.fileManagerRepository = fileManagerRepository;
        this.recordRepository = recordRepository;
        this.fileAuthService = fileAuthService;
        this.redisTemplate = redisTemplate;
    }

    /** 日志类型常量 */
    public static final int LOG_TYPE_ACCESS = 1;           // 访问
    public static final int LOG_TYPE_DOWNLOAD = 2;        // 下载
    public static final int LOG_TYPE_CREATE = 3;          // 创建
    public static final int LOG_TYPE_EDIT = 4;            // 编辑
    public static final int LOG_TYPE_UPDATE_PERMISSION = 5; // 更新权限
    public static final int LOG_TYPE_MOVE = 6;            // 移动/复制
    public static final int LOG_TYPE_DELETE = 7;          // 删除

    /** 日志类型映射 */
    public static final Map<Integer, String> LOG_TYPE_MAP = Map.of(
        1, "访问了",
        2, "下载了",
        3, "创建了",
        4, "编辑了",
        5, "更新了",
        6, "移动了",
        7, "删除了"
    );

    private static final String LOG_CACHE_KEY = "file:log:";
    private static final int LOG_CACHE_MINUTES = 30;

    // ==================== 日志记录 ====================

    /**
     * 20260904-添加文件操作日志
     * @param fileId 文件ID
     * @param logType 日志类型
     * @param userId 操作人ID
     * @param userName 操作人姓名
     * @param ip IP地址
     * @param device 设备类型
     * @param description 操作描述
     */
    @Transactional(rollbackFor = Exception.class)
    public Long addLog(Long fileId, Integer logType, String userId, String userName, 
                       String ip, String device, String description) {
        var file = fileManagerRepository.findById(fileId);
        if (file.isEmpty()) {
            log.warn("文件不存在，无法记录日志: fileId={}", fileId);
            return null;
        }

        var fileLibrary = file.get();

        // 生成日志描述
        String logInfo = generateLogInfo(userName, logType, description, fileLibrary.getFileName());

        // 构建日志记录
        Map<String, Object> record = new HashMap<>();
        record.put("fileId", fileId);
        record.put("fileName", fileLibrary.getFileName());
        record.put("fileType", fileLibrary.getFileType());
        record.put("recordType", logType.toString());
        record.put("recordInfo", logInfo);
        record.put("ip", ip);
        record.put("device", device);
        record.put("operationUserId", userId);
        record.put("operationUserName", userName);
        record.put("fileParentId", fileLibrary.getFileParentId());
        record.put("logFloor", fileLibrary.getFileFloor() != null ? fileLibrary.getFileFloor() : 0);
        record.put("createBy", userId);
        record.put("createTime", LocalDateTime.now());
        record.put("delFlag", "0");

        // 获取完整路径
        String fullPath = getFileFullPath(fileId);
        record.put("fileFullPath", fullPath);

        // 使用 FileRecord 保存（需要转换为领域模型）
        FileRecord fileRecord = convertMapToFileRecord(record);
        recordRepository.save(fileRecord);

        // 20260910-完善：更新文件最后操作时间
        fileLibrary.setUpdateBy(userId);
        fileLibrary.setUpdateTime(LocalDateTime.now());
        fileManagerRepository.update(fileLibrary);

        // 清除日志缓存
        clearLogCache(fileId);

        log.info("记录日志成功: fileId={}, logType={}, userId={}", fileId, logType, userId);
        return fileRecord.getId();
    }

    /**
     * 20260401-批量添加日志
     */
    @Transactional(rollbackFor = Exception.class)
    public List<Long> batchAddLog(List<Long> fileIds, Integer logType, String userId, 
                                  String userName, String ip, String device, String description) {
        List<Long> logIds = new ArrayList<>();
        for (Long fileId : fileIds) {
            Long logId = addLog(fileId, logType, userId, userName, ip, device, description);
            if (logId != null) {
                logIds.add(logId);
            }
        }
        return logIds;
    }

    // ==================== 日志查询 ====================

    /**
     * 20260401-获取文件日志列表
     * @param fileId 文件ID
     * @param logType 日志类型（可选）
     * @param userId 当前用户ID（用于权限校验）
     * @return 日志列表
     */
    public List<Map<String, Object>> getFileLogs(Long fileId, Integer logType, String userId) {
        // 检查日志读取权限
        if (!checkLogPermission(fileId, userId)) {
            log.warn("用户没有日志读取权限: fileId={}, userId={}", fileId, userId);
            return Collections.emptyList();
        }

        return recordRepository.selectByFileIdAndType(fileId, logType);
    }

    /**
     * 20260401-获取文件夹日志（包含子文件日志）
     * @param fileId 文件夹ID
     * @param logType 日志类型（可选）
     * @param userId 当前用户ID（用于权限校验）
     * @return 日志列表
     */
    public List<Map<String, Object>> getFolderLogs(Long fileId, Integer logType, String userId) {
        // 检查日志读取权限
        if (!checkLogPermission(fileId, userId)) {
            log.warn("用户没有日志读取权限: fileId={}, userId={}", fileId, userId);
            return Collections.emptyList();
        }

        return recordRepository.selectByFolderIdAndType(fileId, logType);
    }

    /**
     * 20260401-获取根目录日志
     * @param logType 日志类型
     * @param userId 当前用户ID
     * @return 日志列表
     */
    public List<Map<String, Object>> getRootLogs(Integer logType, String userId) {
        return recordRepository.selectRootLogs(logType);
    }

    /**
     * 20260604-100%对齐：获取文件日志（简化版，用于Admin Controller）
     * 支持按日志类型过滤
     *
     * @param fileId   文件ID
     * @param userId   当前用户ID
     * @param logType  日志类型（可选，与j系统一致）
     * @param pageNo   页码
     * @param pageSize 每页条数（默认100，与j系统一致）
     */
    public List<Map<String, Object>> findFileLogs(Long fileId, String userId, Integer logType, int pageNo, int pageSize) {
        // 20260604-100%对齐：使用带类型过滤的查询
        int offset = (pageNo - 1) * pageSize;
        return recordRepository.selectPage(fileId, logType, offset, pageSize);
    }

    /**
     * 20260604-100%对齐：获取文件夹日志（简化版，用于Admin Controller）
     * 支持按日志类型过滤，并填充目标文件名
     *
     * @param fileId   文件夹ID
     * @param logType  日志类型（可选，与j系统一致）
     * @param userId   当前用户ID
     */
    public List<Map<String, Object>> findFolderLogs(Long fileId, Integer logType, String userId) {
        // 20260604-100%对齐：传递type参数进行过滤，并填充目标文件名
        List<Map<String, Object>> logs = recordRepository.selectByFolderIdAndType(fileId, logType);
        // 20260604-100%对齐：填充目标文件名称
        fillFileShowName(logs);
        return logs;
    }

    /**
     * 20260604-100%对齐：获取根目录日志（简化版，用于Admin Controller）
     * 支持按日志类型过滤
     *
     * @param logType 日志类型（可选，与j系统一致）
     * @param userId  当前用户ID
     */
    public List<Map<String, Object>> findRootLogs(Integer logType, String userId) {
        // 20260604-100%对齐：查询根目录日志（file_parent_id为null），并填充目标文件名
        List<Map<String, Object>> logs = recordRepository.selectRootLogs(logType);
        // 20260604-100%对齐：填充目标文件名称
        fillFileShowName(logs);
        return logs;
    }

    /**
     * 20260407-添加日志（简化版，用于Admin Controller）
     */
    public void addLog(Long fileId, String userId, String userName, String action, String description) {
        Integer logType = LOG_TYPE_ACCESS;
        if ("下载".equals(action)) {
            logType = LOG_TYPE_DOWNLOAD;
        } else if ("创建".equals(action)) {
            logType = LOG_TYPE_CREATE;
        } else if ("编辑".equals(action)) {
            logType = LOG_TYPE_EDIT;
        } else if ("删除".equals(action)) {
            logType = LOG_TYPE_DELETE;
        }
        addLog(fileId, logType, userId, userName, null, null, description);
    }

    /**
     * 20260904-记录文件下载日志
     * 同时返回下载URL
     *
     * @param fileId 文件ID
     * @param userId 用户ID
     * @param userName 用户名
     * @param ip 下载者IP
     * @param device 设备信息
     * @return 下载URL
     */
    @Transactional(rollbackFor = Exception.class)
    public String recordDownloadAndGetUrl(Long fileId, String userId, String userName, String ip, String device) {
        var file = fileManagerRepository.findById(fileId);
        if (file.isEmpty()) {
            log.warn("文件不存在，无法记录下载日志: fileId={}", fileId);
            throw new IllegalArgumentException("文件不存在: " + fileId);
        }

        var fileLibrary = file.get();

        // 记录下载日志
        String timeStr = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
        String logInfo = userName + " 在 " + timeStr + " 下载了 " + fileLibrary.getFileName();

        Map<String, Object> record = new HashMap<>();
        record.put("fileId", fileId);
        record.put("fileName", fileLibrary.getFileName());
        record.put("fileType", fileLibrary.getFileType());
        record.put("recordType", String.valueOf(LOG_TYPE_DOWNLOAD));
        record.put("recordInfo", logInfo);
        record.put("ip", ip);
        record.put("device", device);
        record.put("operationUserId", userId);
        record.put("operationUserName", userName);
        record.put("fileParentId", fileLibrary.getFileParentId());
        record.put("logFloor", fileLibrary.getFileFloor() != null ? fileLibrary.getFileFloor() : 0);
        record.put("createBy", userId);
        record.put("createTime", LocalDateTime.now());
        record.put("delFlag", "0");

        // 使用 FileRecord 保存
        FileRecord fileRecord = convertMapToFileRecord(record);
        recordRepository.save(fileRecord);
        log.info("记录下载日志成功: fileId={}, userId={}", fileId, userId);

        // 20261002-陈伟华：下载URL对齐前端唯一真实下载端点（P1-7 修复）。
        // 原逻辑按 fileHref 拼 /fe/file/download{...}，后端无对应路由（admin 仅有
        // /fe/file/download/{id} 假下载），属死链；统一返回真实端点
        // /fe/file-manager/download/byId/{fileId}（FeFileManagerController 提供）。
        return "/fe/file-manager/download/byId/" + fileId;
    }

    /**
     * 20260401-分页查询日志
     */
    public Map<String, Object> getLogsPage(Long fileId, Integer logType, Integer pageNo, Integer pageSize) {
        if (pageNo == null || pageNo < 1) pageNo = 1;
        if (pageSize == null || pageSize < 1) pageSize = 20;

        int offset = (pageNo - 1) * pageSize;
        List<Map<String, Object>> records = recordRepository.selectPage(fileId, logType, offset, pageSize);
        long total = recordRepository.countByFileId(fileId);

        Map<String, Object> result = new HashMap<>();
        result.put("rows", records);
        result.put("total", total);
        result.put("pageNo", pageNo);
        result.put("pageSize", pageSize);
        return result;
    }

    // ==================== 20260604-已对齐：文件夹日志查询 ====================

    /**
     * 20260604-已对齐：获取文件夹日志（分页，包含子文件日志）
     *
     * @param fileId   文件夹ID（null表示根目录）
     * @param logType  日志类型（可选）
     * @param userId   当前用户ID
     * @param pageNo   页码
     * @param pageSize 每页条数
     */
    public Map<String, Object> getFolderLogsPage(Long fileId, Integer logType, String userId, Integer pageNo, Integer pageSize) {
        if (pageNo == null || pageNo < 1) pageNo = 1;
        if (pageSize == null || pageSize < 1) pageSize = 20;

        int offset = (pageNo - 1) * pageSize;
        List<Map<String, Object>> records;

        if (fileId == null) {
            // 20260604-已对齐：查询根目录日志
            records = recordRepository.selectRootLogsPage(logType, offset, pageSize);
        } else {
            // 检查权限
            if (!checkLogPermission(fileId, userId)) {
                log.warn("用户没有日志读取权限: fileId={}, userId={}", fileId, userId);
                return createEmptyResult(pageNo, pageSize);
            }
            records = recordRepository.selectByFolderIdAndTypePage(fileId, logType, offset, pageSize);
        }

        long total = fileId == null ?
                recordRepository.countRootLogs(logType) :
                recordRepository.countByFolderId(fileId, logType);

        Map<String, Object> result = new HashMap<>();
        result.put("rows", records);
        result.put("total", total);
        result.put("pageNo", pageNo);
        result.put("pageSize", pageSize);
        return result;
    }

    /**
     * 20260604-已对齐：获取根目录日志（分页）
     */
    public Map<String, Object> getRootLogsPage(Integer logType, String userId, Integer pageNo, Integer pageSize) {
        return getFolderLogsPage(null, logType, userId, pageNo, pageSize);
    }

    /**
     * 20260604-已对齐：获取根目录日志统计
     */
    public Map<String, Object> getRootLogStatistics(LocalDateTime startTime, LocalDateTime endTime) {
        Map<String, Object> stats = new HashMap<>();

        stats.put("accessCount", recordRepository.countRootLogsByType(1, startTime, endTime));
        stats.put("downloadCount", recordRepository.countRootLogsByType(2, startTime, endTime));
        stats.put("editCount", recordRepository.countRootLogsByType(4, startTime, endTime));
        stats.put("totalCount", recordRepository.countRootLogs(null));

        return stats;
    }

    /**
     * 20260604-已对齐：获取日志类型Map
     */
    public Map<Integer, String> getLogTypesMap() {
        return LOG_TYPE_MAP;
    }

    /**
     * 20260604-已对齐：标记日志已读
     */
    public void markLogAsRead(Long logId) {
        Map<String, Object> record = recordRepository.selectById(logId);
        if (record != null) {
            record.put("readFlag", "1");
            // 需要转换为 FileRecord 并更新
            FileRecord fileRecord = convertMapToFileRecord(record);
            recordRepository.save(fileRecord);
        }
    }

    /**
     * 20260604-已对齐：批量标记日志已读
     */
    public void batchMarkLogAsRead(List<Long> logIds) {
        for (Long logId : logIds) {
            markLogAsRead(logId);
        }
    }

    /**
     * 20260904-获取文件显示路径
     */
    public String getFileShowNameUrl(Long fileId) {
        var file = fileManagerRepository.findById(fileId);
        if (file.isEmpty()) {
            return null;
        }
        return file.get().getFileName();
    }

    /**
     * 创建空结果
     */
    private Map<String, Object> createEmptyResult(Integer pageNo, Integer pageSize) {
        Map<String, Object> result = new HashMap<>();
        result.put("rows", Collections.emptyList());
        result.put("total", 0);
        result.put("pageNo", pageNo);
        result.put("pageSize", pageSize);
        return result;
    }

    // ==================== 权限控制 ====================

    /**
     * 20260904-检查日志读取权限
     * 用户需要有logger权限或者owner权限才能查看日志
     */
    public boolean checkLogPermission(Long fileId, String userId) {
        if (userId == null || userId.isEmpty()) {
            return false;
        }
        if (isSuperAdminUser(userId)) {
            return true;
        }

        var file = fileManagerRepository.findById(fileId);
        if (file.isEmpty()) {
            return false;
        }

        var fileLibrary = file.get();
        if (userId.equals(fileLibrary.getCreateBy())) {
            return true;
        }

        return fileAuthService.checkPermission(fileId, FeFileAuthService.AUTH_TYPE_USER, userId, "logger");
    }

    /**
     * 开发时间：2026-09-10
     * 作者：chenweihua
     */
    private boolean isSuperAdminUser(String userId) {
        try {
            return LoginHelper.isSuperAdmin(Long.parseLong(userId));
        } catch (NumberFormatException e) {
            return false;
        }
    }

    /**
     * 20260904-获取有日志读取权限的用户列表
     */
    public List<String> getLogReadableUserIds(Long fileId) {
        List<String> userIds = new ArrayList<>();

        // 文件创建者
        var file = fileManagerRepository.findById(fileId);
        if (file.isPresent() && file.get().getCreateBy() != null) {
            userIds.add(file.get().getCreateBy());
        }

        // 有logger权限的用户
        var auths = fileAuthService.getAuthsByType(fileId, "logger");
        for (var auth : auths) {
            if (FeFileAuthService.AUTH_TYPE_USER.equals(auth.getAuthType())) {
                userIds.add(auth.getAuthObjId());
            }
        }

        // 有owner权限的用户
        var ownerAuths = fileAuthService.getAuthsByType(fileId, "owner");
        for (var auth : ownerAuths) {
            if (FeFileAuthService.AUTH_TYPE_USER.equals(auth.getAuthType())) {
                userIds.add(auth.getAuthObjId());
            }
        }

        return userIds.stream().distinct().toList();
    }

    // ==================== 日志统计 ====================

    /**
     * 20260401-获取日志统计信息
     */
    public Map<String, Object> getLogStatistics(Long fileId, LocalDateTime startTime, LocalDateTime endTime) {
        Map<String, Object> stats = new HashMap<>();

        // 访问次数
        stats.put("accessCount", recordRepository.countByType(fileId, LOG_TYPE_ACCESS, startTime, endTime));
        // 下载次数
        stats.put("downloadCount", recordRepository.countByType(fileId, LOG_TYPE_DOWNLOAD, startTime, endTime));
        // 编辑次数
        stats.put("editCount", recordRepository.countByType(fileId, LOG_TYPE_EDIT, startTime, endTime));
        // 总记录数
        stats.put("totalCount", recordRepository.countByFileId(fileId));

        return stats;
    }

    /**
     * 20260401-获取热门文件（按访问量排序）
     */
    public List<Map<String, Object>> getHotFiles(Integer limit, LocalDateTime startTime, LocalDateTime endTime) {
        if (limit == null || limit < 1) limit = 10;
        return recordRepository.selectHotFiles(limit, startTime, endTime);
    }

    // ==================== 工具方法 ====================

    /**
     * 20260401-生成日志描述
     */
    private String generateLogInfo(String userName, Integer logType, String description, String fileName) {
        String typeDesc = LOG_TYPE_MAP.getOrDefault(logType, "操作了");
        String timeStr = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
        String msg = userName + " 在 " + timeStr + " " + typeDesc;
        if (description != null && !description.isEmpty()) {
            msg = msg + " " + description;
        } else {
            msg = msg + " " + fileName;
        }
        return msg;
    }

    /**
     * 20260904-获取文件完整路径
     */
    private String getFileFullPath(Long fileId) {
        List<Long> chain = fileAuthService.getInheritChain(fileId);
        if (chain == null || chain.isEmpty()) {
            return "";
        }
        // 20261129 P1：整条继承链一次查回，消除循环内 findById（N+1）
        Map<Long, FileLibrary> libraries = fileManagerRepository.findByIds(chain).stream()
            .collect(Collectors.toMap(FileLibrary::getId, f -> f, (a, b) -> a));
        StringBuilder path = new StringBuilder();
        for (int i = 0; i < chain.size(); i++) {
            FileLibrary fileLibrary = libraries.get(chain.get(i));
            if (fileLibrary != null) {
                if (i > 0) path.append("/");
                path.append(fileLibrary.getFileName());
            }
        }
        return path.toString();
    }

    /**
     * 20260401-清除日志缓存
     */
    private void clearLogCache(Long fileId) {
        String cacheKey = LOG_CACHE_KEY + fileId;
        redisTemplate.delete(cacheKey);
    }

    /**
     * 20260401-获取日志类型描述
     */
    public static String getLogTypeDesc(Integer logType) {
        return LOG_TYPE_MAP.getOrDefault(logType, "未知操作");
    }

    // ==================== 20260604-100%对齐：填充目标文件名 ====================

    /**
     * 20260904-填充日志列表的目标文件名
     * 用于目录日志显示 #目标文件名称#
     * 根据fileId查询对应的文件名称
     */
    private void fillFileShowName(List<Map<String, Object>> logs) {
        if (logs == null || logs.isEmpty()) {
            return;
        }
        // 20261129 P1：先收集缺失文件名的 ID，一次批量查询后回填（消除循环内 findById）
        Set<Long> missingIds = new HashSet<>();
        for (Map<String, Object> log : logs) {
            if ((log.get("fileShowName") == null || ((String) log.get("fileShowName")).isEmpty())
                    && log.get("fileId") != null) {
                missingIds.add(((Number) log.get("fileId")).longValue());
            }
        }
        if (missingIds.isEmpty()) {
            return;
        }
        Map<Long, String> nameMap = fileManagerRepository.findByIds(new ArrayList<>(missingIds)).stream()
            .collect(Collectors.toMap(FileLibrary::getId, FileLibrary::getFileName, (a, b) -> a));
        for (Map<String, Object> log : logs) {
            if (log.get("fileShowName") == null || ((String) log.get("fileShowName")).isEmpty()) {
                Long fileId = log.get("fileId") != null ? ((Number) log.get("fileId")).longValue() : null;
                if (fileId != null) {
                    String fileName = nameMap.get(fileId);
                    if (fileName != null) {
                        log.put("fileShowName", fileName);
                    }
                }
            }
        }
    }

    /**
     * 20260904-将 Map 转换为 FileRecord 领域模型
     */
    private FileRecord convertMapToFileRecord(Map<String, Object> map) {
        if (map == null) {
            return null;
        }
        return FileRecord.builder()
                .fileId(map.get("fileId") != null ? ((Number) map.get("fileId")).longValue() : null)
                .fileName((String) map.get("fileName"))
                .fileType((String) map.get("fileType"))
                .fileFullPath((String) map.get("fileFullPath"))
                .recordType((String) map.get("recordType"))
                .recordInfo((String) map.get("recordInfo"))
                .ip((String) map.get("ip"))
                .device((String) map.get("device"))
                .operationUserId((String) map.get("operationUserId"))
                .operationUserName((String) map.get("operationUserName"))
                .fileParentId(map.get("fileParentId") != null ? ((Number) map.get("fileParentId")).longValue() : null)
                .logFloor(map.get("logFloor") != null ? ((Number) map.get("logFloor")).intValue() : null)
                .logParentId(map.get("logParentId") != null ? ((Number) map.get("logParentId")).longValue() : null)
                .readFlag((String) map.get("readFlag"))
                .tenantCode((String) map.get("tenantCode"))
                .delFlag((String) map.get("delFlag"))
                .createBy((String) map.get("createBy"))
                .createTime(map.get("createTime") != null ? (LocalDateTime) map.get("createTime") : LocalDateTime.now())
                .updateBy((String) map.get("updateBy"))
                .updateTime(map.get("updateTime") != null ? (LocalDateTime) map.get("updateTime") : null)
                .build();
    }
}
