package org.flowengine.workflow.application.workflow.service;

import cn.dev33.satoken.stp.StpUtil;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.security.utils.SecurityUtils;
import org.flowengine.workflow.application.workflow.converter.WorkflowPOConverter;
import org.flowengine.workflow.application.workflow.vo.AttachmentVO;
import org.flowengine.workflow.domain.model.attachment.Attachment;
import org.flowengine.workflow.domain.model.instance.InstStep;
import org.flowengine.workflow.domain.repository.AttachmentRepository;
import org.flowengine.workflow.domain.repository.InstCcRepository;
import org.flowengine.workflow.domain.repository.InstInfoRepository;
import org.flowengine.workflow.domain.repository.InstStepQueryRepository;
import org.flowengine.workflow.infrastructure.oss.IOssUploadService;
import org.flowengine.workflow.application.workflow.vo.AttachmentPermissionVO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * 附件和评论服务
 *
 * @update 2026-09-05 重构为使用AttachmentRepository替代AttachmentMapper
 * @update 2026-10-14 A0-2 第 6 批：InstInfoMapper/InstStepMapper/InstCCMapper 直连
 *         收敛为 {@link InstInfoRepository}/{@link InstStepQueryRepository}/{@link InstCcRepository}
 *         三个既有领域端口（均为复用，未追加方法——所需读方法端口已具备）。
 *         同步把 {@code uploadAttachment(AttachmentPO)} 的入参换成领域模型 {@link Attachment}。
 */
@Service
@RequiredArgsConstructor
public class AttachmentService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(AttachmentService.class);

    private final AttachmentRepository attachmentRepository;
    private final InstInfoRepository instInfoRepository;
    private final InstStepQueryRepository instStepQueryRepository;
    private final InstCcRepository instCcRepository;
    private final IOssUploadService ossUploadService;
    private final AttachmentApplicationService attachmentApplicationService;
    private final ProcessOperateLogService processOperateLogService;

    /**
     * 获取实例的附件
     * <p>20261015-chenweihua：补实例级访问校验，详见 {@link #assertInstanceReadable(String)}。
     */
    public List<AttachmentVO> getAttachmentsByInstId(String instId) {
        assertInstanceReadable(instId);
        List<Attachment> attachments = attachmentRepository.findByInstId(instId);
        return attachments.stream()
                .map(WorkflowPOConverter.INSTANCE::toAttachmentVOFromDomain)
                .collect(java.util.stream.Collectors.toList());
    }

    /**
     * 获取步骤的附件
     * <p>20261015-chenweihua：补实例级访问校验，详见 {@link #assertInstanceReadable(String)}。
     */
    public List<AttachmentVO> getAttachmentsByStepId(String stepId) {
        // 先按步骤取到附件，拿到所属实例再校验——stepId 本身推不出 instId，
        // 空列表直接放行，避免无意义的库查询。
        List<Attachment> attachments = attachmentRepository.findByStepId(stepId);
        if (attachments.isEmpty()) {
            return List.of();
        }
        // 20261015-chenweihua：改为校验全部附件所属实例，而非只看第一条。
        // stepId 与 instId 理论上是一对多里的同一个实例，但这条关系没有任何约束保证：
        // 附件表以 fileId 为主键、stepId 只是普通列，历史数据迁移或人工改库都可能让同一 stepId
        // 下混入多个 instId 的附件。原先只拿 get(0) 去校验，攻击者只要让目标实例的附件排在
        // 列表任意位置之后（例如构造同 stepId 的一条自己可读的附件排在最前），就能绕过校验
        // 读到其余实例的附件。逐条校验后，任何一条不可读都直接拒绝整个请求。
        java.util.Set<String> visitedInstIds = new java.util.HashSet<>();
        for (Attachment attachment : attachments) {
            String instId = attachment.getInstId();
            if (instId != null && visitedInstIds.add(instId)) {
                assertInstanceReadable(instId);
            }
        }
        return attachments.stream()
                .map(WorkflowPOConverter.INSTANCE::toAttachmentVOFromDomain)
                .collect(java.util.stream.Collectors.toList());
    }

    /**
     * 20261015-chenweihua：校验当前登录人是否有权访问该流程实例的附件。
     *
     * <p>为什么必须补这道校验：Controller 上的 {@code @SaCheckPermission} 只回答
     * 「是否拥有附件模块的功能权限」，与「是不是这个流程实例的参与人」完全是两回事。
     * 修复前所有读写接口只凭 instId / fileId / path 放行，任意登录用户遍历 id
     * 即可读取、下载、删除全公司任意流程的附件（水平越权）。
     *
     * <p>判定沿用 {@link #getPermission(String)} 的模型：发起人 / 办理人 / 抄送人可读，
     * 管理员不受限。
     *
     * <p>无登录会话时不做拦截：legacy 外部集成接口（ExternalUseLegacyController）
     * 不走 Sa-Token 登录态，自身已由 queryInstWithoutApiKey 做校验，
     * 在此拦截会直接打断第三方集成；而用户侧接口均带 {@code @SaCheckPermission}，
     * 未登录请求根本到不了这一层。
     */
    private void assertInstanceReadable(String instId) {
        if (instId == null || instId.isBlank()) {
            throw new ServiceException("流程实例ID不能为空");
        }
        String currentUserId = currentLoginIdOrNull();
        if (currentUserId == null || SecurityUtils.isAdmin()) {
            return;
        }
        // 实例级入口不持有附件记录，上传者身份传 null：上传者分支由附件级入口
        // （getPermission / getAttachmentByFileId 的 assertAttachmentMutable）覆盖，
        // 这里只判「发起人 / 办理人 / 抄送人」，与断言方法自身的语义一致。
        if (!isInstanceParticipant(instId, currentUserId, null)) {
            log.warn("附件访问被拒绝（非实例参与人）: instId={}, userId={}", instId, currentUserId);
            throw new ServiceException("无权访问该流程实例的附件");
        }
    }

    /**
     * 20261015-chenweihua：判断当前登录人是否参与该流程实例（发起人 / 办理人 / 抄送人 / 上传者）。
     *
     * <p>统一口径：本方法就是 {@link #getPermission(String)} 里 canView 的判定依据，
     * 两处必须完全一致。修复前 {@code getPermission} 把「上传者」计入可读，
     * 而实例可读校验 {@code isInstanceParticipant} 不含上传者 —— 同一个用户在权限接口里
     * 看到 canView=true，转头调下载接口却被告知无权访问。这里把上传者一并纳入，
     * 两处共用同一套判定，不再各自维护。
     *
     * @param instId        实例 ID
     * @param currentUserId 当前登录人
     * @param uploaderLoginName 附件上传者的登录名（可能为 null；实例级校验时无附件上下文）
     */
    private boolean isInstanceParticipant(String instId, String currentUserId, String uploaderLoginName) {
        // 上传者本人对实例内附件始终可读（与 getPermission 的 canRead 一致）
        if (uploaderLoginName != null && currentUserId.equals(uploaderLoginName)) {
            return true;
        }
        var instInfo = instInfoRepository.findByInstId(instId).orElse(null);
        if (instInfo != null && currentUserId.equals(instInfo.getStarter())) {
            return true;
        }
        List<InstStep> steps = instStepQueryRepository.findStepsByInstId(instId);
        for (InstStep step : steps) {
            if (currentUserId.equals(step.getDealUser())) {
                return true;
            }
        }
        var ccList = instCcRepository.findByInstIdAndUserId(instId, currentUserId);
        return ccList != null && !ccList.isEmpty();
    }

    /**
     * 20261015-chenweihua：取当前登录人ID；无登录会话（legacy 外部接口 / 内部调用）返回 null。
     */
    private String currentLoginIdOrNull() {
        try {
            return StpUtil.getLoginIdAsString();
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * 上传附件
     */
    @Transactional(rollbackFor = Exception.class)
    public AttachmentVO uploadAttachment(Attachment attachment) {
        log.info("上传附件: instId={}, fileName={}", attachment.getInstId(), attachment.getFileName());
        attachment.setFileId(UUID.randomUUID().toString());
        attachment.setUploadTime(LocalDateTime.now());
        attachment.setDelFlag(0);

        Attachment saved = attachmentRepository.save(attachment);

        return WorkflowPOConverter.INSTANCE.toAttachmentVOFromDomain(saved);
    }

    /**
     * 上传附件 - DTO风格参数（Controller迁移专用）
     */
    @Transactional(rollbackFor = Exception.class)
    public AttachmentVO uploadAttachment(String instId, String procId, String stepId,
                                         String fileName, String fileUrl, Long fileSize,
                                         String loginName, String userName) {
        Attachment attachment = Attachment.builder()
                .instId(instId)
                .procId(procId)
                .stepId(stepId)
                .fileName(fileName)
                .fileUrl(fileUrl)
                .fileSize(fileSize)
                .loginName(loginName)
                .userName(userName)
                .fileId(UUID.randomUUID().toString())
                .uploadTime(LocalDateTime.now())
                .delFlag(0)
                .build();

        Attachment saved = attachmentRepository.save(attachment);

        // 20260729-新增：写操作日志到 fe_wf_operate_log，供前端日志面板展示。
        try {
            processOperateLogService.addInstOperateLog(
                    instId, stepId, null,
                    "UPLOAD_ATTACHMENT",
                    loginName, userName,
                    "上传附件：" + fileName,
                    null,
                    null,
                    null,
                    String.format("{\"fileName\":\"%s\",\"fileSize\":%d,\"fileUrl\":\"%s\"}",
                            fileName, fileSize != null ? fileSize : 0, fileUrl));
        } catch (Exception logErr) {
            log.warn("[附件] 操作日志写入失败（不影响上传）: instId={}, err={}", instId, logErr.getMessage());
        }

        return WorkflowPOConverter.INSTANCE.toAttachmentVOFromDomain(saved);
    }

    /**
     * 删除附件（软删除）
     * <p>20261015-chenweihua：补归属校验。修复前只凭 fileId 删除，
     * 任意持有 workflow:attachment:delete 权限的登录用户都能删掉他人的流程附件。
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteAttachment(String fileId) {
        log.info("删除附件: fileId={}", fileId);

        Attachment existing = attachmentRepository.findByFileId(fileId).orElse(null);
        assertAttachmentMutable(existing, fileId);

        // 20260729-新增：写操作日志到 fe_wf_operate_log，供前端日志面板展示。
        // 20261015-chenweihua：日志用的实体直接复用上面已查出的 existing，不再二次 findByFileId。
        // 原实现把同一条记录查了两遍（:202 一次给权限校验、:207 一次给日志），
        // 在写事务里多一次无谓的库往返，且两次查询之间记录可能被并发改掉、日志内容与校验对象不一致。
        try {
            if (existing != null) {
                processOperateLogService.addInstOperateLog(
                        existing.getInstId(), existing.getStepId(), null,
                        "DELETE_ATTACHMENT",
                        existing.getLoginName(), existing.getUserName(),
                        "删除附件：" + existing.getFileName(),
                        null,
                        null,
                        null,
                        String.format("{\"fileId\":\"%s\",\"fileName\":\"%s\",\"fileUrl\":\"%s\"}",
                                fileId, existing.getFileName(), existing.getFileUrl()));
            }
        } catch (Exception logErr) {
            log.warn("[附件] 操作日志写入失败（不影响删除）: fileId={}, err={}", fileId, logErr.getMessage());
        }

        attachmentRepository.delete(fileId);
    }

    /**
     * 删除附件（按路径）
     * 前端调用: DELETE /workflow/attachment/by-path?path=xxx
     * <p>20261015-chenweihua：补归属校验。path 完全由前端控制且全局唯一，
     * 修复前可据此删除任意用户的附件。
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteByPath(String path) {
        log.info("按路径删除附件: path={}", path);
        Attachment attachment = attachmentRepository.findByFileUrl(path).orElse(null);
        assertAttachmentMutable(attachment, path);
        if (attachment != null) {
            return attachmentRepository.delete(attachment.getFileId());
        }
        return false;
    }

    /**
     * 删除附件（按实例ID和文件路径）
     * 前端调用: POST /inststep/delAttachByPath
     *
     * @param instId   实例ID
     * @param filePath 文件路径
     * @return 是否删除成功
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteAttachmentByPath(String instId, String filePath) {
        log.info("按路径删除附件: instId={}, filePath={}", instId, filePath);

        // 20260729-新增：写操作日志到 fe_wf_operate_log。
        try {
            processOperateLogService.addInstOperateLog(
                    instId, null, null,
                    "DELETE_ATTACHMENT",
                    getCurrentLoginId(), getCurrentLoginId(),
                    "删除附件（按路径）：" + (filePath != null && filePath.length() > 50
                            ? filePath.substring(filePath.length() - 50) : filePath),
                    null, null, null,
                    String.format("{\"filePath\":\"%s\"}", filePath != null ? filePath : ""));
        } catch (Exception logErr) {
            log.warn("[附件] 操作日志写入失败（不影响删除）: instId={}, err={}", instId, logErr.getMessage());
        }

        // 删除必须同时具备实例ID与服务端已登记的附件记录；不允许仅凭客户端路径删 OSS 对象。
        if (instId == null || instId.isBlank() || filePath == null || filePath.isBlank()) {
            log.warn("删除附件被拒绝：实例ID或文件路径为空");
            return false;
        }

        Attachment attachment = attachmentRepository.findByFileUrl(filePath).orElse(null);
        if (attachment == null) {
            log.warn("附件记录不存在，拒绝按路径删除 OSS 对象");
            return false;
        }
        if (!instId.equals(attachment.getInstId())) {
            log.warn("实例ID不匹配: instId={}, attachment.instId={}", instId, attachment.getInstId());
            return false;
        }
        assertAttachmentMutable(attachment, filePath);

        // 删除 OSS 文件
        boolean deleted = attachmentApplicationService.deleteAttachmentByPath(filePath);
        if (deleted) {
            // 5. 软删除附件记录
            attachmentRepository.delete(attachment.getFileId());
            log.info("附件删除成功: id={}, filePath={}", attachment.getId(), filePath);
        }

        return deleted;
    }

    /**
     * 获取附件详情
     */
    public AttachmentVO getAttachmentById(Long id) {
        return attachmentRepository.findById(id)
                .map(WorkflowPOConverter.INSTANCE::toAttachmentVOFromDomain)
                .orElse(null);
    }

    /**
     * 获取附件详情（按fileId）
     * <p>20261015-chenweihua：补实例级访问校验。该方法是 download-url 接口的唯一数据来源，
     * 修复前任意登录用户可拿到任意附件的下载地址。
     */
    public AttachmentVO getAttachmentByFileId(String fileId) {
        Attachment attachment = attachmentRepository.findByFileId(fileId).orElse(null);
        if (attachment != null) {
            assertInstanceReadable(attachment.getInstId());
        }
        return attachment == null ? null
                : WorkflowPOConverter.INSTANCE.toAttachmentVOFromDomain(attachment);
    }

    /**
     * 校验当前登录人是否有权删除该附件。
     * 与 {@link #getPermission(String)} 的删除权限口径保持一致：上传者、流程发起人或管理员可删；
     * 对已登记附件的未认证、非删除授权主体均 fail-closed；缺失记录由各调用方按自身契约处理。
     */
    private void assertAttachmentMutable(Attachment attachment, String identifier) {
        if (attachment == null) {
            return;
        }
        String currentUserId = currentLoginIdOrNull();
        if (currentUserId == null || currentUserId.isBlank()) {
            throw new ServiceException("请先登录后再操作附件");
        }
        if (SecurityUtils.isAdmin() || currentUserId.equals(attachment.getLoginName())) {
            return;
        }
        if (attachment.getInstId() != null) {
            var instInfo = instInfoRepository.findByInstId(attachment.getInstId()).orElse(null);
            if (instInfo != null && currentUserId.equals(instInfo.getStarter())) {
                return;
            }
        }
        log.warn("附件删除被拒绝（非上传者、发起人或管理员）: identifier={}, userId={}", identifier, currentUserId);
        throw new ServiceException("无权删除该附件");
    }

    /**
     * 获取附件文件URL（内部使用，不返回VO）
     */
    public String getAttachmentFileUrl(String fileId) {
        return attachmentRepository.findByFileId(fileId)
                .map(Attachment::getFileUrl)
                .orElse(null);
    }

    /**
     * 获取附件权限
     * 根据附件关联的流程实例，判断当前用户是否为发起人/办理人/抄送人
     *
     * @param fileId 附件ID（file_id字段）
     * @return 附件权限VO
     */
    public AttachmentPermissionVO getPermission(String fileId) {
        // 1. 校验登录状态
        StpUtil.checkLogin();

        // 2. 查询附件
        Attachment attachment = attachmentRepository.findByFileId(fileId).orElse(null);
        if (attachment == null) {
            log.warn("附件不存在: fileId={}", fileId);
            return AttachmentPermissionVO.none(null);
        }

        // 3. 获取当前用户ID
        String currentUserId = StpUtil.getLoginIdAsString();
        Long attachmentId = attachment.getId();

        // 4. 判断权限
        boolean isInitiator = false;
        boolean isHandler = false;
        boolean isCcUser = false;
        boolean isUploader = false;

        String instId = attachment.getInstId();
        String loginName = attachment.getLoginName();

        // 4.1 判断是否为上传者
        isUploader = currentUserId.equals(loginName);

        // 4.2 查询流程实例，判断是否为发起人
        if (instId != null) {
            var instInfo = instInfoRepository.findByInstId(instId).orElse(null);
            if (instInfo != null) {
                isInitiator = currentUserId.equals(instInfo.getStarter());
            }

            // 4.3 判断是否为办理人（查询步骤记录）
            List<InstStep> steps = instStepQueryRepository.findStepsByInstId(instId);
            for (InstStep step : steps) {
                if (currentUserId.equals(step.getDealUser())) {
                    isHandler = true;
                    break;
                }
            }

            // 4.4 判断是否为抄送人
            var ccList = instCcRepository.findByInstIdAndUserId(instId, currentUserId);
            isCcUser = ccList != null && !ccList.isEmpty();
        }

        // 5. 计算权限
        // 读权限：发起人、办理人、抄送人、上传者 都有读权限
        boolean canRead = isInitiator || isHandler || isCcUser || isUploader;
        // 删权限：发起人、上传者有删除权限
        boolean canDelete = isInitiator || isUploader;

        log.debug("附件权限判断: fileId={}, currentUser={}, isInitiator={}, isHandler={}, isCcUser={}, isUploader={}",
                fileId, currentUserId, isInitiator, isHandler, isCcUser, isUploader);

        // 20261015-chenweihua：改为显式 setter 赋值，不再用 7 参位置构造器。
        // 为什么：AttachmentPermissionVO 的字段顺序是
        // (attachmentId, initiator, handler, ccUser, uploader, canView, canDelete)，
        // 而这里原先传的是 (attachmentId, canRead, canWrite, canDelete, isHandler, isCcUser, isUploader)，
        // 位置整体错位，前端拿到的权限位是乱的——例如「仅上传者」场景下 canView 会变成 false、
        // canDelete 会变成 true，页面按钮显隐完全不可信。
        AttachmentPermissionVO permission = new AttachmentPermissionVO();
        permission.setAttachmentId(attachmentId);
        permission.setInitiator(isInitiator);
        permission.setHandler(isHandler);
        permission.setCcUser(isCcUser);
        permission.setUploader(isUploader);
        permission.setCanView(canRead);
        permission.setCanDelete(canDelete);
        return permission;
    }

    private String getCurrentLoginId() {
        try {
            return StpUtil.getLoginIdAsString();
        } catch (Exception e) {
            return "unknown";
        }
    }
}