package org.flowengine.filemanager.application.filemanager.service;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.filemanager.application.filemanager.dto.FeFileAuthGrantDTO;
import org.flowengine.filemanager.application.filemanager.dto.FeFileShareDTO;
import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileAuth;
import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileLibrary;
import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileShare;
import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileShareUser;
import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileUserRecord;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileAuthRepository;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileManagerRepository;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileShareRepository;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileShareUserRepository;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileUserRecordRepository;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.FeFileManagerAuthPO;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.FeFileManagerSharePO;
import org.flowengine.notice.application.service.SysNoticeChannelService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 20260401-文件权限与分享服务
 * 高性能拆分：按业务域拆分Service，单类≤300行，单方法≤30行
 * 
 * 20260904-DDD整改：使用 Repository 接口替代直接依赖 Mapper
 * 20260909-chenweihua-统一异常处理：使用ServiceException替代IllegalArgumentException
 */
@Slf4j
@Service
public class FeFileAuthShareService {

    /**
     * 20261110-chenweihua：文件分享通知的模块/功能编码。
     * <p>沿用「9999 系统消息」——通知中心「系统消息」页签能收到，列表 LEFT JOIN 模块表取名字，
     * 不额外注册模块行，也就不会给通知中心多冒出一个空页签。</p>
     */
    private static final String NOTICE_MODULE_CODE = "9999";
    private static final String NOTICE_FUNCTION_CODE = "9999";

    private final FileAuthRepository authRepository;
    private final FileManagerRepository fileManagerRepository;
    private final FileShareRepository shareRepository;
    private final FileShareUserRepository shareUserRepository;
    private final FileUserRecordRepository userRecordRepository;
    private final SysNoticeChannelService noticeChannelService;

    public FeFileAuthShareService(FileAuthRepository authRepository,
                                  FileManagerRepository fileManagerRepository,
                                  FileShareRepository shareRepository,
                                  FileShareUserRepository shareUserRepository,
                                  FileUserRecordRepository userRecordRepository,
                                  SysNoticeChannelService noticeChannelService) {
        this.authRepository = authRepository;
        this.fileManagerRepository = fileManagerRepository;
        this.shareRepository = shareRepository;
        this.shareUserRepository = shareUserRepository;
        this.userRecordRepository = userRecordRepository;
        this.noticeChannelService = noticeChannelService;
    }

    private static final DateTimeFormatter DT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    // ==================== 文件权限 ====================

    /**
     * 20260401-查询文件权限列表
     * ✅ 20260910-完善：使用FileAuth领域对象查询权限
     */
    public List<FeFileManagerAuthPO> findFileAuths(Long fileId) {
        List<FileAuth> auths = authRepository.findByFileId(fileId);
        
        // 转换为PO对象
        return auths.stream()
            .map(this::convertToPO)
            .collect(Collectors.toList());
    }

    /**
     * FileAuth领域对象转PO对象
     */
    private FeFileManagerAuthPO convertToPO(FileAuth auth) {
        FeFileManagerAuthPO po = new FeFileManagerAuthPO();
        po.setId(auth.getId());
        po.setFileId(auth.getFileId());
        po.setAuthType(auth.getAuthType());
        po.setAuthObjId(auth.getAuthObjId());
        po.setAuthObjName(auth.getAuthObjName());
        po.setAuthObjType(auth.getAuthObjType());
        po.setReadAuth(auth.getReadAuth());
        po.setDownAuth(auth.getDownAuth());
        po.setEditAuth(auth.getEditAuth());
        po.setDelAuth(auth.getDelAuth());
        po.setCreateAuth(auth.getCreateAuth());
        po.setOwnerAuth(auth.getOwnerAuth());
        po.setLoggerAuth(auth.getLoggerAuth());
        po.setInheritFlag(auth.getInheritFlag());
        po.setTenantCode(auth.getTenantCode());
        po.setCreateBy(auth.getCreateBy());
        po.setCreateTime(auth.getCreateTime());
        po.setUpdateBy(auth.getUpdateBy());
        po.setUpdateTime(auth.getUpdateTime());
        po.setVersion(auth.getVersion());
        return po;
    }

    /**
     * 20260401-检查用户在文件上的权限
     * ✅ 20260910-完善：使用FileAuth领域对象检查权限
     */
    public Map<String, String> checkFileAuth(Long fileId, String userId) {
        // 查询用户权限
        java.util.Optional<FileAuth> userAuth = authRepository.findUserAuth(fileId, userId, FileAuth.AUTH_TYPE_USER);
        
        Map<String, String> result = new HashMap<>();
        
        if (userAuth.isPresent()) {
            FileAuth auth = userAuth.get();
            result.put("read", auth.getReadAuth());
            result.put("down", auth.getDownAuth());
            result.put("edit", auth.getEditAuth());
            result.put("del", auth.getDelAuth());
            result.put("create", auth.getCreateAuth());
            result.put("owner", auth.getOwnerAuth());
        } else {
            // 默认无权限
            result.put("read", "0");
            result.put("down", "0");
            result.put("edit", "0");
            result.put("del", "0");
            result.put("create", "0");
            result.put("owner", "0");
        }
        
        return result;
    }

    /**
     * 20261005-chenweihua-P0-3 下载越权校验：判断指定用户能否下载该文件。
     * 放行条件（任一满足即允许）：
     *   1) 文件所有者（fe_file_manager.create_by = 当前用户）；
     *   2) 该文件存在指向当前用户的授权（user 类型且 down/read 授权位为 1，
     *      或 owner 授权位为 1）；
     *   3) 存在未删除且未过期的有效分享，且当前用户在该分享的接收人名单
     *      （fe_file_manager_share_user）中。
     *      口令分享不在这里放开：下载前须先通过 /share/get 的口令校验。
     * 以上任一不满足即拒绝，杜绝任意 fileId 越权下载。
     */
    public boolean canDownload(Long fileId, String userId) {
        var fileOpt = fileManagerRepository.findById(fileId);
        if (fileOpt.isEmpty()) {
            return false;
        }

        // 1) 文件所有者
        String fileOwner = String.valueOf(fileOpt.get().getCreateBy());
        if (userId.equals(fileOwner)) {
            return true;
        }

        // 2) 显式授权（user 授权 + owner 授权位）
        java.util.List<FileAuth> auths = authRepository.findByFileId(fileId);
        for (FileAuth auth : auths) {
            if (FileAuth.AUTH_TYPE_OWNER.equals(auth.getAuthType())
                    && "1".equals(auth.getOwnerAuth())
                    && userId.equals(auth.getAuthObjId())) {
                return true;
            }
            if (FileAuth.AUTH_TYPE_USER.equals(auth.getAuthType())
                    && userId.equals(auth.getAuthObjId())
                    && ("1".equals(auth.getDownAuth()) || "1".equals(auth.getReadAuth()))) {
                return true;
            }
        }

        // 3) 有效分享（single file_id 或批量 file_ids 均覆盖）
        // 20261111-chenweihua：原来这里比的是 "public" / "specific" 两个单词，可库里 share_type
        // 是 char(1)，存的只有 '1'/'2' 这类字典码，两个分支一次都没命中过 —— 结果是
        // 「定向分享」的接收人连预览都打不开（预览取字节走的正是本方法的鉴权）。
        // 改为只认分享明细：这份有效分享里有当前用户，就放行；口令分享仍要先过
        // /share/get 的口令校验，本方法不放开。
        for (FileShare share : shareRepository.findSharesContainingFile(fileId)) {
            if (!share.isValid()) {
                continue;
            }
            if (shareUserRepository.findByUserAndShare(share.getId(), userId).isPresent()) {
                return true;
            }
        }

        return false;
    }

    /**
     * 20261025-chenweihua-新增：判断指定用户能否编辑该文件。
     *
     * <p>与 {@link #canDownload} 同构，区别是判定 edit 授权位。放行条件（任一满足即允许）：</p>
     * <ol>
     *   <li>文件所有者（fe_file_manager.create_by = 当前用户）；</li>
     *   <li>该文件存在指向当前用户的授权，且 owner 授权位或 edit 授权位为 1。</li>
     * </ol>
     *
     * <p><b>为什么分享链接不放行编辑</b>：分享（public / specific）授予的是「看」与「下载」，
     * 不是「改」。若分享也能编辑，拿到链接的人就能改文档，等于把编辑权公开出去。
     * 需要授权别人编辑时走显式授权（editAuth）。</p>
     *
     * <p><b>为什么不放行「读」权限位</b>：能读不等于能改，把 read 当编辑放行会让
     * 一次「只读授权」变成「可改文件」，是权限提升。</p>
     *
     * @param fileId  文件 ID
     * @param userId  当前用户 ID
     * @param isAdmin 是否管理员（管理员放行，与既有 Office 打开接口口径一致）
     * @return 允许编辑返回 true
     */
    public boolean canEdit(Long fileId, String userId, boolean isAdmin) {
        if (isAdmin) {
            return true;
        }
        if (fileId == null || userId == null || userId.isEmpty()) {
            return false;
        }

        var fileOpt = fileManagerRepository.findById(fileId);
        if (fileOpt.isEmpty()) {
            return false;
        }

        // 1) 文件所有者
        String fileOwner = String.valueOf(fileOpt.get().getCreateBy());
        if (userId.equals(fileOwner)) {
            return true;
        }

        // 2) 显式授权（owner 授权位 或 edit 授权位）
        List<FileAuth> auths = authRepository.findByFileId(fileId);
        for (FileAuth auth : auths) {
            if (!userId.equals(auth.getAuthObjId())) {
                continue;
            }
            if (FileAuth.AUTH_TYPE_OWNER.equals(auth.getAuthType()) && auth.isOwner()) {
                return true;
            }
            if (FileAuth.AUTH_TYPE_USER.equals(auth.getAuthType()) && auth.hasEditAuth()) {
                return true;
            }
        }

        return false;
    }

    /**
     * 20260401-授权文件权限
     * ✅ 20260910-完善：使用FileAuth领域对象授权
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean grantFileAuth(Long fileId, List<FeFileAuthGrantDTO> grants, String userId) {
        if (grants == null || grants.isEmpty()) {
            return true;
        }

        // 20261005-chenweihua-P0-5 前置校验：仅文件所有者（或已持有 owner 权限位=1 的用户）可重写权限，
        //   杜绝任意登录用户通过 /auth/grant 修改他人文件授权实现权限无限提升。
        requireOwner(fileId, userId);

        // 先删除现有权限
        authRepository.deleteByFileId(fileId);
        
        // 转换为领域对象并批量插入
        List<FileAuth> authList = grants.stream()
            .map(grant -> createAuthFromGrant(fileId, grant, userId))
            .collect(Collectors.toList());
        
        int insertedCount = authRepository.insertBatch(authList);
        log.info("授权文件权限成功: fileId={}, grantCount={}, insertedCount={}", 
            fileId, grants.size(), insertedCount);
        
        return insertedCount > 0;
    }

    /**
     * 20261005-chenweihua-P0-5 归属断言：授权前必须确认操作者是文件所有者，
     *   或该文件对操作者已存在 owner 权限记录（owner 授权位=1）。
     *   文件不存在或未持有 owner 权限时抛 ServiceException，防止越权授权（权限提升）。
     */
    private void requireOwner(Long fileId, String userId) {
        if (userId == null || fileId == null) {
            throw new ServiceException("参数异常");
        }
        var file = fileManagerRepository.findById(fileId);
        if (file.isPresent()
                && userId.equals(String.valueOf(file.get().getCreateBy()))) {
            return;
        }
        if (file.isEmpty()) {
            throw new ServiceException("无权操作该文件");
        }
        boolean hasOwnerAuth = authRepository.findByFileId(fileId).stream()
            .anyMatch(a -> org.flowengine.filemanager.domain.model.filemanager.aggregate.FileAuth.AUTH_TYPE_OWNER
                    .equals(a.getAuthType())
                && "1".equals(a.getOwnerAuth())
                && userId.equals(String.valueOf(a.getAuthObjId())));
        if (!hasOwnerAuth) {
            throw new ServiceException("无权操作该文件");
        }
    }

    /**
     * 从授权DTO创建FileAuth领域对象
     */
    private FileAuth createAuthFromGrant(Long fileId, FeFileAuthGrantDTO grant, String userId) {
        return FileAuth.builder()
            .fileId(fileId)
            .authType(grant.getAuthObjType() != null ? grant.getAuthObjType() : FileAuth.AUTH_TYPE_USER)
            .authObjId(grant.getAuthObjId())
            .authObjName(grant.getAuthObjName())
            .authObjType(grant.getAuthObjType())
            .readAuth(grant.getReadAuth())
            .downAuth(grant.getDownAuth())
            .editAuth(grant.getEditAuth())
            .delAuth(grant.getDelAuth())
            .createAuth(grant.getCreateAuth())
            .ownerAuth(grant.getOwnerAuth())
            .loggerAuth("0")
            .inheritFlag("0")
            .createBy(userId)
            .createTime(LocalDateTime.now())
            .updateBy(userId)
            .updateTime(LocalDateTime.now())
            .build();
    }

    // ==================== 文件分享 ====================

    /**
     * 20260401-创建文件分享
     * 开发时间：2026-09-10
     * 作者：chenweihua
     * 说明：持久化分享记录；若指定分享用户则批量写入分享用户关联
     */
    @Transactional(rollbackFor = Exception.class)
    public String createShare(FeFileShareDTO dto, String userId) {
        if (dto == null) {
            throw new ServiceException("分享参数不能为空");
        }
        if (dto.getFileId() == null && (dto.getFileIds() == null || dto.getFileIds().isEmpty())) {
            throw new ServiceException("文件ID不能为空");
        }

        String fileIdsStr = (dto.getFileIds() != null && !dto.getFileIds().isEmpty())
            ? dto.getFileIds().stream().map(String::valueOf).collect(Collectors.joining(","))
            : null;

        LocalDateTime effectiveTime = parseDateTime(dto.getEffectiveTime());
        LocalDateTime expireTime = parseDateTime(dto.getExpireTime());
        String shareCode = shareRepository.generateUniqueShareCode();

        // 20261005-chenweihua-P0-7：分享口令改为 BCrypt 哈希存储（varchar(64) 足够容纳 60 字符 bcrypt），
        //   杜绝明文口令泄露；空口令保持空串，校验侧对空值直接放行（见 getShare）。
        String sharePassword = (dto.getPassword() == null || dto.getPassword().isEmpty())
            ? ""
            : cn.hutool.crypto.digest.BCrypt.hashpw(dto.getPassword());

        FileShare share = FileShare.builder()
            .shareCode(shareCode)
            .fileId(dto.getFileId())
            .fileIds(fileIdsStr)
            .shareType(dto.getShareType())
            .shareRange(dto.getShareRange())
            .password(sharePassword)
            .effectiveTime(effectiveTime)
            .expireTime(expireTime)
            .btnDown(dto.getBtnDown())
            .btnEdit(dto.getBtnEdit())
            .btnSaveas(dto.getBtnSaveas())
            .viewCount(0)
            .delFlag("0")
            .createBy(userId)
            .createTime(LocalDateTime.now())
            .tenantCode("")
            .build();

        FileShare savedShare = shareRepository.save(share);

        if (dto.getShareUsers() != null && !dto.getShareUsers().isEmpty()) {
            List<FileShareUser> shareUsers = dto.getShareUsers().stream()
                .map(u -> FileShareUser.builder()
                    .shareId(savedShare.getId())
                    .shareCode(shareCode)
                    .userId(u.getUserId())
                    .userName(u.getUserName())
                    .userType(u.getUserType() != null ? u.getUserType() : "user")
                    .readFlag("0")
                    .build())
                .collect(Collectors.toList());
            shareUserRepository.insertBatch(shareUsers);
        }

        log.info("创建文件分享成功: shareCode={}, fileId={}, userId={}", shareCode, dto.getFileId(), userId);
        return shareCode;
    }

    /**
     * 20260401-查询分享详情（通过分享码）
     * 开发时间：2026-09-10
     * 作者：chenweihua
     * 说明：按分享码查询有效分享并转换为 PO 返回
     */
    public FeFileManagerSharePO findShareByCode(String shareCode) {
        return shareRepository.findByShareCode(shareCode)
            .map(this::convertShareToPO)
            .orElse(null);
    }

    /**
     * 20260401-查询分享的文件列表
     * 开发时间：2026-09-10
     * 作者：chenweihua
     * 说明：增加浏览次数后返回分享关联文件
     */
    public List<Map<String, Object>> findShareFiles(String shareCode) {
        shareRepository.incrementViewCount(shareCode);
        return shareRepository.selectShareFiles(shareCode);
    }

    /**
     * 20260401-查询我发起的分享
     * 开发时间：2026-09-10
     * 作者：chenweihua
     */
    public Map<String, Object> findMyShareList(String userId, int pageNo, int pageSize) {
        int offset = (pageNo - 1) * pageSize;
        List<Map<String, Object>> list = shareRepository.selectMyShareList(userId, offset, pageSize);
        // 20261019-安全整改：不向列表输出口令。
        // 20261005 的同类修复（见 findMyShareListForOld / findToMeShareListForOld）
        // 只覆盖了 *ForOld —— 那两个方法用显式字段白名单重建 Map，顺带就漏掉了口令；
        // 而本方法与 findToMeShareList 是**直接返回 SQL 查出的原始 Map**，
        // 而 SQL（FeFileManagerShareMapper.xml）里 SELECT 了 s.password，于是口令被原样吐出。
        // 后果：findMyShareList 服务于「我创建的分享」（创建者本人，危害较低），
        // 但 findToMeShareList 服务于「发给我的分享」——
        // **接收方无需输入任何口令，调一次列表接口就能拿到所有发给他/她的分享的提取口令**，
        // 提取口令形同虚设。影响端点：/fe/file/share-legacy/toMe、
        // /admin/file_manager/private/getToMeShare、/admin/file_manager/private/getMeShareFile、
        // /fe/file/...（FeFileShareToUserController）。
        // 采用「保留键、置空值」而非删列：不改 SQL、不改签名，JSON 结构不变，UI 不受影响；
        // 全仓无任何消费方读取该字段的值（唯一 get("password") 在 SSO 登录体，不在此链路）。
        list.forEach(item -> item.put("password", null));
        Map<String, Object> result = new HashMap<>();
        result.put("list", list);
        result.put("pageNo", pageNo);
        result.put("pageSize", pageSize);
        return result;
    }

    /**
     * 20260401-查询发给我的分享
     * 开发时间：2026-09-10
     * 作者：chenweihua
     * 说明：20261005-chenweihua 补充 unReadCount / hasUnRead。
     * 原先只返回 list/pageNo/pageSize，前端拿不到真实未读数，只能退化为按
     * list.size() 估算，翻页即错。这里由独立 count 提供全量未读条数，
     * 口径与 markRead 的置位方向一致（read_flag='0' 为未读）。
     */
    public Map<String, Object> findToMeShareList(String userId, int pageNo, int pageSize) {
        int offset = (pageNo - 1) * pageSize;
        List<Map<String, Object>> list = shareRepository.selectToMeShareList(userId, offset, pageSize);
        // 20261019-安全整改：与 findMyShareList 同因同解，见该方法注释。
        // 本方法危害更高——它是「发给我的分享」，接收方无需输入任何口令即可读到提取口令。
        list.forEach(item -> item.put("password", null));
        long unReadCount = shareRepository.countUnReadToMeShare(userId);
        Map<String, Object> result = new HashMap<>();
        result.put("list", list);
        result.put("pageNo", pageNo);
        result.put("pageSize", pageSize);
        result.put("unReadCount", unReadCount);
        result.put("hasUnRead", unReadCount > 0);
        return result;
    }

    /**
     * 20260401-标记分享已读
     * 开发时间：2026-09-10
     * 作者：chenweihua
     */
    public boolean markShareRead(Long shareId, String userId) {
        return shareUserRepository.markRead(shareId, userId) > 0;
    }

    /**
     * 20260401-删除分享
     * 开发时间：2026-09-10
     * 作者：chenweihua
     * 说明：先删分享用户关联，再逻辑删除分享主记录
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteShare(String shareCode, String userId) {
        var share = shareRepository.findByShareCode(shareCode);
        if (share.isEmpty()) {
            return false;
        }
        // ✅ R2-C 审计 C-09：仅分享创建本人可删除分享，杜绝按 shareCode 删除他人分享
        String owner = share.get().getCreateBy();
        if (owner != null && !owner.equals(userId)) {
            throw new ServiceException("无权删除该分享");
        }
        shareUserRepository.deleteByShareId(share.get().getId());
        return shareRepository.deleteByShareCode(shareCode) > 0;
    }

    // ==================== 分享给指定用户 ====================

    /**
     * 20260428-分享文件给指定用户
     * 开发时间：2026-09-10
     * 作者：chenweihua
     * 说明：创建定向分享并写入目标用户关联
     */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> shareToUsers(Long fileId, List<Long> userIds, Integer permission,
                                           String operatorUserId, String operatorUserName) {
        if (fileId == null) {
            throw new ServiceException("文件ID不能为空");
        }
        if (userIds == null || userIds.isEmpty()) {
            throw new ServiceException("用户ID列表不能为空");
        }
        if (permission == null) {
            permission = 1;
        }

        String shareCode = shareRepository.generateUniqueShareCode();
        String btnDown = permission >= 2 ? "1" : "0";
        String btnEdit = permission >= 3 ? "1" : "0";
        String btnSaveas = permission >= 2 ? "1" : "0";

        FileShare share = FileShare.builder()
            .shareCode(shareCode)
            .fileId(fileId)
            // 20261111-chenweihua：share_type / share_range 在库里都是 char(1)，原先写
            // "specific" 这种单词串，PostgreSQL 直接报 value too long for type character(1)，
            // 整条分享连带回滚，前端只看到一句「分享失败」。取值按建表既有字典走：'1' = 站内分享，
            // 与链接分享（FeFileShareDTO 默认 '1'/'1'）、库里现存数据口径一致；
            // 「定向给了哪几个人」由明细表 fe_file_manager_share_user 表达，不靠这两个类型位区分。
            .shareType("1")
            .shareRange("1")
            .btnDown(btnDown)
            .btnEdit(btnEdit)
            .btnSaveas(btnSaveas)
            .viewCount(0)
            .delFlag("0")
            .createBy(operatorUserId)
            .createTime(LocalDateTime.now())
            .tenantCode("")
            .build();
        FileShare saved = shareRepository.save(share);

        List<FileShareUser> shareUsers = new ArrayList<>(userIds.size());
        for (Long targetUserId : userIds) {
            shareUsers.add(FileShareUser.builder()
                .shareId(saved.getId())
                .shareCode(shareCode)
                .userId(String.valueOf(targetUserId))
                .userType("user")
                .readFlag("0")
                .build());
        }
        shareUserRepository.insertBatch(shareUsers);

        log.info("[分享给用户] 成功: shareCode={}, fileId={}, userCount={}", shareCode, fileId, userIds.size());
        Map<String, Object> result = new HashMap<>();
        result.put("shareCode", shareCode);
        result.put("fileId", fileId);
        result.put("userCount", userIds.size());
        result.put("permission", permission);
        result.put("createTime", LocalDateTime.now());
        return result;
    }

    // ==================== j系统API兼容 (20260604-100%对齐) ====================

    /**
     * ✅ 20260604-100%对齐：查询我发起的分享（返回j系统格式）
     * 开发时间：2026-09-10
     * 作者：chenweihua
     */
    public Map<String, Object> findMyShareListForOld(String userId) {
        List<Map<String, Object>> rawList = shareRepository.selectMyShareList(userId, 0, 100);
        List<Map<String, Object>> fileDatas = rawList.stream().map(item -> {
            Map<String, Object> wrapper = new HashMap<>();
            Map<String, Object> fileManager = new HashMap<>();
            fileManager.put("id", item.get("file_id"));
            fileManager.put("fileName", item.get("share_name"));
            fileManager.put("fileType", item.get("share_type_icon"));
            fileManager.put("shareCode", item.get("share_code"));
            fileManager.put("shareType", item.get("share_type"));
            fileManager.put("shareRange", item.get("share_range"));
            fileManager.put("shareName", item.get("share_name"));
            fileManager.put("shareTypeIcon", item.get("share_type_icon"));
            // ✅ 20261005-陈伟华：不向列表输出口令（BCrypt 哈希也会被离线爆破；前端仅创建时输入口令，不读取）
            fileManager.put("effectiveTime", item.get("effective_time"));
            fileManager.put("expireTime", item.get("expire_time"));
            fileManager.put("btnDown", item.get("btn_down"));
            fileManager.put("btnEdit", item.get("btn_edit"));
            fileManager.put("btnSaveas", item.get("btn_saveas"));
            fileManager.put("viewCount", item.get("view_count"));
            fileManager.put("createBy", item.get("create_by"));
            fileManager.put("createTime", item.get("create_time"));
            wrapper.put("fileManager", fileManager);
            return wrapper;
        }).toList();
        return Map.of("fileDatas", fileDatas);
    }

    /**
     * ✅ 20260604-100%对齐：查询发给我的分享（返回j系统格式）
     * 开发时间：2026-09-10
     * 作者：chenweihua
     */
    public Map<String, Object> findToMeShareListForOld(String userId) {
        List<Map<String, Object>> rawList = shareRepository.selectToMeShareList(userId, 0, 100);
        List<Map<String, Object>> fileDatas = rawList.stream().map(item -> {
            Map<String, Object> wrapper = new HashMap<>();
            String fileType = (String) item.get("share_type_icon");
            wrapper.put("shareFileType", "folder".equals(fileType) ? "dir" : "file");
            wrapper.put("readFlag", item.get("read_flag"));

            Map<String, Object> fileManager = new HashMap<>();
            fileManager.put("id", item.get("file_id"));
            fileManager.put("fileName", item.get("share_name"));
            fileManager.put("fileType", item.get("share_type_icon"));
            fileManager.put("shareCode", item.get("share_code"));
            fileManager.put("shareId", item.get("id"));
            fileManager.put("shareType", item.get("share_type"));
            fileManager.put("shareRange", item.get("share_range"));
            fileManager.put("shareName", item.get("share_name"));
            fileManager.put("shareTypeIcon", item.get("share_type_icon"));
            // ✅ 20261005-陈伟华：不向列表输出口令（同 findMyShareListForOld）
            fileManager.put("effectiveTime", item.get("effective_time"));
            fileManager.put("expireTime", item.get("expire_time"));
            fileManager.put("btnDown", item.get("btn_down"));
            fileManager.put("btnEdit", item.get("btn_edit"));
            fileManager.put("btnSaveas", item.get("btn_saveas"));
            fileManager.put("viewCount", item.get("view_count"));
            fileManager.put("createBy", item.get("create_by"));
            fileManager.put("createTime", item.get("create_time"));
            fileManager.put("fromUserName", item.get("from_user_name"));
            wrapper.put("fileManager", fileManager);
            return wrapper;
        }).toList();

        boolean hasUnRead = rawList.stream().anyMatch(item -> "0".equals(String.valueOf(item.get("read_flag"))));
        return Map.of("fileDatas", fileDatas, "hasUnRead", hasUnRead);
    }

    /**
     * ✅ 20260604-100%对齐：分享文件给指定用户（j系统参数格式）
     * 开发时间：2026-09-10
     * 作者：chenweihua
     */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> shareToUsersForOld(Long fileId, List<Long> userIds,
                                                   String pcAccessUrl, String appAccessUrl,
                                                   String operatorUserId, String operatorUserName) {
        Map<String, Object> shareResult = shareToUsers(fileId, userIds, 2, operatorUserId, operatorUserName);
        // 20261110-chenweihua：分享成功给每个接收人发一条消息（通知中心 + IM），
        // 接收人点消息可直接跳到文件管理的「分享给我的」
        sendShareNoticeToUsers(fileId, userIds, operatorUserId, operatorUserName);
        Map<String, Object> result = new HashMap<>();
        result.put("code", "0");
        result.put("message", "文件分享成功");
        result.put("shareCode", shareResult.get("shareCode"));
        result.put("pcAccessUrl", pcAccessUrl);
        result.put("appAccessUrl", appAccessUrl);
        return result;
    }

    /**
     * 20261110-chenweihua：给分享接收人发通知。
     *
     * <p>要点：</p>
     * <ol>
     *   <li>挂在 afterCommit 上执行——分享事务回滚时不能留下「已经收到分享」的假消息；</li>
     *   <li>逐个接收人单独兜底，某个人发送失败不影响其他人；</li>
     *   <li>文案和跳转地址在注册回调前算好，回调阶段不再依赖请求上下文。</li>
     * </ol>
     */
    private void sendShareNoticeToUsers(Long fileId, List<Long> userIds,
                                        String operatorUserId, String operatorUserName) {
        if (userIds == null || userIds.isEmpty()) {
            return;
        }
        String fileName = fileManagerRepository.findById(fileId)
            .map(FileLibrary::getFileName)
            .filter(name -> name != null && !name.isBlank())
            .orElse("文件");
        String operator = operatorUserName == null || operatorUserName.isBlank() ? "有用户" : operatorUserName;
        String content = operator + "把「" + fileName + "」分享给你，请查收。";
        // 文件管理页新增 menu=share-to-me 入参，落地后直接切到「分享给我的」
        String contentUrl = "/filemanager/filemanager?menu=share-to-me";

        Runnable dispatch = () -> {
            for (Long userId : userIds) {
                if (userId == null) {
                    continue;
                }
                try {
                    noticeChannelService.send(content, contentUrl, String.valueOf(userId), operatorUserId,
                        NOTICE_MODULE_CODE, NOTICE_FUNCTION_CODE, fileName);
                } catch (Exception e) {
                    // 通知失败不影响分享结果，只留痕便于排查
                    log.warn("[文件分享] 通知发送失败: fileId={}, userId={}, err={}", fileId, userId, e.getMessage());
                }
            }
        };
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    dispatch.run();
                }
            });
        } else {
            dispatch.run();
        }
    }

    /**
     * 20260428-查询分享的用户列表
     * 开发时间：2026-09-10
     * 作者：chenweihua
     */
    public List<Map<String, Object>> findShareUsers(Long shareId) {
        return shareUserRepository.findByShareId(shareId).stream().map(u -> {
            Map<String, Object> map = new HashMap<>();
            map.put("id", u.getId());
            map.put("shareId", u.getShareId());
            map.put("shareCode", u.getShareCode());
            map.put("userId", u.getUserId());
            map.put("userName", u.getUserName());
            map.put("userType", u.getUserType());
            map.put("readFlag", u.getReadFlag());
            return map;
        }).collect(Collectors.toList());
    }

    // ==================== 清理无效分享 ====================

    /**
     * 20260603-删除无效分享
     * 开发时间：2026-09-10
     * 作者：chenweihua
     * 说明：先清理分享用户关联，再清理过期/文件已删的分享主记录
     */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> deleteInvalidShares() {
        log.info("[清理无效分享] 开始执行...");

        int shareUserCount = shareUserRepository.deleteByExpiredShares()
            + shareUserRepository.deleteByFileNotExistsShares();
        int expiredCount = shareRepository.cleanExpired();
        int fileNotExistsCount = shareRepository.deleteByFileNotExists();

        Map<String, Object> result = new HashMap<>();
        result.put("expiredCount", expiredCount);
        result.put("fileNotExistsCount", fileNotExistsCount);
        result.put("totalCount", expiredCount + fileNotExistsCount);
        result.put("shareUserCount", shareUserCount);
        result.put("success", true);

        log.info("[清理无效分享] 执行完成: {}", result);
        return result;
    }

    /**
     * 20260603-统计无效分享数量
     * 开发时间：2026-09-10
     * 作者：chenweihua
     */
    public Map<String, Object> countInvalidShares() {
        int expiredCount = shareRepository.countExpired();
        int fileNotExistsCount = shareRepository.countByFileNotExists();
        return Map.of(
            "expiredCount", expiredCount,
            "fileNotExistsCount", fileNotExistsCount,
            "totalInvalidCount", expiredCount + fileNotExistsCount
        );
    }

    // ==================== 收藏功能 ====================

    private static final int RECORD_TYPE_FAVORITE = 3;

    /**
     * 20260407-切换收藏状态
     * 开发时间：2026-09-10
     * 作者：chenweihua
     * 说明：type=1 收藏，type=2 取消收藏
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean toggleFavorite(String userId, Long fileId, int type) {
        boolean exists = userRecordRepository.existsByUserAndFileAndType(userId, fileId, RECORD_TYPE_FAVORITE);
        if (type == 1) {
            if (exists) {
                return true;
            }
            var file = fileManagerRepository.findById(fileId);
            if (file.isEmpty()) {
                return false;
            }
            var fileLibrary = file.get();
            FileUserRecord record = FileUserRecord.builder()
                .userId(userId)
                .fileId(fileId)
                .fileName(fileLibrary.getFileName())
                .fileType(fileLibrary.getFileType())
                .type(RECORD_TYPE_FAVORITE)
                .createTime(LocalDateTime.now())
                .updateTime(LocalDateTime.now())
                .build();
            userRecordRepository.save(record);
        } else {
            if (!exists) {
                return true;
            }
            userRecordRepository.deleteByUserAndFileAndType(userId, fileId, RECORD_TYPE_FAVORITE);
        }
        return true;
    }

    /**
     * 20260407-检查文件是否已收藏
     */
    public boolean isFavorited(String userId, Long fileId) {
        return userRecordRepository.existsByUserAndFileAndType(userId, fileId, RECORD_TYPE_FAVORITE);
    }

    /**
     * 20260407-获取收藏文件ID列表
     */
    public List<Long> getFavoriteFileIds(String userId) {
        return userRecordRepository.findFavoriteFileIdsByUserId(userId);
    }

    // ==================== 辅助方法 ====================

    /**
     * 20260910-chenweihua-解析日期时间字符串
     */
    private LocalDateTime parseDateTime(String value) {
        if (value == null || value.isEmpty()) {
            return null;
        }
        return LocalDateTime.parse(value, DT);
    }

    /**
     * 20260910-chenweihua-FileShare 转 FeFileManagerSharePO
     */
    private FeFileManagerSharePO convertShareToPO(FileShare share) {
        FeFileManagerSharePO po = new FeFileManagerSharePO();
        po.setId(share.getId());
        po.setShareCode(share.getShareCode());
        po.setFileId(share.getFileId());
        po.setFileIds(share.getFileIds());
        po.setShareType(share.getShareType());
        po.setShareRange(share.getShareRange());
        po.setPassword(share.getPassword());
        po.setEffectiveTime(share.getEffectiveTime());
        po.setExpireTime(share.getExpireTime());
        po.setBtnDown(share.getBtnDown());
        po.setBtnEdit(share.getBtnEdit());
        po.setBtnSaveas(share.getBtnSaveas());
        po.setViewCount(share.getViewCount());
        po.setDelFlag(share.getDelFlag());
        po.setCreateBy(share.getCreateBy());
        po.setCreateTime(share.getCreateTime());
        po.setTenantCode(share.getTenantCode());
        return po;
    }
}
