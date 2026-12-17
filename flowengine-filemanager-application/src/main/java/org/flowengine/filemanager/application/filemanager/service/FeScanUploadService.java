package org.flowengine.filemanager.application.filemanager.service;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.security.FileSecurityValidator;
import org.flowengine.common.core.utils.FileStorageUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.filemanager.application.filemanager.dto.ScanSessionCreatedDTO;
import org.flowengine.filemanager.application.filemanager.dto.ScanSessionStateDTO;
import org.flowengine.filemanager.application.filemanager.dto.ScanUploadResultDTO;
import org.flowengine.filemanager.domain.model.filemanager.value.ScanUploadSession;
import org.flowengine.filemanager.domain.model.filemanager.value.ScanUploadedFile;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.time.Duration;
import java.util.List;

/**
 * 20261215-chenweihua：表单附件「扫码上传」编排。
 *
 * <p>依赖：会话存储、{@code FeFileOperationService}（文件记录落库）、{@code FeFileTempStateService}（临时态）。
 * 被依赖：{@code ScanUploadController}。
 * 约束：令牌只能上传 —— 本类没有任何按令牌读取文件内容或已上传文件列表的出口；
 * 手机端无登录态，写库必须显式切到会话创建者的租户。落盘与安全校验与统一上传入口同口径。</p>
 */
@Slf4j
@Service
public class FeScanUploadService {

    /** 令牌有效期：二维码扫开后到完成上传的合理时长，超过即作废 */
    private static final Duration SESSION_TTL = Duration.ofMinutes(10);
    /** 单会话文件数上限：一个表单附件控件一次填写的量级 */
    private static final int MAX_FILES = 10;
    /** 单令牌每分钟上传次数：挡住脚本化批量灌文件，正常手机连传远低于此 */
    private static final int RATE_LIMIT_PER_MINUTE = 20;
    private static final Duration RATE_WINDOW = Duration.ofMinutes(1);

    private final FeScanUploadSessionStore sessionStore;
    private final FeFileOperationService operationService;
    private final FeFileTempStateService tempStateService;

    public FeScanUploadService(FeScanUploadSessionStore sessionStore,
                               FeFileOperationService operationService,
                               FeFileTempStateService tempStateService) {
        this.sessionStore = sessionStore;
        this.operationService = operationService;
        this.tempStateService = tempStateService;
    }

    /** 创建会话：归属当前登录用户与租户，模块固定 form。 */
    public ScanSessionCreatedDTO createSession(String accept, Integer maxFiles) {
        String userId = LoginHelper.getUserIdStr();
        if (userId == null || userId.isBlank()) {
            throw new ServiceException("登录状态已失效");
        }
        int limit = maxFiles == null || maxFiles <= 0 ? MAX_FILES : Math.min(maxFiles, MAX_FILES);
        ScanUploadSession session = ScanUploadSession.create(userId, LoginHelper.getUsername(),
                TenantHelper.getTenantId(), accept, limit, System.currentTimeMillis(), SESSION_TTL.toSeconds());
        sessionStore.save(session, SESSION_TTL);
        return new ScanSessionCreatedDTO(session.getSessionId(), session.getToken(),
                session.getExpireAt(), session.getMaxFiles(), session.getAccept());
    }

    /** 轮询：仅会话创建者可读，他人拿到 sessionId 也读不到文件列表。 */
    public ScanSessionStateDTO getSession(String sessionId, String requesterUserId) {
        ScanUploadSession session = requireOwned(sessionId, requesterUserId);
        List<ScanUploadedFile> files = sessionStore.listFiles(sessionId);
        return new ScanSessionStateDTO(session.status(System.currentTimeMillis(), files.size()),
                files, session.remaining(files.size()));
    }

    public void closeSession(String sessionId, String requesterUserId) {
        ScanUploadSession session = requireOwned(sessionId, requesterUserId);
        sessionStore.close(session, SESSION_TTL);
    }

    /**
     * 手机端上传（免登录）。顺序刻意固定：令牌与限流 → 文件数占位 → 安全校验 → 落盘 → 落库 → 写会话，
     * 占位在落盘之前，避免超限的文件已经写进磁盘才发现放不下。
     */
    public ScanUploadResultDTO uploadByToken(String token, MultipartFile file) {
        if (token == null || token.isBlank()) {
            throw new ServiceException("链接无效，请回到电脑重新生成二维码");
        }
        if (file == null || file.isEmpty()) {
            throw new ServiceException("请选择要上传的文件");
        }
        ScanUploadSession session = sessionStore.findByToken(token);
        if (session == null || !session.canUpload(System.currentTimeMillis())) {
            throw new ServiceException("二维码已过期或会话已关闭，请回到电脑重新生成");
        }
        if (!sessionStore.tryAcquireRate(token, RATE_LIMIT_PER_MINUTE, RATE_WINDOW)) {
            throw new ServiceException("上传过于频繁，请稍后再试");
        }

        FileSecurityValidator.ValidationResult validation = FileSecurityValidator.validate(file);
        if (!validation.isValid()) {
            throw new ServiceException(validation.getMessage());
        }
        String suffix = FileSecurityValidator.extractSuffix(file.getOriginalFilename());
        if (FileSecurityValidator.XSS_CAPABLE_EXTENSIONS.contains(suffix)) {
            throw new ServiceException("不支持的文件类型: ." + suffix);
        }
        if (!session.accepts(file.getOriginalFilename(), file.getContentType())) {
            throw new ServiceException("不支持的文件类型，请上传：" + session.getAccept());
        }

        String sessionId = session.getSessionId();
        if (!sessionStore.tryReserveSlot(sessionId, session.getMaxFiles(), SESSION_TTL)) {
            throw new ServiceException("已达到上传数量上限（" + session.getMaxFiles() + " 个）");
        }
        try {
            FileStorageUtils.StoredFile stored = FileStorageUtils.save(file, FileStorageUtils.MODULE_FORM);
            TenantHelper.dynamic(session.getTenantId(), () -> {
                Long fileId = operationService.saveUploadedFile(stored.getOriginalName(), stored.getSize(),
                        FileStorageUtils.guessFileType(stored.getSuffix()), stored.getSuffix(),
                        stored.getUrl(), stored.getPhysicalPath(), null,
                        session.getOwnerUserId(), session.getOwnerUserName());
                // 与统一上传入口同口径：业务先传后登记的文件打临时态，72h 未登记自动回收
                tempStateService.markTemp(fileId);
                return null;
            });

            ScanUploadedFile uploaded = new ScanUploadedFile(stored.getOriginalName(), stored.getSize(),
                    stored.getUrl(), System.currentTimeMillis());
            sessionStore.appendFile(sessionId, uploaded, SESSION_TTL);
            int uploadedCount = sessionStore.listFiles(sessionId).size();
            log.info("[扫码上传] 成功: sessionId={}, filename={}, size={}",
                    sessionId, uploaded.getFileName(), uploaded.getFileSize());
            return new ScanUploadResultDTO(uploaded.getFileName(), uploaded.getFileSize(),
                    uploaded.getFileHref(), session.remaining(uploadedCount));
        } catch (RuntimeException e) {
            sessionStore.releaseSlot(sessionId);
            throw e;
        }
    }

    private ScanUploadSession requireOwned(String sessionId, String requesterUserId) {
        ScanUploadSession session = sessionId == null ? null : sessionStore.findById(sessionId);
        if (session == null) {
            throw new ServiceException("扫码会话不存在或已过期");
        }
        if (requesterUserId == null || !requesterUserId.equals(session.getOwnerUserId())) {
            throw new ServiceException("无权访问该扫码会话");
        }
        return session;
    }
}
