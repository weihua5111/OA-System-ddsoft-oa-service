package org.flowengine.studio.application;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.studio.domain.NodePatchApplier;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantIsolationGuard;
import org.flowengine.studio.application.support.StudioPreviewCacheInvalidator;
import org.flowengine.studio.domain.model.entity.StudioCanvas;
import org.flowengine.studio.domain.model.entity.StudioMember;
import org.flowengine.studio.domain.model.entity.StudioPage;
import org.flowengine.studio.domain.model.entity.StudioProject;
import org.flowengine.studio.domain.repository.StudioCanvasRepository;
import org.flowengine.studio.domain.repository.StudioCollabRepository;
import org.flowengine.studio.domain.repository.StudioEventRepository;
import org.flowengine.studio.domain.repository.StudioPageRepository;
import org.flowengine.studio.domain.repository.StudioProjectRepository;
import org.flowengine.studio.domain.repository.StudioVariableRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Studio 页面应用服务（DDD Application 层）
 * <p>
 * 承载编辑器的核心读写路径：页面列表、页面内容保存、页面排序。
 * 页进回收站 / 恢复 / 彻底删除时级联事件与页面变量。
 *
 */
@Slf4j
@RequiredArgsConstructor
@Service
public class StudioPageApplicationService {

    private final StudioPageRepository studioPageRepository;
    private final StudioEventRepository studioEventRepository;
    private final StudioVariableRepository studioVariableRepository;
    /** 页面归属校验统一入口 */
    private final StudioAccessGuard studioAccessGuard;
    /**
     * 预览包缓存精准失效器。
     * <p>
     * 20261214（清单 P0-5）：原先写接口靠 Controller 上的 {@code @CacheEvict(allEntries = true)}
     * 全清，保存一次就把所有项目的预览包缓存打掉。改为在这里按「本次真正动过的 projectId」精准失效 ——
     * 页面写路径本来就已经把项目 ID 读出来了（exist.getProjectId()），不必再回 Controller 猜。
     */
    private final StudioPreviewCacheInvalidator previewCacheInvalidator;
    /** 能力写入口的项目归属校验（创建人或 studio_member 成员） */
    private final StudioProjectRepository studioProjectRepository;
    private final StudioCanvasRepository studioCanvasRepository;
    private final StudioCollabRepository studioCollabRepository;

    /**
     * 单页内容字符数上限。
     * 2000 节点的快照约 0.5–2MB，8MB 已留出 4 倍余量。
     * 设上限是为了防止异常数据（如误把大量图片 dataURL 写进节点）拖垮数据库与网络。
     * 这里用字符数而非字节数判断 —— 转成字节要完整复制一次大字符串，代价不值得；
     * 中文字符在 JSON 中会被转义为「反斜杠 u 加四位十六进制」的形式，实际字节数约为字符数的 6 倍，
     * 因此字符数上限按 8MB / 6 的保守值取整。
     */
    private static final int MAX_CONTENT_CHARS = 1_400_000;

    /** 默认页面尺寸，新建页面未指定时使用 */
    private static final int DEFAULT_PAGE_WIDTH = 1440;
    private static final int DEFAULT_PAGE_HEIGHT = 900;
    private static final ObjectMapper PATCH_JSON = new ObjectMapper();

    /**
     * 默认页面名，新建页面未指定名称时使用。
     * <p>
     * 与画布、文件夹各自持有默认名是同一口径 ——
     * 默认文案由后端决定，前端新建时不必自己拼一个再发过来。
     * 取值与建项目时首个页面用的名字保持一致。
     */
    private static final String DEFAULT_PAGE_NAME = "页面 1";

    /** 查询某项目的页面列表（不含 content 大字段；G4-4 校验项目归属） */
    public List<StudioPage> selectListByProject(Long projectId) {
        return selectListByProject(projectId, false);
    }

    /**
     * 查询某项目的页面列表，可选是否带回「首页 content」。
     * <p>
     * 编辑器首屏要的是「页面列表 + 默认打开那一页的内容」。原先必须等列表返回后
     * 再单发一次 {@code GET /studio/page/{id}} 才能拿到首页内容，等于把首屏关键路径
     * 拉长了整整一跳（清单 A1）。
     * <p>
     * 这里只给<b>排序第一页</b>附带 content：
     * <ul>
     *   <li>只多查一行、只多传一页的大字段，接口体积可控；</li>
     *   <li>不带全量 content —— 25 页全量序列化会让前端一次性 parse 几十 MB，
     *       把「少一次跳」换成「更慢的首屏」，得不偿失。</li>
     * </ul>
     * {@code withFirstContent=false}（默认）时行为与改造前逐字一致，老调用方不受影响。
     *
     * @param projectId        项目 ID
     * @param withFirstContent true = 给 sort_order 升序的第一页带上 content
     */
    public List<StudioPage> selectListByProject(Long projectId, boolean withFirstContent) {
        if (projectId == null) {
            throw new ServiceException("项目ID不能为空");
        }
        studioAccessGuard.assertAccessible(projectId);
        List<StudioPage> pages = studioPageRepository.selectListByProject(projectId);
        if (!withFirstContent || pages.isEmpty()) {
            return pages;
        }
        // 列表已按 sort_order 升序返回，第一页即前端默认打开的那一页
        StudioPage first = pages.get(0);
        if (first.getId() != null) {
            // 只读 content 一列，避免为补这一页再整行读一次
            first.setContent(studioPageRepository.selectContentById(first.getId()));
        }
        return pages;
    }

    /** 预览包：含 content。；G4-4 校验项目归属 */
    public List<StudioPage> selectListWithContentByProject(Long projectId) {
        if (projectId == null) {
            throw new ServiceException("项目ID不能为空");
        }
        studioAccessGuard.assertAccessible(projectId);
        return studioPageRepository.selectListWithContentByProject(projectId);
    }

    /**
     * 查询项目下页面的最大修订号（preview-bundle ETag 用）。
     * 页面保存只递增页面 revision，ETag 若不涉及它，只改页面不动项目时
     * 会被 304 缓存命中旧内容，故 ETag 需组合项目 revision 与页面最大 revision。
     */
    public int selectMaxPageRevision(Long projectId) {
        if (projectId == null) {
            throw new ServiceException("项目ID不能为空");
        }
        studioAccessGuard.assertAccessible(projectId);
        Integer maxRevision = studioPageRepository.selectMaxRevisionByProject(projectId);
        return maxRevision == null ? 0 : maxRevision;
    }

    /** 查询页面详情（含 content；G4-4 校验页面所属项目归属） */
    public StudioPage selectById(Long id) {
        StudioPage page = studioPageRepository.selectById(id);
        if (page == null) {
            throw new ServiceException("页面不存在或已被删除");
        }
        studioAccessGuard.assertAccessible(page.getProjectId());
        return page;
    }

    /**
     * 新建页面（G4-4：必须属于当前用户的项目）
     * <p>
     * sortOrder 由服务端统一分配（取当前最大值 +1），
     * 不接受前端传入 —— 并发新建时前端各自算出的序号会撞车，导致排序不稳定。
     * <p>
     * 名称改为缺省兜底，与画布、文件夹一致。
     * 原先缺名直接抛「页面名称不能为空」，逼着前端自己拼一个默认名再发过来，
     * 结果默认文案的真相源落在前端 —— 后端常量改了前端不会跟。
     */
    @Transactional(rollbackFor = Exception.class)
    public Long insert(StudioPage entity) {
        if (entity.getProjectId() == null) {
            throw new ServiceException("所属项目ID不能为空");
        }
        studioAccessGuard.assertAccessible(entity.getProjectId());
        if (StringUtils.isBlank(entity.getPageName())) {
            entity.setPageName(DEFAULT_PAGE_NAME);
        }
        if (entity.getPageName().length() > 200) {
            throw new ServiceException("页面名称不能超过 200 个字符");
        }
        if (entity.getWidth() == null) {
            entity.setWidth(DEFAULT_PAGE_WIDTH);
        }
        if (entity.getHeight() == null) {
            entity.setHeight(DEFAULT_PAGE_HEIGHT);
        }
        if (entity.getSortOrder() == null) {
            Integer max = studioPageRepository.selectMaxSortOrder(entity.getProjectId());
            entity.setSortOrder(max == null ? 1 : max + 1);
        }
        entity.setCreateBy(LoginHelper.getUserIdStr());
        entity.setCreateTime(LocalDateTime.now());
        entity.setUpdateBy(entity.getCreateBy());
        entity.setUpdateTime(entity.getCreateTime());
        entity.setDelFlag("0");
        entity.setRevision(0);
        if (StringUtils.isBlank(entity.getContent())) {
            // 空页面内容用空数组结构占位，前端拿到后可直接解析，不必判 null
            entity.setContent("{\"nodes\":[],\"components\":[],\"tokenCollections\":[]}");
        } else {
            // 新建若带了内嵌事件，同样 strip，避免首存双写。
            entity.setContent(StudioPageContentSanitizer.stripRuntimeEvents(entity.getContent()));
            if (entity.getContent().length() > MAX_CONTENT_CHARS) {
                throw new ServiceException("页面内容过大，请拆分为多个页面后再保存");
            }
        }
        studioPageRepository.insert(entity);
        // 新增页面改变项目结构，精准失效该项目预览包（不再全清）
        previewCacheInvalidator.evictProject(entity.getProjectId());
        return entity.getId();
    }

    /**
     * 以指定员工身份在有权限的项目中新建页面（AI 能力 studio.page.create 的领域写入口）。
     * <p>
     * 20261227-chenweihua：与 legacy {@link #insert(StudioPage)} 语义对齐（名称/尺寸缺省、
     * sortOrder 自增、content 缺省占位与去运行时事件、revision=0），并补齐 canvasId / sortOrder /
     * content / background 可选字段；旧 6 参签名保留并委托完整重载，既有 Action 调用方不回归。
     * 显式身份归属校验沿用 owned 口径（管理员 / 创建人 / 未删除成员）。
     *
     * @return 新页面实体（ID 已由仓储回填）
     */
    @Transactional(rollbackFor = Exception.class)
    public StudioPage createOwned(String tenantId, Long userId, Long projectId, String pageName,
                                  Integer width, Integer height) {
        return createOwned(tenantId, userId, projectId, pageName, width, height, null, null, null, null);
    }

    /**
     * 20261227-chenweihua：页面创建完整入口（与 legacy StudioPageService.insert 同构语义）。
     * canvasId 未传时回退项目首个活跃画布（兼容既有 AI 调用方）；其余字段缺省值与 legacy 一致：
     * 名称缺省「页面 1」、尺寸 1440×900、sortOrder 取当前最大值 +1、content 缺省空页面占位结构。
     */
    @Transactional(rollbackFor = Exception.class)
    public StudioPage createOwned(String tenantId, Long userId, Long projectId, String pageName,
                                  Integer width, Integer height, Long canvasId, Integer sortOrder,
                                  String content, String background) {
        TenantIsolationGuard.requireTenantForRequest(tenantId, "StudioPageApplicationService.createOwned");
        if (userId == null) {
            throw new ServiceException("缺少当前员工身份");
        }
        if (projectId == null) {
            throw new ServiceException("所属项目ID不能为空");
        }
        studioAccessGuard.assertAccessibleOwned(projectId, userId, false);
        String name = StringUtils.isBlank(pageName) ? DEFAULT_PAGE_NAME : pageName;
        if (name.length() > 200) {
            throw new ServiceException("页面名称不能超过 200 个字符");
        }
        int w = width == null ? DEFAULT_PAGE_WIDTH : width;
        int h = height == null ? DEFAULT_PAGE_HEIGHT : height;
        Integer order = sortOrder;
        if (order == null) {
            Integer max = studioPageRepository.selectMaxSortOrder(projectId);
            order = max == null ? 1 : max + 1;
        }
        String body;
        if (StringUtils.isBlank(content)) {
            // 空页面内容用空数组结构占位，前端拿到后可直接解析，不必判 null
            body = "{\"nodes\":[],\"components\":[],\"tokenCollections\":[]}";
        } else {
            body = StudioPageContentSanitizer.stripRuntimeEvents(content);
            if (body.length() > MAX_CONTENT_CHARS) {
                throw new ServiceException("页面内容过大，请拆分为多个页面后再保存");
            }
        }
        Long targetCanvasId = canvasId;
        if (targetCanvasId == null) {
            List<StudioCanvas> canvases = studioCanvasRepository.selectListByProject(projectId);
            targetCanvasId = canvases == null || canvases.isEmpty() ? null : canvases.get(0).getId();
        }
        String uid = String.valueOf(userId);
        LocalDateTime now = LocalDateTime.now();
        StudioPage entity = new StudioPage()
                .setProjectId(projectId)
                .setCanvasId(targetCanvasId)
                .setPageName(name)
                .setSortOrder(order)
                .setWidth(w)
                .setHeight(h)
                .setBackground(background)
                .setContent(body)
                .setRevision(0)
                .setCreateBy(uid)
                .setCreateTime(now)
                .setUpdateBy(uid)
                .setUpdateTime(now)
                .setDelFlag("0");
        studioPageRepository.insert(entity);
        // 新增页面改变项目结构，精准失效该项目预览包（不再全清）
        previewCacheInvalidator.evictProject(projectId);
        return entity;
    }

    /** 能力 STUDIO_SCOPE：项目创建人或 studio_member 中未逻辑删除的成员。 */
    private boolean canAccessProject(StudioProject project, String uid) {
        if (uid.equals(project.getCreateBy())) {
            return true;
        }
        StudioMember member = studioCollabRepository.findMember(String.valueOf(project.getId()), uid);
        return member != null && !Integer.valueOf(1).equals(member.getDelFlag());
    }

    /**
     * 更新页面（含内容快照）
     * <p>
     * 这是编辑器调用最频繁的接口，做两件事：
     * 1. 内容大小校验 —— 超限直接拒绝并给出可理解的提示，而不是让数据库报错；
     * 2. 乐观锁 —— revision 不匹配说明另一会话已保存过，此时抛异常让前端提示用户，
     *    绝不静默覆盖（编辑器是长会话，静默覆盖会真实丢数据）。
     * <p>
     * 必须返回保存后的新 revision。
     * 乐观锁每成功一次就把 revision 加 1，若前端拿不到新值，它第二次保存仍会带上旧值，
     * 结果必然命中「已被其他会话修改」—— 编辑器只能保存一次。
     * 让写接口把新的并发令牌回给调用方，是乐观锁能连续工作的前提。
     * <p>
     * 落库前 strip content 内 events/variables（独立表为权威源，防双写）。
     *
     * @return 保存后的新 revision
     */
    @Transactional(rollbackFor = Exception.class)
    public int update(StudioPage entity) {
        // 这里原作者刻意用 System.out.println，
        //    因为 logback-plus.xml 的 console appender 配了 <level>ERROR</level>，
        //    log.info/debug 在控制台不上屏。
        //    但 System.out 不受日志框架管控：不能按包调级别、不能落文件、
        //    不参与异步与脱敏，生产上等于把内部状态裸打到 stdout。
        //    现已改为 log.debug —— 调试时把 o.flowengine.studio 调成 DEBUG 即可看到，
        //    且会进 sys-console.log 文件，比 println 更可控。
        // 强制输出，便于在控制台直接确认页面保存是否真的到达后端。
        log.debug("[StudioPage] 保存请求: pageId=" + entity.getId()
                + ", revision=" + entity.getRevision()
                + ", contentLength=" + (entity.getContent() == null ? "null" : entity.getContent().length()));
        if (entity.getId() == null) {
            log.debug("[StudioPage] 保存失败: 页面ID不能为空");
            throw new ServiceException("页面ID不能为空");
        }
        // 更新前校验页面所属项目归属
        StudioPage exist = studioPageRepository.selectById(entity.getId());
        if (exist == null) {
            log.debug("[StudioPage] 保存失败: 页面不存在或已被删除, pageId=" + entity.getId());
            throw new ServiceException("页面不存在或已被删除");
        }
        try {
            studioAccessGuard.assertAccessible(exist.getProjectId());
        } catch (Exception e) {
            log.debug("[StudioPage] 保存失败: 项目权限校验不通过, pageId=" + entity.getId() +
                    ", projectId=" + exist.getProjectId());
            throw e;
        }
        if (entity.getRevision() == null) {
            log.debug("[StudioPage] 保存失败: 缺少版本号, pageId=" + entity.getId());
            throw new ServiceException("缺少版本号，无法保存");
        }
        if (entity.getContent() != null) {
            entity.setContent(StudioPageContentSanitizer.stripRuntimeEvents(entity.getContent()));
            if (entity.getContent().length() > MAX_CONTENT_CHARS) {
                log.debug("[StudioPage] 保存失败: 页面内容过大, pageId=" + entity.getId() +
                        ", contentLength=" + entity.getContent().length() + ", maxAllowed=" + MAX_CONTENT_CHARS);
                throw new ServiceException("页面内容过大，请拆分为多个页面后再保存");
            }
        }
        if (StringUtils.isNotBlank(entity.getPageName()) && entity.getPageName().length() > 200) {
            log.debug("[StudioPage] 保存失败: 页面名称过长, pageId=" + entity.getId() +
                    ", nameLength=" + entity.getPageName().length());
            throw new ServiceException("页面名称不能超过 200 个字符");
        }
        entity.setUpdateBy(LoginHelper.getUserIdStr());
        int rows = studioPageRepository.updateWithRevision(entity);
        if (rows == 0) {
            log.debug("[StudioPage] 保存失败: 乐观锁冲突, pageId=" + entity.getId() +
                    ", clientRevision=" + entity.getRevision() + ", dbRevision=" + exist.getRevision());
            throw new ServiceException("该页面已被其他会话修改，请刷新后重试");
        }
        // 仓储实现固定按 +1 递增，这里与之一致；若将来改成别的递增策略，两处必须同步
        log.debug("[StudioPage] 保存成功: pageId=" + entity.getId()
                + ", newRevision=" + (entity.getRevision() + 1));
        // 保存后精准失效该项目的预览包（不再 allEntries 全清）
        previewCacheInvalidator.evictProject(exist.getProjectId());
        return entity.getRevision() + 1;
    }

    /**
     * 页面按 id 差分保存（方案 (b)）。
     * <p>
     * 只接收「新增/变更的完整节点 upserts」与「被删节点 id deletes」，用 {@link NodePatchApplier}
     * 按 id 合入已有 content，再走与 update 相同的乐观锁落库。这样一次节点级编辑的上行
     * 从整页 838 KB 降为几 KB，服务端也不再每次整页覆盖写。
     * <p>
     * 契约与前端 buildNodePatch 对齐：非 nodes 顶层字段有变 / 差分覆盖全量时，前端会
     * 回退整页 PUT（update），不会走到这里 —— 本接口只负责「已差分的可靠补丁」。
     * 缺省时默认按空处理（upserts 空 = 只删；deletes 空 = 只增改），都不写时等同 noop，
     * 仍走一次乐观锁校验（若 revision 过期会正确报冲突，避免静默丢更新）。
     *
     * @return 保存后的新 revision
     * @throws ServiceException 页面不存在 / 权限不符 / 缺版本号 / 差分合并失败 / 内容过大 / 乐观锁冲突
     */
    @Transactional(rollbackFor = Exception.class)
    public int updateByPatch(Long id, Integer revision, List<String> upsertsJson, Set<String> deletes, String viewJson) {
        log.debug("[StudioPage] 保存补丁请求: pageId=" + id
                + ", revision=" + revision
                + ", upserts=" + (upsertsJson == null ? 0 : upsertsJson.size())
                + ", deletes=" + (deletes == null ? 0 : deletes.size())
                + ", hasView=" + (viewJson != null));
        if (id == null) {
            log.debug("[StudioPage] 保存补丁失败: 页面ID不能为空");
            throw new ServiceException("页面ID不能为空");
        }
        StudioPage exist = studioPageRepository.selectById(id);
        if (exist == null) {
            log.debug("[StudioPage] 保存补丁失败: 页面不存在或已被删除, pageId=" + id);
            throw new ServiceException("页面不存在或已被删除");
        }
        try {
            studioAccessGuard.assertAccessible(exist.getProjectId());
        } catch (Exception e) {
            log.debug("[StudioPage] 保存补丁失败: 项目权限校验不通过, pageId=" + id +
                    ", projectId=" + exist.getProjectId());
            throw e;
        }
        return applyPatchAndSave(exist, revision, upsertsJson, deletes, viewJson, LoginHelper.getUserIdStr());
    }

    /**
     * 显式身份页面保存入口：供 AI Action 在审批通过后以申请人身份执行。
     * <p>
     * 只覆盖显式传入的字段，沿用 {@link #update(StudioPage)} 的内容清洗、大小上限、
     * 乐观锁与预览包缓存失效规则。
     */
    @Transactional(rollbackFor = Exception.class)
    public int updateOwned(String tenantId, Long userId, boolean admin, Long pageId, Integer revision,
                           String pageName, Integer width, Integer height, String background, String content) {
        TenantIsolationGuard.requireTenantForRequest(tenantId, "StudioPageApplicationService.updateOwned");
        if (userId == null) {
            throw new ServiceException("缺少当前员工身份");
        }
        if (pageId == null) {
            throw new ServiceException("页面ID不能为空");
        }
        StudioPage exist = studioPageRepository.selectById(pageId);
        if (exist == null) {
            throw new ServiceException("页面不存在或已被删除");
        }
        studioAccessGuard.assertAccessibleOwned(exist.getProjectId(), userId, admin);
        if (revision == null) {
            throw new ServiceException("缺少版本号，无法保存");
        }
        if (pageName == null && width == null && height == null && background == null && content == null) {
            throw new ServiceException("至少提供一个可修改字段");
        }
        if (pageName != null) {
            String name = pageName.trim();
            if (name.isEmpty()) {
                throw new ServiceException("页面名称不能为空");
            }
            if (name.length() > 200) {
                throw new ServiceException("页面名称不能超过 200 个字符");
            }
            pageName = name;
        }
        if (width != null && (width < 100 || width > 20_000)) {
            throw new ServiceException("页面宽度必须在 100 到 20000 之间");
        }
        if (height != null && (height < 100 || height > 20_000)) {
            throw new ServiceException("页面高度必须在 100 到 20000 之间");
        }
        if (background != null && background.length() > 255) {
            throw new ServiceException("页面背景配置不能超过 255 个字符");
        }
        if (content != null) {
            content = StudioPageContentSanitizer.stripRuntimeEvents(content);
            if (content.length() > MAX_CONTENT_CHARS) {
                throw new ServiceException("页面内容过大，请拆分为多个页面后再保存");
            }
        }
        StudioPage entity = new StudioPage()
                .setId(pageId)
                .setRevision(revision)
                .setPageName(pageName)
                .setWidth(width)
                .setHeight(height)
                .setBackground(background)
                .setContent(content)
                .setUpdateBy(String.valueOf(userId));
        int rows = studioPageRepository.updateWithRevision(entity);
        if (rows == 0) {
            throw new ServiceException("该页面已被其他会话修改，请刷新后重试");
        }
        previewCacheInvalidator.evictProject(exist.getProjectId());
        return revision + 1;
    }

    /**
     * 显式身份页面补丁入口：把节点 upserts 与被删节点 id 合入现有 content，
     * 复用与整页保存相同的内容清洗、大小上限、乐观锁与预览包缓存失效。
     */
    @Transactional(rollbackFor = Exception.class)
    public int patchOwned(String tenantId, Long userId, boolean admin, Long pageId, Integer revision,
                          List<Map<String, Object>> upserts, List<String> deletes, Map<String, Object> view) {
        TenantIsolationGuard.requireTenantForRequest(tenantId, "StudioPageApplicationService.patchOwned");
        if (userId == null) {
            throw new ServiceException("缺少当前员工身份");
        }
        if (pageId == null) {
            throw new ServiceException("页面ID不能为空");
        }
        StudioPage exist = studioPageRepository.selectById(pageId);
        if (exist == null) {
            throw new ServiceException("页面不存在或已被删除");
        }
        studioAccessGuard.assertAccessibleOwned(exist.getProjectId(), userId, admin);
        if (revision == null) {
            throw new ServiceException("缺少版本号，无法保存");
        }
        List<String> upsertsJson = serializeNodes(upserts);
        String viewJson = serializeView(view);
        Set<String> deleteIds = deletes == null ? Set.of() : new LinkedHashSet<>(deletes);
        return applyPatchAndSave(exist, revision, upsertsJson, deleteIds, viewJson, String.valueOf(userId));
    }

    /**
     * 显式身份读取页面：供版本快照等 AI 应用服务复用同一套租户/归属校验。
     */
    public StudioPage selectOwned(String tenantId, Long userId, boolean admin, Long pageId) {
        TenantIsolationGuard.requireTenantForRequest(tenantId, "StudioPageApplicationService.selectOwned");
        if (userId == null) {
            throw new ServiceException("缺少当前员工身份");
        }
        if (pageId == null) {
            throw new ServiceException("页面ID不能为空");
        }
        StudioPage page = studioPageRepository.selectById(pageId);
        if (page == null) {
            throw new ServiceException("页面不存在或已被删除");
        }
        studioAccessGuard.assertAccessibleOwned(page.getProjectId(), userId, admin);
        return page;
    }

    private int applyPatchAndSave(StudioPage exist, Integer revision, List<String> upsertsJson,
                                  Set<String> deletes, String viewJson, String operator) {
        if (revision == null) {
            throw new ServiceException("缺少版本号，无法保存");
        }
        List<String> safeUpserts = upsertsJson == null ? List.of() : upsertsJson;
        Set<String> safeDeletes = deletes == null ? Set.of() : deletes;
        String merged;
        try {
            merged = NodePatchApplier.apply(exist.getContent(), safeUpserts, safeDeletes, viewJson);
        } catch (IllegalArgumentException e) {
            log.debug("[StudioPage] 保存补丁失败: 差分合并被拒, pageId=" + exist.getId() + ", error=" + e.getMessage());
            throw new ServiceException("保存补丁失败: " + e.getMessage());
        }
        merged = StudioPageContentSanitizer.stripRuntimeEvents(merged);
        if (merged.length() > MAX_CONTENT_CHARS) {
            log.debug("[StudioPage] 保存补丁失败: 页面内容过大, pageId=" + exist.getId()
                    + ", contentLength=" + merged.length() + ", maxAllowed=" + MAX_CONTENT_CHARS);
            throw new ServiceException("页面内容过大，请拆分为多个页面后再保存");
        }
        StudioPage entity = new StudioPage();
        entity.setId(exist.getId());
        entity.setRevision(revision);
        entity.setContent(merged);
        entity.setUpdateBy(operator);
        int rows = studioPageRepository.updateWithRevision(entity);
        if (rows == 0) {
            log.debug("[StudioPage] 保存补丁失败: 乐观锁冲突, pageId=" + exist.getId()
                    + ", clientRevision=" + revision + ", dbRevision=" + exist.getRevision());
            throw new ServiceException("该页面已被其他会话修改，请刷新后重试");
        }
        log.debug("[StudioPage] 保存补丁成功: pageId=" + exist.getId() + ", newRevision=" + (revision + 1));
        previewCacheInvalidator.evictProject(exist.getProjectId());
        return revision + 1;
    }

    private static List<String> serializeNodes(List<Map<String, Object>> upserts) {
        if (upserts == null || upserts.isEmpty()) {
            return List.of();
        }
        List<String> out = new ArrayList<>(upserts.size());
        for (Map<String, Object> node : upserts) {
            if (node == null) {
                continue;
            }
            try {
                out.add(PATCH_JSON.writeValueAsString(node));
            } catch (JsonProcessingException e) {
                throw new ServiceException("节点补丁序列化失败: " + e.getOriginalMessage());
            }
        }
        return out;
    }

    private static String serializeView(Map<String, Object> view) {
        if (view == null || view.isEmpty()) {
            return null;
        }
        try {
            return PATCH_JSON.writeValueAsString(view);
        } catch (JsonProcessingException e) {
            throw new ServiceException("视口参数序列化失败: " + e.getOriginalMessage());
        }
    }

    /**
     * 批量更新页面排序
     *
     * 排序不参与乐观锁 —— 它只影响列表顺序，
     * 与内容编辑互不冲突，若加版本校验会让"拖动排序"这种轻操作频繁失败。
     * <p>
     * 20261214（清单 D3）：原先在事务内对每条排序做 selectById + 归属校验 + updateSortOrder，
     * 数据库往返次数与页数成正比（26 页 = 52 次以上）。现在合并为：
     * ① 一次列裁剪批量取回 id→projectId；② 对去重后的项目集合一次性校验归属；
     * ③ 一次批量 update。事务内往返降到常数级。
     */
    @Transactional(rollbackFor = Exception.class)
    public void updateSortOrders(List<Map<String, Object>> orders) {
        if (orders == null || orders.isEmpty()) {
            return;
        }
        // 同一 id 出现多次时以最后一条为准（与逐条 update 的先后覆盖语义一致）
        Map<Long, Integer> sortOrders = new LinkedHashMap<>();
        for (Map<String, Object> item : orders) {
            Object idObj = item.get("id");
            Object orderObj = item.get("sortOrder");
            if (idObj == null || orderObj == null) {
                continue;
            }
            Long id;
            Integer sortOrder;
            try {
                id = Long.valueOf(String.valueOf(idObj));
                sortOrder = Integer.valueOf(String.valueOf(orderObj));
            } catch (NumberFormatException e) {
                log.warn("[StudioPage] 跳过非法排序参数: {}", item);
                continue;
            }
            sortOrders.put(id, sortOrder);
        }
        if (sortOrders.isEmpty()) {
            return;
        }
        // 只查 id / project_id：排序不需要页内容
        Map<Long, Long> projectByPageId = studioPageRepository.selectProjectIdsByIds(sortOrders.keySet());
        if (projectByPageId.isEmpty()) {
            // 全部页都不存在（或都已删除）时什么都不做，与原先 selectById 返回 null 的分支一致
            return;
        }
        // 去重后一次校验；不再逐条查项目、逐条校验
        Set<Long> projectIds = new LinkedHashSet<>(projectByPageId.values());
        studioAccessGuard.assertProjectsAccessible(projectIds);
        Map<Long, Integer> existingOnly = new LinkedHashMap<>(projectByPageId.size());
        for (Long id : sortOrders.keySet()) {
            if (projectByPageId.containsKey(id)) {
                existingOnly.put(id, sortOrders.get(id));
            }
        }
        studioPageRepository.updateSortOrders(existingOnly);
        for (Long projectId : projectIds) {
            previewCacheInvalidator.evictProject(projectId);
        }
    }

    /** 批量软删进回收站（画布内至少留一页；G4-4 校验页面归属）。 */
    @Transactional(rollbackFor = Exception.class)
    public void softDeleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的页面");
        }
        // 一次列裁剪批量读（不含 content），替代逐条 selectById
        Map<Long, StudioPage> pageById = new LinkedHashMap<>();
        for (StudioPage row : studioPageRepository.selectLiteByIds(ids)) {
            pageById.put(row.getId(), row);
        }
        Map<Long, Integer> deletePerCanvas = new LinkedHashMap<>();
        Set<Long> projectIds = new LinkedHashSet<>();
        for (Long id : ids) {
            StudioPage page = pageById.get(id);
            if (page == null || page.getDeletedAt() != null) {
                throw new ServiceException("页面不存在或已在回收站");
            }
            if (page.getCanvasId() == null) {
                throw new ServiceException("页面缺少归属画布");
            }
            projectIds.add(page.getProjectId());
            deletePerCanvas.merge(page.getCanvasId(), 1, Integer::sum);
        }
        // 去重后的项目集合一次校验（原先每条页面校验一次）
        studioAccessGuard.assertProjectsAccessible(projectIds);
        for (Map.Entry<Long, Integer> entry : deletePerCanvas.entrySet()) {
            int active = studioPageRepository.countActiveByCanvas(entry.getKey());
            if (active - entry.getValue() < 1) {
                throw new ServiceException("画布内至少保留一页，无法全部移入回收站");
            }
        }
        studioPageRepository.softDeleteByIds(ids);
        // 进回收站后仍可能被 GET 读到孤儿行；一并软删，恢复时再拉回。
        cascadeSoftDeleteRuntime(ids);
        evictProjects(projectIds);
    }

    /** 回收站列表。；G4-4 校验项目归属 */
    public List<StudioPage> selectTrashByProject(Long projectId) {
        if (projectId == null) {
            throw new ServiceException("项目ID不能为空");
        }
        studioAccessGuard.assertAccessible(projectId);
        return studioPageRepository.selectTrashByProject(projectId);
    }

    /** 从回收站恢复。；G4-4 校验页面归属 */
    @Transactional(rollbackFor = Exception.class)
    public void restoreByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要恢复的页面");
        }
        // 一次批量取回 id→projectId 后再校验，不再逐条 selectById（含 content）
        Map<Long, Long> projectByPageId = studioPageRepository.selectProjectIdsByIds(ids);
        studioAccessGuard.assertEntitiesAccessibleBatch(ids, batchIds -> projectByPageId, "页面");
        studioPageRepository.restoreByIds(ids);
        cascadeRestoreRuntime(ids);
        evictProjects(projectByPageId.values());
    }

    /** 回收站彻底删除。；G4-4 校验页面归属 */
    @Transactional(rollbackFor = Exception.class)
    public void purgeByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要彻底删除的页面");
        }
        Map<Long, Long> projectByPageId = studioPageRepository.selectProjectIdsByIds(ids);
        studioAccessGuard.assertEntitiesAccessibleBatch(ids, batchIds -> projectByPageId, "页面");
        // 进站时已软删过；再跑一遍幂等，覆盖「未级联的旧数据」。
        cascadeSoftDeleteRuntime(ids);
        studioPageRepository.purgeByIds(ids);
        evictProjects(projectByPageId.values());
    }

    /** 批量硬删（兼容旧调用 / 级联）；G4-4 校验页面归属。新 UI 走 softDeleteByIds */
    @Transactional(rollbackFor = Exception.class)
    public void deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的页面");
        }
        Map<Long, Long> projectByPageId = studioPageRepository.selectProjectIdsByIds(ids);
        studioAccessGuard.assertEntitiesAccessibleBatch(ids, batchIds -> projectByPageId, "页面");
        cascadeSoftDeleteRuntime(ids);
        studioPageRepository.deleteByIds(ids);
        evictProjects(projectByPageId.values());
    }

    /** 级联删除某项目下的全部页面（由项目删除流程调用） */
    @Transactional(rollbackFor = Exception.class)
    public void deleteByProjectId(Long projectId) {
        if (projectId == null) {
            return;
        }
        studioEventRepository.deleteByProjectId(projectId);
        studioVariableRepository.deleteByProjectId(projectId);
        studioPageRepository.deleteByProjectId(projectId);
    }

    private void cascadeSoftDeleteRuntime(List<Long> pageIds) {
        studioEventRepository.deleteByPageIds(pageIds);
        studioVariableRepository.deleteByPageIds(pageIds);
    }

    private void cascadeRestoreRuntime(List<Long> pageIds) {
        studioEventRepository.restoreByPageIds(pageIds);
        studioVariableRepository.restoreByPageIds(pageIds);
    }

    /** 按项目集合精准失效预览包缓存（对应原先 Controller 上的 allEntries 全清）。 */
    private void evictProjects(java.util.Collection<Long> projectIds) {
        if (projectIds == null || projectIds.isEmpty()) {
            return;
        }
        for (Long projectId : new LinkedHashSet<>(projectIds)) {
            previewCacheInvalidator.evictProject(projectId);
        }
    }
}
