package org.flowengine.filemanager.application.filemanager.service;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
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

    /**
     * 20261111-chenweihua：分享类型字典码（fe_file_manager_share.share_type，char(1)）。
     * <p>1=企业内部成员分享，2=外部免登录分享。免登录接口只认 2 ——
     * 内部分享的接收人是按用户指定的，必须登录才能看到，不能让拿到分享码的人匿名访问。</p>
     */
    private static final String SHARE_TYPE_EXTERNAL = "2";
    /** 操作开关取值：分享记录里的 btn_* 均以 '0'/'1' 字符串存储 */
    private static final String SWITCH_ON = "1";
    /**
     * 目录的类型值：新数据存 'folder'，旧系统遗留 'dir'，两种都要认
     * （与前端 isFolderItem 的口径保持一致，避免出现「匿名页把目录当文件下载」）。
     */
    private static final List<String> FOLDER_TYPES = List.of("dir", "folder");
    /** 匿名分享向下展开的最大层级：超过即视为数据异常（父子环/脏数据），直接拒绝而不是继续查库 */
    private static final int ANON_MAX_DEPTH = 32;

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
     * 20261115-chenweihua：P1-09 批量查询当前用户在多个文件上的权限位（一次 DB 查询，消除列表 N+1）。
     * 返回 fileId -> {read/down/edit/del/create/owner}（'1'/'0'），与 checkFileAuth 单文件口径一致；
     * 无显式授权的文件返回全 0（前端按既有 pageAuth 兜底语义处理）。
     */
    public Map<Long, Map<String, String>> checkFileAuthBatch(java.util.List<Long> fileIds, String userId) {
        Map<Long, Map<String, String>> result = new HashMap<>();
        if (fileIds == null || fileIds.isEmpty()) {
            return result;
        }
        // 去重，避免重复 ID 浪费
        java.util.List<Long> distinctIds = fileIds.stream().distinct().collect(Collectors.toList());
        java.util.List<FileAuth> auths = authRepository.findUserAuthsByFileIds(distinctIds, userId, FileAuth.AUTH_TYPE_USER);
        Map<Long, FileAuth> authByFile = new HashMap<>();
        for (FileAuth auth : auths) {
            authByFile.putIfAbsent(auth.getFileId(), auth);
        }
        for (Long fileId : distinctIds) {
            Map<String, String> bits = new HashMap<>();
            FileAuth auth = authByFile.get(fileId);
            if (auth != null) {
                bits.put("read", auth.getReadAuth());
                bits.put("down", auth.getDownAuth());
                bits.put("edit", auth.getEditAuth());
                bits.put("del", auth.getDelAuth());
                bits.put("create", auth.getCreateAuth());
                bits.put("owner", auth.getOwnerAuth());
            } else {
                bits.put("read", "0");
                bits.put("down", "0");
                bits.put("edit", "0");
                bits.put("del", "0");
                bits.put("create", "0");
                bits.put("owner", "0");
            }
            result.put(fileId, bits);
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

        // 2) 显式授权（user/owner/role/dept 主体，down 或 read 授权位）
        // 20261115-chenweihua：P0-06 原实现只认 owner+user，授给部门/角色的下载权在下载/预览链路不生效，
        // 与 getUserFinalPermissions 口径分裂。现统一按主体匹配（含 role/dept），消除分裂。
        String[] roleDept = currentRoleAndDept();
        java.util.List<FileAuth> auths = authRepository.findByFileId(fileId);
        for (FileAuth auth : auths) {
            if (!subjectMatches(auth, userId, roleDept[0], roleDept[1])) {
                continue;
            }
            if (FileAuth.AUTH_TYPE_OWNER.equals(auth.getAuthType()) && "1".equals(auth.getOwnerAuth())) {
                return true;
            }
            if ("1".equals(auth.getDownAuth()) || "1".equals(auth.getReadAuth())) {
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

        // 2) 显式授权（owner 授权位 或 edit 授权位，主体含 user/role/dept）
        // 20261115-chenweihua：P0-06 与 canDownload 同口径，纳入 role/dept 主体，消除权限评估分裂
        String[] roleDept = currentRoleAndDept();
        List<FileAuth> auths = authRepository.findByFileId(fileId);
        for (FileAuth auth : auths) {
            if (!subjectMatches(auth, userId, roleDept[0], roleDept[1])) {
                continue;
            }
            if (FileAuth.AUTH_TYPE_OWNER.equals(auth.getAuthType()) && auth.isOwner()) {
                return true;
            }
            if (auth.hasEditAuth()) {
                return true;
            }
        }

        return false;
    }

    /**
     * 20261115-chenweihua：P0-06 授权主体匹配。
     * user/owner 主体按 userId 匹配；role/dept 主体按当前登录态的角色/部门匹配。
     * 级别类主体（userGrade/deptGrade/companyGrade）此处不评估——与 getUserFinalPermissions
     * 的既有调用口径一致（FileAuthController 传 null 级别），避免引入登录态未提供的维度。
     */
    private boolean subjectMatches(FileAuth auth, String userId, String roleId, String deptId) {
        String type = auth.getAuthType();
        String objId = auth.getAuthObjId();
        if (FileAuth.AUTH_TYPE_USER.equals(type) || FileAuth.AUTH_TYPE_OWNER.equals(type)) {
            return userId != null && userId.equals(objId);
        }
        if (FileAuth.AUTH_TYPE_ROLE.equals(type)) {
            return roleId != null && roleId.equals(objId);
        }
        if (FileAuth.AUTH_TYPE_DEPT.equals(type)) {
            return deptId != null && deptId.equals(objId);
        }
        return false;
    }

    /**
     * 20261115-chenweihua：P0-06 取当前登录态的角色/部门（与 FileAuthController#final-permissions 同源）。
     * canDownload/canEdit 仅在登录链路调用；无登录态时角色/部门视为空，退化为仅 user/owner 评估。
     *
     * @return [roleId, deptId]，均可能为 null
     */
    private String[] currentRoleAndDept() {
        try {
            LoginUser loginUser = LoginHelper.getLoginUser();
            if (loginUser != null) {
                return new String[]{
                        loginUser.getRoleId() != null ? String.valueOf(loginUser.getRoleId()) : null,
                        loginUser.getDeptId() != null ? String.valueOf(loginUser.getDeptId()) : null
                };
            }
        } catch (Exception e) {
            log.debug("[文件权限] 取登录态角色/部门失败，按空处理: {}", e.getMessage());
        }
        return new String[]{null, null};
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
    public String createShare(FeFileShareDTO dto, String userId, String operatorUserName) {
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

            // 20261111-chenweihua：内部分享要给接收人发通知，否则「分享给我的」只能靠主动去翻，
            // 等于分享出去了但没人知道。复用右键「分享给用户」链路已有的 sendShareNoticeToUsers：
            // 事务提交后才发、逐人隔离失败，通知抖动不会回滚分享记录。
            // userId 为空的条目（脏数据）在 sendShareNoticeToUsers 内已过滤，这里不用重复判空。
            Long noticeFileId = dto.getFileId();
            if (noticeFileId == null && dto.getFileIds() != null && !dto.getFileIds().isEmpty()) {
                noticeFileId = dto.getFileIds().get(0);
            }
            List<String> noticeUserIds = shareUsers.stream()
                .map(FileShareUser::getUserId)
                .collect(Collectors.toList());
            sendShareNoticeToUsers(noticeFileId, noticeUserIds, userId, operatorUserName);
        }

        log.info("创建文件分享成功: shareCode={}, fileId={}, userId={}", shareCode, dto.getFileId(), userId);
        return shareCode;
    }

    // ==================== 20261111-chenweihua：外部免登录分享访问 ====================

    /**
     * 免登录分享的准入校验（分享码有效性、分享类型、生效时间、提取密码）。
     *
     * <p>校验全部收在服务层，控制层只负责把 {@code ServiceException} 转成业务失败响应，
     * 这样三个匿名端点（详情 / 列目录 / 下载）的准入口径不可能各写一份而走偏。</p>
     *
     * <p>与登录态的 {@code /share/get} 相比，这里多了两条硬约束：</p>
     * <ol>
     *   <li>只放行 {@code share_type='2'}（外部分享）。内部分享的接收人是按用户点名的，
     *       登录才能看，绝不能因为分享码被猜到就匿名可见；</li>
     *   <li>生效时间（effective_time）必须已到。原接口只看 expire_time，
     *       匿名场景把「未生效」也当成不可访问更合理。</li>
     * </ol>
     *
     * @param shareCode 分享码
     * @param password  提取密码，可为空
     * @return 校验通过的分享记录；返回 {@code null} 表示「该分享设了提取密码而本次没带密码」，
     *         由调用方决定是渲染密码输入框（详情）还是直接拒绝（列目录 / 下载）
     * @throws ServiceException 分享码无效 / 非外部分享 / 未生效 / 密码错误
     */
    private FeFileManagerSharePO checkAnonShare(String shareCode, String password) {
        if (shareCode == null || shareCode.isBlank()) {
            throw new ServiceException("分享链接无效");
        }
        // findShareByCode 的 SQL 已过滤 del_flag='0' 与 expire_time，过期分享在这一步就是「不存在」
        FeFileManagerSharePO share = findShareByCode(shareCode);
        if (share == null) {
            throw new ServiceException("分享链接不存在或已过期");
        }
        if (!SHARE_TYPE_EXTERNAL.equals(share.getShareType())) {
            throw new ServiceException("该分享未开放免登录访问");
        }
        // PO 的 effectiveTime 本身就是 LocalDateTime（数据库 timestamp 直映射），不用再解析字符串
        LocalDateTime effectiveTime = share.getEffectiveTime();
        if (effectiveTime != null && LocalDateTime.now().isBefore(effectiveTime)) {
            throw new ServiceException("分享链接尚未生效");
        }
        String storedPassword = share.getPassword();
        if (storedPassword != null && !storedPassword.isEmpty()) {
            if (password == null || password.isEmpty()) {
                return null;
            }
            // 历史数据里有明文口令，新数据是 BCrypt（$2 前缀），两种都要能验
            boolean matched = storedPassword.startsWith("$2")
                    ? cn.hutool.crypto.digest.BCrypt.checkpw(password, storedPassword)
                    : storedPassword.equals(password);
            if (!matched) {
                throw new ServiceException("提取密码错误");
            }
        }
        return share;
    }

    /**
     * 免登录打开分享时的首屏数据：分享权限 + 根节点文件列表。
     *
     * <p>设了提取密码但本次没带，返回 {@code {needPassword: true}} 而不是报错 ——
     * 前端据此渲染密码输入框，避免用异常栈去做正常流程。校验通过后累加一次浏览次数
     * （与登录态 {@code /share/get} 同口径），失败不影响主流程。</p>
     */
    public Map<String, Object> getAnonShareInfo(String shareCode, String password) {
        FeFileManagerSharePO share = checkAnonShare(shareCode, password);
        Map<String, Object> result = new HashMap<>();
        if (share == null) {
            result.put("needPassword", true);
            return result;
        }
        result.put("needPassword", false);
        result.put("btnDown", share.getBtnDown());
        result.put("btnEdit", share.getBtnEdit());
        result.put("effectiveTime", share.getEffectiveTime());
        result.put("expireTime", share.getExpireTime());
        result.put("files", shareRepository.selectAnonShareFiles(shareCode));
        try {
            shareRepository.incrementViewCount(shareCode);
        } catch (Exception ignored) {
            // 计数失败不影响访客访问
        }
        return result;
    }

    /**
     * 免登录展开分享目录的下一层。
     *
     * <p>只允许从分享根节点往下逐层展开：{@code parentId} 必须等于某个分享根目录，
     * 或其子孙（沿 file_parent_id 向上回溯到根）。因此访客能看到的范围，
     * 永远不可能超出分享时选中的那个文件夹。</p>
     */
    public List<Map<String, Object>> listAnonShareChildren(String shareCode, String password, Long parentId) {
        FeFileManagerSharePO share = requireAnonShare(shareCode, password);
        if (parentId == null || parentId <= 0 || !isFileInAnonScope(parentId, anonShareRootIds(share))) {
            throw new ServiceException("该目录不在分享范围内");
        }
        return shareRepository.selectAnonShareChildren(parentId);
    }

    /**
     * 免登录下载前的校验，通过则返回待下载的文件（物理路径由控制层交给 FileStorage 解析）。
     *
     * <p>三道闸门：分享有效性与口令 → 分享记录自身的 {@code btn_down} 开关 →
     * 文件是否落在分享范围内。第三道不能省：否则只要知道 fileId，
     * 就能拿一个合法分享码去下载系统里的任意文件。</p>
     */
    public FileLibrary resolveAnonDownloadFile(String shareCode, String password, Long fileId) {
        FeFileManagerSharePO share = requireAnonShare(shareCode, password);
        if (!SWITCH_ON.equals(share.getBtnDown())) {
            throw new ServiceException("分享者未开放下载");
        }
        if (fileId == null || !isFileInAnonScope(fileId, anonShareRootIds(share))) {
            throw new ServiceException("该文件不在分享范围内");
        }
        FileLibrary file = fileManagerRepository.findById(fileId).orElse(null);
        // del_flag 由 MyBatis-Plus 逻辑过滤，recycle_flag 不会，回收站里的文件要单独挡住
        if (file == null || !"0".equals(file.getRecycleFlag())) {
            throw new ServiceException("文件不存在");
        }
        if (isFolderType(file.getFileType())) {
            throw new ServiceException("目录不支持直接下载");
        }
        return file;
    }

    /** 列目录 / 下载这类「已经进过首页」的请求：没带密码按无效处理，不再返回 needPassword */
    private FeFileManagerSharePO requireAnonShare(String shareCode, String password) {
        FeFileManagerSharePO share = checkAnonShare(shareCode, password);
        if (share == null) {
            throw new ServiceException("请输入提取密码");
        }
        return share;
    }

    /**
     * 分享根节点 ID：单文件分享取 file_id，批量分享展开逗号串 file_ids。
     * <p>file_ids 是字符串列，脏数据（空串、非数字）跳过即可，不影响其余根节点。</p>
     */
    private List<Long> anonShareRootIds(FeFileManagerSharePO share) {
        List<Long> rootIds = new ArrayList<>();
        if (share.getFileId() != null) {
            rootIds.add(share.getFileId());
        }
        String fileIds = share.getFileIds();
        if (fileIds != null && !fileIds.isEmpty()) {
            for (String part : fileIds.split(",")) {
                try {
                    long id = Long.parseLong(part.trim());
                    if (id > 0) {
                        rootIds.add(id);
                    }
                } catch (NumberFormatException ignored) {
                    // 非数字片段直接丢弃
                }
            }
        }
        return rootIds;
    }

    /**
     * fileId 是否落在分享范围内：本身是根节点，或沿 file_parent_id 向上能走到根节点。
     *
     * <p>用向上回溯而不是递归 CTE：一次匿名请求只多几个主键点查，
     * 且天然受 ANON_MAX_DEPTH 限制，脏数据造成父子环也不会死循环。</p>
     */
    private boolean isFileInAnonScope(Long fileId, List<Long> rootIds) {
        if (fileId == null || rootIds.isEmpty()) {
            return false;
        }
        Long cursor = fileId;
        for (int depth = 0; depth <= ANON_MAX_DEPTH && cursor != null; depth++) {
            if (rootIds.contains(cursor)) {
                return true;
            }
            FileLibrary node = fileManagerRepository.findById(cursor).orElse(null);
            if (node == null) {
                return false;
            }
            Long parentId = node.getFileParentId();
            cursor = (parentId == null || parentId <= 0) ? null : parentId;
        }
        return false;
    }

    /** 目录类型判定：新数据 'folder'、旧数据 'dir' 都算 */
    private static boolean isFolderType(String fileType) {
        return FOLDER_TYPES.contains(fileType);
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
        sendShareNoticeToUsers(fileId, userIds.stream().map(String::valueOf).collect(Collectors.toList()),
                operatorUserId, operatorUserName);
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
     *
     * <p>20261111-chenweihua：接收人 ID 统一按字符串收口。通知要的本来就是字符串
     * （{@code noticeChannelService.send} 的 toUserId 是 String），而两条分享链路给到的形态不同：
     * 右键「分享给用户」是 Long，分享弹窗的 {@code dto.shareUsers} 是字符串。
     * 在此收口成字符串，调用方只需一行 {@code String::valueOf} 映射；
     * 反向则要在通知侧做解析容错，更啰嗦。同时补 fileId 判空——
     * 批量分享可能只传 fileIds，取不到根文件名就整批跳过，不发「分享了『文件』」这种无意义消息。</p>
     */
    private void sendShareNoticeToUsers(Long fileId, List<String> userIds,
                                        String operatorUserId, String operatorUserName) {
        // fileId 为空（批量分享没传根文件等脏数据）就发不出「分享了什么」，整批跳过
        if (fileId == null || userIds == null || userIds.isEmpty()) {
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
            for (String userId : userIds) {
                // 收口成字符串后，空串/空白同样发不出去（toUserId 为空会被通知渠道丢弃），提前跳过
                if (userId == null || userId.isBlank()) {
                    continue;
                }
                try {
                    noticeChannelService.send(content, contentUrl, userId, operatorUserId,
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
