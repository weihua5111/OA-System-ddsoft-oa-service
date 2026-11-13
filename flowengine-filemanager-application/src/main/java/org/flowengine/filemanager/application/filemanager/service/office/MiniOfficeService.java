package org.flowengine.filemanager.application.filemanager.service.office;

import cn.hutool.core.util.IdUtil;
import cn.hutool.crypto.digest.DigestUtil;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.filemanager.application.filemanager.helper.FileOperationHelper;
import org.flowengine.filemanager.application.filemanager.service.FeFileAuthShareService;
import org.flowengine.filemanager.application.filemanager.service.FeFileManagerCacheService;
import org.flowengine.filemanager.application.filemanager.service.FeFileLogService;
import org.flowengine.filemanager.application.filemanager.service.FeFileUserRecordService;
import org.flowengine.filemanager.config.OfficeEngineProperties;
import org.flowengine.filemanager.config.OnlyOfficeProperties;
import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileAuth;
import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileLibrary;
import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileVersion;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileManagerRepository;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileVersionRepository;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileAuthRepository;
import org.flowengine.filemanager.domain.service.filemanager.FileStorage;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * mini-office 双引擎接入的应用层编排：引擎路由、新建空白文档、打开、覆盖保存、另存、标签。
 *
 * <p>与现有 filemanager 完全共用同一套表（fe_file_manager / fe_file_version /
 * fe_file_user_record / fe_file_record）：门户六入口的列表接口不在本类重复实现，
 * 前端直接复用 FeFileManagerController 的 recent/favorite/share/recycle/list。</p>
 *
 * <p>事务边界口径：物理文件写入是外部副作用，放事务外先落临时路径、写入成功后
 * 再进事务改表；事务失败最多留下孤儿临时文件（可被清理任务回收），
 * 但绝不会出现「表说文件已更新、磁盘还是旧字节」的错位。</p>
 */
@Slf4j
@Service
public class MiniOfficeService {

    /** mini-office 支持的空白模板类型（与预置资源一一对应） */
    private static final List<String> SUPPORTED_TYPES = List.of("docx", "xlsx", "pptx");

    private final OfficeEngineProperties officeProperties;
    private final OnlyOfficeProperties onlyOfficeProperties;
    private final OnlyOfficeEngineService onlyOfficeEngineService;
    private final FileManagerRepository fileManagerRepository;
    private final FileVersionRepository fileVersionRepository;
    private final FileAuthRepository authRepository;
    private final FileStorage fileStorage;
    private final FileOperationHelper fileOperationHelper;
    private final FeFileUserRecordService userRecordService;
    private final FeFileAuthShareService authShareService;
    private final FeFileLogService logService;
    private final FeFileManagerCacheService cacheService;

    public MiniOfficeService(OfficeEngineProperties officeProperties,
                             OnlyOfficeProperties onlyOfficeProperties,
                             OnlyOfficeEngineService onlyOfficeEngineService,
                             FileManagerRepository fileManagerRepository,
                             FileVersionRepository fileVersionRepository,
                             FileAuthRepository authRepository,
                             FileStorage fileStorage,
                             FileOperationHelper fileOperationHelper,
                             FeFileUserRecordService userRecordService,
                             FeFileAuthShareService authShareService,
                             FeFileLogService logService,
                             FeFileManagerCacheService cacheService) {
        this.officeProperties = officeProperties;
        this.onlyOfficeProperties = onlyOfficeProperties;
        this.onlyOfficeEngineService = onlyOfficeEngineService;
        this.fileManagerRepository = fileManagerRepository;
        this.fileVersionRepository = fileVersionRepository;
        this.authRepository = authRepository;
        this.fileStorage = fileStorage;
        this.fileOperationHelper = fileOperationHelper;
        this.userRecordService = userRecordService;
        this.authShareService = authShareService;
        this.logService = logService;
        this.cacheService = cacheService;
    }

    // ==================== 引擎路由 ====================

    /**
     * 按类型/文件解析打开引擎。配置是唯一权威，前端不写死清单。
     *
     * <p>回退规则：配置要 mini-office 但该引擎被禁用时回退 onlyoffice；
     * 配置要 onlyoffice 但 DS 不健康时也回退 mini-office（若其启用），
     * 保证「点文件永远有一个能用的引擎」，而不是报错。</p>
     */
    public Map<String, Object> route(String type, Long fileId, String mode, String userId) {
        String suffix = normalizeSuffix(type);
        FileLibrary file = null;
        // 安全加固：路由结果里的 fileName 会回显给调用方。原先对任意 fileId 都回显库中文件名，
        // 任意登录用户可借此按 fileId 枚举探测他人文件名（信息泄露）。
        // 现在文件行命中但当前用户无查看权限时，按「未命中」同一口径降级为仅按 type 答复，
        // 不回显 fileName —— 与「查不到行不抛错」的既有语义一致，前端路由逻辑零改动。
        boolean fileVisible = false;
        if (fileId != null) {
            file = fileManagerRepository.findById(fileId).orElse(null);
            if (file == null) {
                // 查不到行不抛错：路由的本质是「类型 → 引擎」的映射，不该被一次库查询绑架。
                // 这里覆盖三种来源 —— ① 前端级联弹窗会为任意带 fileId 的文件（含 pdf/图片）
                // 抢跑路由，那些类型的答复本来就是「不归 mini 管」；
                // ② 列表缓存里的文件已被删除；③ 租户/数据范围条件让这次查询落空。
                // 一律按 type 参数（缺省 docx）给出路由结论；真打开文件时 readDocument
                // 还会做严肃的存在性+权限校验，这里放行为不会导致错误编辑。
                log.warn("[MiniOffice] 路由查询未命中文件行（按类型答复，不视为错误）: fileId={}, type={}", fileId, type);
            } else {
                fileVisible = hasViewPermission(fileId, userId);
                if (!fileVisible) {
                    log.warn("[MiniOffice] 路由请求的文件对当前用户不可见（按类型答复，不回显文件名）: fileId={}, userId={}", fileId, userId);
                } else if (suffix == null) {
                    suffix = normalizeSuffix(file.getFileSuffix());
                }
            }
        }
        if (suffix == null) {
            suffix = "docx";
        }

        String configured = officeProperties.resolveEngine(suffix);
        String wanted = configured;
        boolean oaEnabled = officeProperties.isOaOfficeEnabled();
        // 20261111-chenweihua：首通道停用或该类型不在其支持面时回退既有双引擎逻辑，
        // 保证「点文件永远有一个能用的引擎」，而不是把编辑器打不开的类型硬塞给它
        if (OfficeEngineProperties.ENGINE_OA_OFFICE.equals(wanted) && (!oaEnabled || !SUPPORTED_TYPES.contains(suffix))) {
            wanted = OfficeEngineProperties.ENGINE_MINI_OFFICE;
        }
        String engine = wanted;
        boolean miniEnabled = officeProperties.getMiniOffice().isEnabled();
        boolean onlyEnabled = onlyOfficeProperties.isEnabled();
        // onlyoffice 可用性判定带缓存探活，与编辑器打开链路口径一致
        boolean onlyAvailable = onlyEnabled && onlyOfficeEngineService.isEngineAvailable();

        // 配置把 mini-office 支持面之外的类型（如 pdf、doc）指给 mini-office 时视为误配：
        // mini-office 编辑器只认 docx/xlsx/pptx 三种，强行路由会得到打不开的编辑器
        if (OfficeEngineProperties.ENGINE_MINI_OFFICE.equals(engine) && !SUPPORTED_TYPES.contains(suffix)) {
            engine = OfficeEngineProperties.ENGINE_ONLYOFFICE;
        }

        if (OfficeEngineProperties.ENGINE_MINI_OFFICE.equals(wanted) && !miniEnabled) {
            engine = OfficeEngineProperties.ENGINE_ONLYOFFICE;
        } else if (OfficeEngineProperties.ENGINE_ONLYOFFICE.equals(wanted) && !onlyAvailable) {
            engine = miniEnabled ? OfficeEngineProperties.ENGINE_MINI_OFFICE : OfficeEngineProperties.ENGINE_ONLYOFFICE;
        }

        Map<String, Object> result = new HashMap<>();
        result.put("type", suffix);
        result.put("engine", engine);
        result.put("configuredEngine", configured);
        // 引擎实际不可用时如实告知（回退后仍可能两个都不可用）
        result.put("available", OfficeEngineProperties.ENGINE_OA_OFFICE.equals(engine) ? oaEnabled
                : OfficeEngineProperties.ENGINE_MINI_OFFICE.equals(engine) ? miniEnabled : onlyAvailable);
        if (OfficeEngineProperties.ENGINE_OA_OFFICE.equals(engine)) {
            // 静态多页编辑器的 app 子页由前端按后缀拼，后端不感知其目录结构
            result.put("url", null);
            result.put("fileName", fileVisible ? file.getFileName() : null);
            return result;
        }
        if (OfficeEngineProperties.ENGINE_MINI_OFFICE.equals(engine)) {
            String base = officeProperties.getMiniOffice().getBasePath();
            StringBuilder url = new StringBuilder(base.endsWith("/") ? base.substring(0, base.length() - 1) : base);
            url.append("/?type=").append(suffix);
            if (fileId != null) {
                url.append("&fileId=").append(fileId);
            }
            url.append("&mode=").append("view".equals(mode) ? "view" : "edit");
            result.put("url", url.toString());
            result.put("fileName", fileVisible ? file.getFileName() : null);
        } else {
            result.put("url", null);
            result.put("fileName", fileVisible ? file.getFileName() : null);
        }
        return result;
    }

    // ==================== 新建空白文档 ====================

    /**
     * 新建空白 Office 文件：预置模板字节 → 落物理文件 → 写 fe_file_manager + 创建者授权 + 最近 + 日志。
     *
     * <p>不引入 POI 动态生成：预置字节与 mini-office/OnlyOffice 的解析口径经过产物验证，
     * 动态生成反而可能产出解析器不认的"合法 zip"。</p>
     */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> createBlankDocument(String type, String fileName, Long parentId, String userId, String userName) {
        String suffix = normalizeSuffix(type);
        if (suffix == null || !SUPPORTED_TYPES.contains(suffix)) {
            throw new ServiceException("不支持的文件类型，仅支持 docx/xlsx/pptx");
        }

        String baseName = sanitizeFileName(fileName, defaultNameByType(suffix));
        String fullFileName = baseName + "." + suffix;

        // 1) 物理落盘（事务外副作用先行）：与上传通道同用 filemanager 命名空间，路径口径一致
        String saveDir = fileStorage.ensureDirectory(FileStorage.MODULE_FILEMANAGER);
        String savedName = IdUtil.fastSimpleUUID() + "." + suffix;
        String savePath = saveDir + savedName;
        byte[] templateBytes = loadBlankTemplate(suffix);
        fileStorage.writeBytes(templateBytes, savePath);
        String fileHref = fileStorage.buildRelativePath(FileStorage.MODULE_FILEMANAGER, savedName);

        // 2) 写文件元数据（口径对齐 FeFileOperationService.saveFile）
        FileLibrary file = FileLibrary.builder()
                .fileName(fullFileName)
                .fileSize((long) templateBytes.length)
                .fileType(docFileType(suffix))
                .fileSuffix(suffix)
                .fileHref(fileHref)
                .filePath(savePath)
                .fileParentId(parentId)
                .fileFloor(fileOperationHelper.resolveFloor(parentId))
                .fileParentPath(fileOperationHelper.resolveParentPath(parentId))
                .fileMd5(DigestUtil.md5Hex(templateBytes))
                .versionNum(1)
                .recycleFlag("0")
                .fileNum(generateFileNum())
                .libraryFlag("0")
                .isPublic("0")
                .delFlag("0")
                .createBy(userId)
                .createTime(LocalDateTime.now())
                .updateBy(userId)
                .updateTime(LocalDateTime.now())
                .fileExists(1)
                .fileExistsCheckTime(LocalDateTime.now())
                .build();
        FileLibrary saved = fileManagerRepository.save(file);

        // 3) 创建者全权限（与上传通道一致，否则本人反而打不开自己的新文件）
        FileAuth auth = fileOperationHelper.createOwnerAuth(saved.getId(), userId, userName);
        authRepository.save(auth);

        // 4) 记最近访问（type=1）+ CREATE 日志：新建即出现在门户「最近」，无需等打开
        userRecordService.recordAccess(userId, saved.getId());
        safeLog("新建文档", () -> logService.addLog(saved.getId(), FeFileLogService.LOG_TYPE_CREATE,
                userId, userName, LoginHelper.getIpaddr(), LoginHelper.getDeviceType(),
                "新建" + fullFileName));

        Map<String, Object> result = new HashMap<>();
        result.put("fileId", String.valueOf(saved.getId()));
        result.put("fileName", saved.getFileName());
        result.put("engine", officeProperties.resolveEngine(suffix));
        log.info("[MiniOffice] 新建空白文档: fileId={}, name={}, type={}", saved.getId(), fullFileName, suffix);
        return result;
    }

    // ==================== 打开（取字节） ====================

    /**
     * 按 fileId 读取文件字节与元数据；权限口径与下载通道一致（canDownload）。
     */
    public Map<String, Object> readDocument(Long fileId, String userId) {
        FileLibrary file = requireFile(fileId);
        if (!hasViewPermission(fileId, userId)) {
            throw new ServiceException("没有权限访问该文件", 403);
        }
        String physicalPath = resolveExistingPath(file, fileId);
        byte[] bytes;
        try (InputStream in = fileStorage.open(physicalPath)) {
            bytes = in.readAllBytes();
        } catch (IOException e) {
            log.error("[MiniOffice] 读取文件失败: fileId={}, path={}", fileId, physicalPath, e);
            throw new ServiceException("读取文件失败");
        }
        // 打开动作计入「最近」，与 /recent/access 同一落库通道
        userRecordService.recordAccessAsync(userId, fileId);

        Map<String, Object> result = new HashMap<>();
        result.put("fileId", String.valueOf(file.getId()));
        result.put("fileName", file.getFileName());
        result.put("fileSuffix", file.getFileSuffix());
        result.put("fileSize", file.getFileSize());
        result.put("versionNum", file.getVersionNum());
        result.put("tags", file.getTags());
        result.put("content", bytes);
        result.put("contentLength", bytes.length);
        return result;
    }

    // ==================== 覆盖保存 ====================

    /**
     * 在线编辑后的覆盖保存：写新物理文件 → 旧版归档 fe_file_version → 主表切换路径/大小/md5/版本+1。
     *
     * <p>版本口径与 OnlyOffice 回调保存一致（主表 version_num +1）；同时把**旧内容**
     * 归档进 fe_file_version（回调链路缺这一步，历史记录表里查不到旧版），
     * 使 mini-office 与门户的历史版本可用。</p>
     *
     * <p>只读用户拒绝写入（canEdit）；字节数受 max-file-size 配置限制。</p>
     */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> saveDocument(Long fileId, byte[] content, String changeDesc, String userId, String userName) {
        if (content == null || content.length == 0) {
            throw new ServiceException("保存内容为空");
        }
        long maxFileSize = officeProperties.getMiniOffice().getMaxFileSize();
        if (content.length > maxFileSize) {
            throw new ServiceException("文件超过大小上限 " + (maxFileSize / 1024 / 1024) + "MB");
        }
        FileLibrary file = requireFile(fileId);
        if (!hasEditPermission(fileId, userId)) {
            throw new ServiceException("没有编辑该文件的权限", 403);
        }

        // 1) 新内容先落物理文件（新文件名，旧文件保留在原地——旧版归档必须还能读到旧字节）
        String suffix = file.getFileSuffix() != null ? file.getFileSuffix().toLowerCase() : "docx";
        String saveDir = fileStorage.ensureDirectory(FileStorage.MODULE_FILEMANAGER);
        String savedName = IdUtil.fastSimpleUUID() + "." + suffix;
        String newPath = saveDir + savedName;
        fileStorage.writeBytes(content, newPath);
        String newHref = fileStorage.buildRelativePath(FileStorage.MODULE_FILEMANAGER, savedName);

        // 2) 旧内容归档为历史版本（取切换前的路径/大小/版本号）
        archiveOldVersion(file, changeDesc, userId);

        // 3) 定向更新内容列（单列更新不冲并发字段，且覆盖 file_md5——整行 updateById 不含该列）
        int newVersion = (file.getVersionNum() != null ? file.getVersionNum() : 0) + 1;
        int rows = fileManagerRepository.updateContent(fileId, newHref, newPath,
                (long) content.length, DigestUtil.md5Hex(content), newVersion, userId);
        if (rows <= 0) {
            throw new ServiceException("保存失败：文件记录已不存在");
        }
        cacheService.evictCache(fileId);

        // 4) 最近 + EDIT 日志
        userRecordService.recordAccess(userId, fileId);
        safeLog("覆盖保存", () -> logService.addLog(fileId, FeFileLogService.LOG_TYPE_EDIT,
                userId, userName, LoginHelper.getIpaddr(), LoginHelper.getDeviceType(),
                "在线保存，版本 " + newVersion));

        log.info("[MiniOffice] 覆盖保存成功: fileId={}, size={}, version={}", fileId, content.length, newVersion);
        Map<String, Object> result = new HashMap<>();
        result.put("fileId", String.valueOf(fileId));
        result.put("versionNum", newVersion);
        result.put("fileSize", content.length);
        return result;
    }

    // ==================== 另存为 ====================

    /** 另存为副本：以当前内容复制新文件到目标目录（不改原文件）。 */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> saveAs(Long fileId, String newName, Long targetParentId, String userId, String userName) {
        FileLibrary file = requireFile(fileId);
        if (!hasViewPermission(fileId, userId)) {
            throw new ServiceException("没有权限访问该文件", 403);
        }
        String physicalPath = resolveExistingPath(file, fileId);
        byte[] content;
        try (InputStream in = fileStorage.open(physicalPath)) {
            content = in.readAllBytes();
        } catch (IOException e) {
            throw new ServiceException("读取源文件失败");
        }

        String suffix = file.getFileSuffix() != null ? file.getFileSuffix().toLowerCase() : "docx";
        String baseName = sanitizeFileName(newName, stripSuffix(file.getFileName()) + "-副本");
        String fullFileName = baseName + "." + suffix;

        String saveDir = fileStorage.ensureDirectory(FileStorage.MODULE_FILEMANAGER);
        String savedName = IdUtil.fastSimpleUUID() + "." + suffix;
        String newPath = saveDir + savedName;
        fileStorage.writeBytes(content, newPath);
        String newHref = fileStorage.buildRelativePath(FileStorage.MODULE_FILEMANAGER, savedName);

        Long parentId = targetParentId != null ? targetParentId : file.getFileParentId();
        FileLibrary copy = toBuilder(file)
                .id(null)
                .fileName(fullFileName)
                .fileHref(newHref)
                .filePath(newPath)
                .fileParentId(parentId)
                .fileFloor(fileOperationHelper.resolveFloor(parentId))
                .fileParentPath(fileOperationHelper.resolveParentPath(parentId))
                .fileSize((long) content.length)
                .fileMd5(DigestUtil.md5Hex(content))
                .versionNum(1)
                .recycleFlag("0")
                .fileNum(generateFileNum())
                .delFlag("0")
                .createBy(userId)
                .createTime(LocalDateTime.now())
                .updateBy(userId)
                .updateTime(LocalDateTime.now())
                .fileExists(1)
                .fileExistsCheckTime(LocalDateTime.now())
                .build();
        FileLibrary saved = fileManagerRepository.save(copy);

        FileAuth auth = fileOperationHelper.createOwnerAuth(saved.getId(), userId, userName);
        authRepository.save(auth);
        userRecordService.recordAccess(userId, saved.getId());
        safeLog("另存为", () -> logService.addLog(saved.getId(), FeFileLogService.LOG_TYPE_CREATE,
                userId, userName, LoginHelper.getIpaddr(), LoginHelper.getDeviceType(),
                "另存为 " + fullFileName));

        Map<String, Object> result = new HashMap<>();
        result.put("fileId", String.valueOf(saved.getId()));
        result.put("fileName", saved.getFileName());
        return result;
    }

    // ==================== 模板库 ====================

    /**
     * 内置空白模板清单。本期模板库为**静态资源**（3 个最小合法空白文件），
     * 无库表；后续业务模板（合同/简历）扩展时再建表，接口形状不变。
     */
    public List<Map<String, Object>> listTemplates() {
        List<Map<String, Object>> templates = new ArrayList<>();
        for (String suffix : SUPPORTED_TYPES) {
            Map<String, Object> t = new HashMap<>();
            t.put("id", "blank." + suffix);
            t.put("name", templateDisplayName(suffix));
            t.put("type", suffix);
            t.put("blank", true);
            templates.add(t);
        }
        return templates;
    }

    /** 拉取模板字节（本期只有空白模板，id 即 blank.docx / blank.xlsx / blank.pptx） */
    public byte[] getTemplateBytes(String templateId) {
        String suffix = extractTemplateSuffix(templateId);
        return loadBlankTemplate(suffix);
    }

    // ==================== 标签（方案 A：零建表） ====================

    /** 标签聚合：当前用户正常文件上的标签与计数 */
    public List<Map<String, Object>> listUserTags(String userId) {
        return fileManagerRepository.selectTagsWithCount(userId);
    }

    /** 按标签过滤当前用户的文件（tags 逗号串包含匹配，pg_trgm GIN 索引已在存量表建好） */
    public List<Map<String, Object>> listFilesByTag(String tag, String userId, int pageNo, int pageSize) {
        if (tag == null || tag.isBlank()) {
            throw new ServiceException("标签不能为空");
        }
        int limit = Math.min(Math.max(pageSize, 1), 100);
        int offset = (Math.max(pageNo, 1) - 1) * limit;
        return fileManagerRepository.selectFileList(tag.trim(), null, "0", userId, null, null, offset, limit);
    }

    /** 更新文件标签（规范化：去重、去空、限长；权限=可编辑者） */
    @Transactional(rollbackFor = Exception.class)
    public void updateDocumentTags(Long fileId, String tags, String userId, String userName) {
        FileLibrary file = requireFile(fileId);
        if (!hasEditPermission(fileId, userId)) {
            throw new ServiceException("没有编辑该文件的权限", 403);
        }
        String normalized = normalizeTags(tags);
        int rows = fileManagerRepository.updateTags(fileId, normalized, userId);
        if (rows <= 0) {
            throw new ServiceException("标签更新失败");
        }
        safeLog("更新标签", () -> logService.addLog(fileId, FeFileLogService.LOG_TYPE_EDIT,
                userId, userName, LoginHelper.getIpaddr(), LoginHelper.getDeviceType(),
                "更新标签：" + normalized));
    }

    // ==================== 私有工具 ====================

    private FileLibrary requireFile(Long fileId) {
        if (fileId == null) {
            throw new ServiceException("文件ID不能为空");
        }
        return fileManagerRepository.findById(fileId)
                .orElseThrow(() -> new ServiceException("文件不存在"));
    }

    /**
     * 20261111-chenweihua：放开为 public 供问卷模板（quire）表单模式复用同一套权限口径。
     * 打开/另存/路由都走这个方法，权限判定只能有一处实现，不能各链路各写一份。
     */
    public boolean hasViewPermission(Long fileId, String userId) {
        return authShareService.canDownload(fileId, userId);
    }

    /**
     * 20261111-chenweihua：放开为 public 供问卷模板发布/写值/配置环节权限校验使用。
     */
    public boolean hasEditPermission(Long fileId, String userId) {
        return authShareService.canEdit(fileId, userId, LoginHelper.isAdmin());
    }

    private String resolveExistingPath(FileLibrary file, Long fileId) {
        String physicalPath = fileStorage.resolvePhysicalPath(file.getFilePath(), file.getFileHref());
        if (physicalPath == null || !fileStorage.isFile(physicalPath)) {
            log.warn("[MiniOffice] 物理文件缺失: fileId={}, path={}, href={}", fileId, file.getFilePath(), file.getFileHref());
            throw new ServiceException("文件物理内容不存在");
        }
        return physicalPath;
    }

    /** 旧内容归档进历史版本表；归档失败不阻断保存主流程（新内容已正确落盘） */
    private void archiveOldVersion(FileLibrary file, String changeDesc, String userId) {
        try {
            String oldPath = fileStorage.resolvePhysicalPath(file.getFilePath(), file.getFileHref());
            if (oldPath == null || !fileStorage.isFile(oldPath)) {
                return; // 没有可读的旧物理文件（历史脏数据），无内容可归档
            }
            List<FileVersion> existing = fileVersionRepository.findByFileId(file.getId());
            boolean oldAlreadyArchived = existing.stream()
                    .anyMatch(v -> v.getVersionNum() != null && v.getVersionNum().equals(file.getVersionNum()));
            if (oldAlreadyArchived) {
                return; // 当前版本已在版本表有快照（其他链路归档过），不重复写
            }
            FileVersion archived = FileVersion.builder()
                    .fileId(file.getId())
                    .versionNum(file.getVersionNum() != null ? file.getVersionNum() : 1)
                    .fileName(file.getFileName())
                    .fileSize(file.getFileSize())
                    .fileSuffix(file.getFileSuffix())
                    .filePath(file.getFilePath())
                    .fileHref(file.getFileHref())
                    .versionType(FileVersion.TYPE_UPDATE)
                    .changeDesc(changeDesc != null && !changeDesc.isBlank() ? changeDesc : "在线编辑覆盖保存")
                    .createBy(userId)
                    .createTime(LocalDateTime.now())
                    .isCurrent(0)
                    .build();
            fileVersionRepository.save(archived);
        } catch (Exception e) {
            log.warn("[MiniOffice] 旧版本归档失败（不影响保存结果）: fileId={}, err={}", file.getId(), e.getMessage());
        }
    }

    private byte[] loadBlankTemplate(String suffix) {
        ClassPathResource resource = new ClassPathResource("office/blank-templates/blank." + suffix);
        try (InputStream in = resource.getInputStream()) {
            return in.readAllBytes();
        } catch (IOException e) {
            log.error("[MiniOffice] 空白模板缺失: {}", suffix, e);
            throw new ServiceException("服务端缺少空白模板资源: " + suffix);
        }
    }

    /** 后缀规范化：去点、小写；非法输入返回 null 由调用方决定缺省 */
    private String normalizeSuffix(String type) {
        if (type == null || type.isBlank()) {
            return null;
        }
        String s = type.trim().toLowerCase();
        if (s.startsWith(".")) {
            s = s.substring(1);
        }
        return s.matches("^[a-z0-9]{1,10}$") ? s : null;
    }

    private String sanitizeFileName(String fileName, String fallback) {
        if (fileName == null || fileName.isBlank()) {
            return fallback;
        }
        String cleaned = fileName.replaceAll("[/\\\\:*?\"<>|]", "").trim();
        if (cleaned.length() > 100) {
            cleaned = cleaned.substring(0, 100);
        }
        return cleaned.isEmpty() ? fallback : cleaned;
    }

    private String stripSuffix(String fileName) {
        if (fileName == null) {
            return "文档";
        }
        int dot = fileName.lastIndexOf('.');
        return dot > 0 ? fileName.substring(0, dot) : fileName;
    }

    private String defaultNameByType(String suffix) {
        return switch (suffix) {
            case "xlsx" -> "工作簿";
            case "pptx" -> "演示文稿";
            default -> "文档";
        };
    }

    private String templateDisplayName(String suffix) {
        return switch (suffix) {
            case "xlsx" -> "空白表格";
            case "pptx" -> "空白演示";
            default -> "空白文档";
        };
    }

    private String docFileType(String suffix) {
        return switch (suffix) {
            case "xlsx" -> "excel";
            case "pptx" -> "ppt";
            default -> "word";
        };
    }

    private String extractTemplateSuffix(String templateId) {
        String suffix = normalizeSuffix(templateId);
        if (suffix != null && suffix.startsWith("blank.")) {
            suffix = null;
        }
        // id 形如 "blank.docx"
        if (templateId != null && templateId.contains(".")) {
            String tail = templateId.substring(templateId.lastIndexOf('.') + 1).toLowerCase();
            if (SUPPORTED_TYPES.contains(tail)) {
                return tail;
            }
        }
        throw new ServiceException("模板不存在");
    }

    /** 标签规范化：逗号分隔、逐项 trim 去重、单项≤20字符、总数≤10 */
    private String normalizeTags(String tags) {
        if (tags == null || tags.isBlank()) {
            return "";
        }
        LinkedHashSet<String> set = new LinkedHashSet<>();
        for (String raw : tags.split(",")) {
            String t = raw.trim();
            if (!t.isEmpty() && t.length() <= 20) {
                set.add(t);
            }
            if (set.size() >= 10) {
                break;
            }
        }
        return String.join(",", set);
    }

    private String generateFileNum() {
        return IdUtil.fastSimpleUUID();
    }

    /** 审计日志是旁路：写失败只告警，不回滚业务（与 FeFileManagerController.safeLog 同因） */
    private void safeLog(String action, Runnable logAction) {
        try {
            logAction.run();
        } catch (Exception e) {
            log.warn("[MiniOffice][审计日志] {}记录失败（不影响业务结果）: {}", action, e.getMessage());
        }
    }

    /**
     * FileLibrary 无 toBuilder，用字段全量复制构造新 builder。
     * 新增聚合字段时编译器不会提醒此处——所以字段清单与 FileLibrary 保持逐项对照。
     */
    private FileLibrary.Builder toBuilder(FileLibrary f) {
        return FileLibrary.builder()
                .id(f.getId())
                .fileName(f.getFileName())
                .fileSize(f.getFileSize())
                .fileType(f.getFileType())
                .fileSuffix(f.getFileSuffix())
                .fileMd5(f.getFileMd5())
                .fileHref(f.getFileHref())
                .filePath(f.getFilePath())
                .fileParentId(f.getFileParentId())
                .fileFloor(f.getFileFloor())
                .fileParentPath(f.getFileParentPath())
                .fileOrigUrl(f.getFileOrigUrl())
                .versionNum(f.getVersionNum())
                .delFlag(f.getDelFlag())
                .recycleFlag(f.getRecycleFlag())
                .fileNum(f.getFileNum())
                .libraryFlag(f.getLibraryFlag())
                .libraryId(f.getLibraryId())
                .libraryType(f.getLibraryType())
                .isPublic(f.getIsPublic())
                .description(f.getDescription())
                .tags(f.getTags())
                .sortOrder(f.getSortOrder())
                .createBy(f.getCreateBy())
                .createTime(f.getCreateTime())
                .updateBy(f.getUpdateBy())
                .updateTime(f.getUpdateTime())
                .tenantCode(f.getTenantCode())
                .remark(f.getRemark())
                .cover(f.getCover())
                .title(f.getTitle())
                .fontSize(f.getFontSize())
                .titleBackground(f.getTitleBackground())
                .backgroundColor(f.getBackgroundColor())
                .backgroundImageUrl(f.getBackgroundImageUrl())
                .layout(f.getLayout())
                .tabNum(f.getTabNum())
                .libraryCategory(f.getLibraryCategory())
                .icon(f.getIcon())
                .color(f.getColor())
                .status(f.getStatus())
                .fileExists(f.getFileExists())
                .fileExistsCheckTime(f.getFileExistsCheckTime());
    }
}
