package org.flowengine.workflow.application.workflow.service;

import cn.hutool.core.io.FileUtil;
import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.workflow.WorkflowStamp;
import org.flowengine.workflow.domain.model.workflow.WorkflowStampUsage;
import org.flowengine.workflow.domain.repository.WorkflowStampRepository;
import org.flowengine.workflow.domain.repository.WorkflowStampUsageRepository;
import org.flowengine.workflow.application.workflow.dto.StampUsageDTO;
import org.flowengine.workflow.application.workflow.dto.WorkflowStampDTO;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.FileStorageUtils;
import org.flowengine.common.core.security.FileSecurityValidator;
import org.flowengine.common.core.utils.FlowEngineFileUploadUtils;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Stamp service
 */
@Service
@RequiredArgsConstructor
public class WorkflowStampService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(WorkflowStampService.class);

    private final WorkflowStampRepository stampRepository;
    private final WorkflowStampUsageRepository usageRepository;
    private final ProcessOperateLogService processOperateLogService;
    private final TaskSupportService taskSupportService;

    /**
     * 20261019-安全加固（SEC-02-02）：当前登录用户 ID，<b>只来自登录态</b>。
     *
     * <p>取不到时直接抛错（fail-closed），不做任何降级放行。
     */
    private Long currentUserIdOrThrow() {
        String uid = taskSupportService.resolveLoginUserId();
        if (uid == null || uid.isBlank()) {
            throw new WorkflowBusinessException("无法识别当前登录用户");
        }
        try {
            return Long.parseLong(uid.trim());
        } catch (NumberFormatException e) {
            log.warn("[印章] 登录态 userId 非数值，无法用于归属校验: uid={}", uid);
            throw new WorkflowBusinessException("无法识别当前登录用户");
        }
    }

    /**
     * 20261019-安全加固（SEC-02-02）：断言印章属于当前登录人。
     *
     * <p><b>为什么必须以登录态为准、而不是控制器传进来的 userId</b>：
     * 原实现里 {@code deleteStamp}/{@code setDefaultStamp} 这类确实做了归属比对，
     * 但比对双方之一（userId）本身就是请求参数 —— 攻击者只要传
     * {@code userId=<受害者>}，比对就通过了。校验变量算对了、来源却是攻击者可控的，
     * 等于没校验（与 SEC-02-03 同一形态）。
     */
    private void assertOwnedByCurrentUser(WorkflowStamp stamp, String action) {
        Long current = currentUserIdOrThrow();
        if (stamp.getUserId() == null || !stamp.getUserId().equals(current)) {
            log.warn("[印章] 越权{}被拦截: operator={}, owner={}, stampId={}",
                    action, current, stamp.getUserId(), stamp.getId());
            throw new WorkflowBusinessException("无权操作该印章");
        }
    }

    /**
     * 20261019-安全加固（SEC-02-02）：按 id 取印章并校验归属，取不到直接抛错。
     */
    private WorkflowStamp requireOwnedStamp(Long stampId, String action) {
        WorkflowStamp stamp = stampRepository.selectById(stampId);
        if (stamp == null) {
            throw new WorkflowBusinessException("Stamp not found");
        }
        assertOwnedByCurrentUser(stamp, action);
        return stamp;
    }

    /**
     * 用于把文件IO排除在事务之外后，显式划定数据库部分的边界。
     *
     * 开发时间：2026-10-05
     * 作者：chenweihua
     */
    private final PlatformTransactionManager transactionManager;

    /**
     * 失效策略（P2-1 整改）：本类与 {@code StampApplicationService} 共用同一缓存命名空间。
     * 新增不产生失效，改删按主键精确失效；setDefault 会连带清除该用户其他印章的默认标记
     * （受影响键集合未知），保留整命名空间失效。
     *
     * <p>20261019-安全加固（SEC-02-02）：本类原先在 {@code getById} 上有
     * {@code @Cacheable(key = "'id:' + #stampId")}，该缓存<b>已移除</b>——
     * 缓存键只含资源 id、不含调用者身份，命中时方法体不执行，写在方法体内的归属校验
     * 会被整体跳过。移除后本类只保留 {@code @CacheEvict}，用于让 v2 侧
     * （{@code StampApplicationService} 的 {@code 'detail_' + id}）的缓存及时失效。
     */
    private static final String CACHE_NAME = "workflow:stamp";

    /**
     * 20261019-安全加固（SEC-02-02）：忽略入参 userId，一律取登录态。
     *
     * <p>原实现直接 {@code selectByUserId(userId)}，userId 来自请求参数
     * ⇒ 任意登录用户可传他人 id 列出他人全部印章。
     */
    public List<WorkflowStampDTO> list(Long userId) {
        Long current = currentUserIdOrThrow();
        log.info("Get user stamp list: operator={} (入参 userId={} 已忽略)", current, userId);
        List<WorkflowStamp> stamps = stampRepository.selectByUserId(current);
        return stamps.stream().map(this::convertToDTO).collect(Collectors.toList());
    }

    /**
     * 20261019-安全加固（SEC-02-02）：补归属校验，并<b>移除 {@code @Cacheable}</b>。
     *
     * <p><b>为什么必须去掉缓存</b>：原缓存键是 {@code 'id:' + #stampId}，只按资源 id 命中。
     * 一旦命中，Spring <b>直接返回缓存值、方法体根本不执行</b> ——
     * 写在方法体里的归属校验会被整体跳过，A 用户访问过一次后，
     * B 用户用同一 id 就能直接拿到缓存里的 DTO。
     * 「授权检查放在被缓存的方法里」是典型的失效写法，这里必须先把缓存摘掉。
     *
     * <p>代价可接受：印章详情是个人资源，跨用户命中率本就接近 0，
     * 去掉后每次多一次主键索引查询。
     */
    public WorkflowStampDTO getById(Long stampId) {
        return convertToDTO(requireOwnedStamp(stampId, "查看印章详情"));
    }

    /**
     * Upload stamp
     *
     * 文件落盘属不可回滚的磁盘IO，原先与方法级事务绑定，慢盘或大文件会把数据库连接
     * 占用到写入完成为止。这里把文件上传移到事务外，数据库写入仍在一个独立事务中。
     * 移除 @Transactional 后缓存清除会在事务提交之后才发生，顺序上更安全。
     *
     * 开发时间：2026-10-05
     * 作者：chenweihua
     *
     * <p>20261019-安全加固（SEC-02-02）：userId 一律取登录态，忽略入参。
     * 原实现把请求参数直接写进 {@code stamp.setUserId(userId)}，
     * 任意登录用户可冒名在他人名下创建印章（并可配合 {@code isDefault} 影响他人默认章）。
     */
    public Long upload(String fileHref, String stampName, String stampType, Long userId) {
        Long current = currentUserIdOrThrow();
        log.info("Register stamp: stampName={}, stampType={}, operator={} (入参 userId={} 已忽略), href={}",
                stampName, stampType, current, userId, fileHref);

        // 20261123-chenweihua：印章图片字节由统一入口 /admin/file_upload/direct 写盘，
        // 本方法只校验 fileHref 归属（workflow 模块、后缀为图片）并登记到 workflow_stamp。
        String stampPath = FileStorageUtils.requireValidHref(fileHref, FileStorageUtils.MODULE_WORKFLOW);
        String suffix = FileSecurityValidator.extractSuffix(stampPath);
        if (!STAMP_ALLOWED_EXTENSIONS.contains(suffix)) {
            throw new ServiceException("印章仅支持图片格式: " + STAMP_ALLOWED_EXTENSIONS + "，收到: ." + suffix);
        }

        return new TransactionTemplate(transactionManager).execute(status -> {
            WorkflowStamp stamp = new WorkflowStamp();
            stamp.setUserId(current);
            stamp.setStampName(stampName);
            stamp.setStampPath(stampPath);
            stamp.setStampType(stampType);
            stamp.setIsDefault(false);
            stamp.setWidth(100);
            stamp.setHeight(100);
            stamp.setCreateTime(LocalDateTime.now());
            stamp.setUpdateTime(LocalDateTime.now());

            return stampRepository.insertAndReturn(stamp).getId();
        });
    }

    /**
     * 印章允许的扩展名白名单。
     * 印章目录在匿名可读静态映射下，svg/html 属同源脚本载体，必须排除。
     */
    private static final java.util.Set<String> STAMP_ALLOWED_EXTENSIONS =
            java.util.Set.of("png", "jpg", "jpeg", "webp", "bmp");

    /**
     * Update stamp
     *
     * <p>20261019-安全加固（SEC-02-02）：补归属校验。原实现按 dto.getId() 取到就改，
     * 任意登录用户可改他人印章的名称/类型/尺寸。
     */
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = CACHE_NAME, key = "'id:' + #dto.id")
    public void update(WorkflowStampDTO dto) {
        log.info("Update stamp: id={}", dto.getId());
        WorkflowStamp stamp = requireOwnedStamp(dto.getId(), "修改印章");

        stamp.setStampName(dto.getStampName());
        stamp.setStampType(dto.getStampType());
        stamp.setWidth(dto.getWidth());
        stamp.setHeight(dto.getHeight());
        stamp.setUpdateTime(LocalDateTime.now());

        stampRepository.updateById(stamp);
    }

    /**
     * Delete stamp
     *
     * <p>20261019-安全加固（SEC-02-02）：补归属校验。原实现<b>完全没有归属比对</b>，
     * 任意登录用户持 {@code workflow:stamp:edit} 即可删除他人印章，
     * 且 {@code FileUtil.del} 会把对方印章图片一并从磁盘删掉。
     */
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = CACHE_NAME, key = "'id:' + #stampId")
    public void delete(Long stampId) {
        log.info("Delete stamp: stampId={}", stampId);
        WorkflowStamp stamp = requireOwnedStamp(stampId, "删除印章");

        if (stamp.getStampPath() != null) {
            FileUtil.del(FileStorageUtils.getBasePath() + stamp.getStampPath());
        }

        stamp.setDelFlag(1);
        stampRepository.updateById(stamp);
    }

    /**
     * Set default stamp
     *
     * <p>20261019-安全加固（SEC-02-02）：补归属校验。原实现无归属比对，
     * 且 {@code clearDefaultByUserId(stamp.getUserId())} 会连带清掉
     * <b>印章所有者</b>的其他默认标记 ⇒ 可远程把他人默认章清空。
     */
    @Transactional(rollbackFor = Exception.class)
    // 会先清除该用户其他印章的默认标记，受影响的键集合未知，保留整命名空间失效
    @CacheEvict(value = CACHE_NAME, allEntries = true)
    public void setDefault(Long stampId) {
        log.info("Set default stamp: stampId={}", stampId);
        WorkflowStamp stamp = requireOwnedStamp(stampId, "设置默认印章");

        stampRepository.clearDefaultByUserId(stamp.getUserId());
        stampRepository.setDefault(stampId);
    }

    /**
     * Use stamp
     *
     * <p>20261019-安全加固（SEC-02-02）：两处收敛到登录态。
     * <ol>
     *   <li>用印的印章必须属于当前登录人（原实现完全不查印章归属，
     *       可拿他人印章盖在自己的流程上）；</li>
     *   <li>使用人写登录态而非 {@code dto.getUserId()} —— 后者由请求体传入，
     *       可任意伪造，等于能往审计记录里写别人的名字。</li>
     * </ol>
     */
    @Transactional(rollbackFor = Exception.class)
    public Long useStamp(StampUsageDTO dto) {
        Long current = currentUserIdOrThrow();
        requireOwnedStamp(dto.getStampId(), "使用印章");
        log.info("Use stamp: stampId={}, instId={}, operator={} (入参 userId={} 已忽略)",
                dto.getStampId(), dto.getInstId(), current, dto.getUserId());

        WorkflowStampUsage usage = new WorkflowStampUsage();
        usage.setStampId(dto.getStampId());
        usage.setInstId(dto.getInstId());
        usage.setStepId(dto.getStepId());
        usage.setStampX(dto.getStampX());
        usage.setStampY(dto.getStampY());
        usage.setStampPage(dto.getStampPage() != null ? dto.getStampPage() : 1);
        usage.setUserId(current);
        usage.setCreateTime(LocalDateTime.now());

        usage = usageRepository.insert(usage);

        // 20260729-新增：写操作日志到 fe_wf_operate_log。
        try {
            processOperateLogService.addInstOperateLog(
                    dto.getInstId(), dto.getStepId(), null,
                    "USE_STAMP",
                    String.valueOf(current), null,
                    "使用签章",
                    null, null, null,
                    String.format("{\"stampId\":%d,\"stampX\":%s,\"stampY\":%s,\"page\":%d}",
                            dto.getStampId(),
                            dto.getStampX() != null ? dto.getStampX().toString() : "null",
                            dto.getStampY() != null ? dto.getStampY().toString() : "null",
                            dto.getStampPage() != null ? dto.getStampPage() : 1));
        } catch (Exception logErr) {
            log.warn("[签章] 操作日志写入失败（不影响盖章）: instId={}, err={}", dto.getInstId(), logErr.getMessage());
        }

        return usage.getId();
    }

    /**
     * Get stamp usage record list
     *
     * <p>⚠️ <b>SEC-02-02 未覆盖项（刻意保留）</b>：本方法按 instId 返回该实例上的
     * 全部用印记录，不做归属校验。这是<b>有意为之</b>：审批是多方参与的，
     * 后续节点的处理人需要看到前序节点已盖的章，简单按「只返回本人用印」收紧
     * 会打断正常审批视图。正确的判据应是「调用人是否为该实例的参与者」，
     * 与流程引擎的任务办理人校验（SEC-23-01/02/13 已落地的那套）同源，
     * 需要产品确认可见范围后再实施，故本轮不动。
     */
    public List<StampUsageDTO> getUsageList(String instId) {
        List<WorkflowStampUsage> usages = usageRepository.selectByInstId(instId);
        return usages.stream().map(this::convertUsageToDTO).collect(Collectors.toList());
    }

    /**
     * Get instance's stamp list
     *
     * <p>见 {@link #getUsageList} 的 SEC-02-02 未覆盖说明（同样是刻意保留）。
     */
    public List<StampUsageDTO> getInstStamps(String instId) {
        return getUsageList(instId);
    }

    /**
     * Get step's stamp list
     *
     * <p>见 {@link #getUsageList} 的 SEC-02-02 未覆盖说明（同样是刻意保留）。
     */
    public List<StampUsageDTO> getStepStamps(String instId, String stepId) {
        List<WorkflowStampUsage> usages = usageRepository.selectByInstIdAndStepId(instId, stepId);
        return usages.stream().map(this::convertUsageToDTO).collect(Collectors.toList());
    }

    /**
     * Delete stamp usage record
     *
     * <p>⚠️ <b>SEC-02-02 未覆盖项</b>：本方法仍无归属校验，任意登录用户可删他人用印记录。
     * 未在本轮修复的原因：{@code WorkflowStampUsageRepository} 只有
     * {@code selectByInstId / selectByInstIdAndStepId / insert / updateById}，
     * <b>没有按主键查询的方法</b>，要校验归属必须先给仓储接口新增 selectById
     * 及其适配实现 —— 属于跨层改动，且需先确认「用印记录是否属于删除人」
     * 还是「属于实例发起人」，故留待与上面几个查询接口一并处理。
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteUsage(Long usageId) {
        log.info("Delete stamp usage record: usageId={}", usageId);
        WorkflowStampUsage usage = new WorkflowStampUsage();
        usage.setId(usageId);
        usage.setDelFlag(1);
        usageRepository.updateById(usage);
    }

    private WorkflowStampDTO convertToDTO(WorkflowStamp po) {
        if (po == null) {
            return null;
        }
        WorkflowStampDTO dto = new WorkflowStampDTO();
        dto.setId(po.getId());
        dto.setUserId(po.getUserId());
        dto.setStampName(po.getStampName());
        dto.setStampPath(po.getStampPath());
        dto.setStampType(po.getStampType());
        dto.setIsDefault(po.getIsDefault());
        dto.setWidth(po.getWidth());
        dto.setHeight(po.getHeight());
        return dto;
    }

    private StampUsageDTO convertUsageToDTO(WorkflowStampUsage po) {
        if (po == null) {
            return null;
        }
        StampUsageDTO dto = new StampUsageDTO();
        dto.setId(po.getId());
        dto.setStampId(po.getStampId());
        dto.setInstId(po.getInstId());
        dto.setStepId(po.getStepId());
        dto.setStampX(po.getStampX());
        dto.setStampY(po.getStampY());
        dto.setStampPage(po.getStampPage());
        dto.setUserId(po.getUserId());
        WorkflowStamp stamp = stampRepository.selectById(po.getStampId());
        if (stamp != null) {
            dto.setStampName(stamp.getStampName());
            dto.setStampPath(stamp.getStampPath());
        }
        return dto;
    }
}
