package org.flowengine.studio.application;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantIsolationGuard;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.studio.application.dto.StudioPreviewBundle;
import org.flowengine.studio.application.dto.StudioPreviewFingerprint;
import org.flowengine.studio.domain.model.entity.StudioCanvas;
import org.flowengine.studio.domain.model.entity.StudioPage;
import org.flowengine.studio.domain.model.entity.StudioProject;
import org.flowengine.studio.domain.repository.StudioPreviewFingerprintRepository;
import org.flowengine.studio.domain.repository.StudioProjectPreferenceRepository;
import org.flowengine.studio.domain.repository.StudioProjectRepository;
import org.flowengine.studio.domain.repository.StudioReleaseRepository;
import org.flowengine.studio.domain.repository.StudioViewSessionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * Studio 项目应用服务（DDD Application 层）
 * <p>
 * 编排领域对象与仓储，提供项目级 CRUD 能力。
 *
 */
@RequiredArgsConstructor
@Slf4j
@Service
public class StudioProjectApplicationService {

    private final StudioProjectRepository studioProjectRepository;
    /** 新建项目时自动创建首个页面，避免出现"有项目但无页面"的空壳状态 */
    private final StudioPageApplicationService studioPageApplicationService;
    /** 建项同时建默认画布，页面挂 canvas_id（文档 17 N1） */
    private final StudioCanvasApplicationService studioCanvasApplicationService;
    /** 删项目级联删文件夹（文档 17 C9） */
    private final StudioFolderApplicationService studioFolderApplicationService;
    /** 项目及子资源归属校验统一入口 */
    private final StudioAccessGuard studioAccessGuard;
    /** 删项目级联补全 6 个子表，避免孤儿数据 */
    private final StudioVersionApplicationService studioVersionApplicationService;
    private final StudioCommentApplicationService studioCommentApplicationService;
    private final StudioAssetApplicationService studioAssetApplicationService;
    private final StudioComponentApplicationService studioComponentApplicationService;
    private final StudioComponentSetApplicationService studioComponentSetApplicationService;
    private final StudioTokenCollectionApplicationService studioTokenCollectionApplicationService;
    /** 协作数据（op / 快照 / 成员 / 分享）由协作服务自己持有，清理由它做 */
    private final StudioCollabApplicationService studioCollabApplicationService;
    /** 视口与项目级偏好原先不在级联范围，删项目会留孤儿 */
    private final StudioViewSessionRepository studioViewSessionRepository;
    private final StudioProjectPreferenceRepository studioProjectPreferenceRepository;
    /** 预览保鲜指纹的三表聚合查询（浏览器端缓存的协商依据） */
    private final StudioPreviewFingerprintRepository studioPreviewFingerprintRepository;
    /** 删项目级联清理发布/导出记录 */
    private final StudioReleaseRepository studioReleaseRepository;

    /** 新建项目时的默认画布尺寸，对齐 1440×900 的常见桌面稿纸比例 */
    private static final int DEFAULT_CANVAS_WIDTH = 1440;
    private static final int DEFAULT_CANVAS_HEIGHT = 900;
    /** 首屏默认页名称 */
    private static final String DEFAULT_PAGE_NAME = "页面 1";
    private static final String DEFAULT_CANVAS_NAME = "画布";

    /**
     * 分页查询项目列表
     *
     * @param pageNum     当前页码
     * @param pageSize    每页条数
     * @param projectName 项目名称（模糊匹配，可为空）
     * @param projectType 项目类型（可为空；融合口径下前端已不再按类型筛选，留作兼容）
     * @param starred     是否收藏（可为空）
     */
    public IPage<StudioProject> selectPage(Integer pageNum, Integer pageSize,
                                           String projectName, String projectType, String starred) {
        // 非管理员只返回本人项目；管理员传 null 不过滤
        Long userId = LoginHelper.isAdmin() ? null : LoginHelper.getUserId();
        // M4 B3：端口纯化后此处按原口径重建 IPage（TableDataInfo 只取 rows/total，契约不变）
        PageResult<StudioProject> pr = studioProjectRepository.selectPage(
                pageNum, pageSize, projectName, projectType, starred, userId);
        Page<StudioProject> result = new Page<>(pageNum, pageSize);
        result.setTotal(pr.getTotal());
        result.setRecords(pr.getRows());
        fillPageCount(result.getRecords());
        return result;
    }

    /**
     * 回填列表行的页数。
     *
     * 列表页卡片要显示「N 页」。原先由前端对每一行再发一次
     * /project/{id}/pageCount —— 一页 24 张卡就是 25 个请求（后端日志实测：19:44:07 那批
     * 单条 3～44ms，整批累计约 300ms 的 DB 往返）。这里一次 GROUP BY 把本页所有页数带回来，
     * 请求数降到 1。页数只用于展示，不参与任何写路径。
     */
    private void fillPageCount(List<StudioProject> rows) {
        if (rows == null || rows.isEmpty()) {
            return;
        }
        List<Long> ids = rows.stream().map(StudioProject::getId).toList();
        Map<Long, Long> counts = studioProjectRepository.countPagesByProjectIds(ids);
        // 没有页面的项目不会出现在 GROUP BY 结果里，缺省补 0
        rows.forEach(row -> row.setPageCount(counts.getOrDefault(row.getId(), 0L)));
    }

    /**
     * 预览保鲜指纹（。
     * <p>
     * 指纹 = md5(项目 revision | 项目内容长度 | 三表行集指纹)。
     * 三表（页/画布/文件夹）的 revision/update_time 聚合成表指纹后，必须再叠加
     * 项目级信息：项目属性（背景色、库配置 libraryJson 等）全部存在主表列上、
     * 不进子表；其中 libraryJson 会随每次保存被重写成新 JSON，直接拼进字符串
     * 会让指纹随「无实质变化的保存」抖动，所以取它的长度做低成本区分量。
     * <p>
     * 不加服务端缓存的理由见仓储实现类注释：指纹是「数据是否已变」的权威判定，
     * 缓存窗口会让前端误判未变而渲染旧快照，恰违反其用途。
     * <p>
     * G4-4 归属校验与 selectById 同口径（匿名登录入口项目由守卫内部让位）。
     */
    public StudioPreviewFingerprint selectPreviewFingerprint(Long projectId) {
        StudioProject project = studioAccessGuard.assertProjectAccessible(projectId);
        if (project == null) {
            throw new ServiceException("项目不存在或已被删除");
        }
        long projectRevision = project.getRevision() == null ? 0L : project.getRevision();
        int libraryLen = project.getLibraryJson() == null ? 0 : project.getLibraryJson().length();
        String tableFingerprint = studioPreviewFingerprintRepository.selectTableFingerprint(projectId);
        String fingerprint = md5Hex(projectRevision + "|" + libraryLen + "|" + tableFingerprint);

        StudioPreviewFingerprint dto = new StudioPreviewFingerprint();
        dto.setProjectId(String.valueOf(projectId));
        dto.setProjectRevision(projectRevision);
        dto.setFingerprint(fingerprint);
        return dto;
    }

    /** JDK 自带 MD5（与 PostgreSQL md5() 同为 RFC 1321，两端结果等价） */
    private static String md5Hex(String raw) {
        try {
            byte[] digest = java.security.MessageDigest.getInstance("MD5")
                    .digest(raw.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            return java.util.HexFormat.of().formatHex(digest);
        } catch (java.security.NoSuchAlgorithmException e) {
            // JDK 必带 MD5；异常时用 hashCode 兜底（保证每次可算、两端一致性退化为「永远重拉」，安全侧）
            return Integer.toHexString(raw.hashCode());
        }
    }

    /**
     * 查询项目详情（G4-4：非管理员仅可访问本人项目）。
     */
    public StudioProject selectById(Long id) {
        StudioProject project = studioAccessGuard.assertProjectAccessible(id);
        if (project == null) {
            throw new ServiceException("项目不存在或已被删除");
        }
        return project;
    }

    /**
     * 预览冷路径一次拉齐：项目 + 全页 content + 画布 + 文件夹。
     * T29-02）
     */
    public StudioPreviewBundle loadPreviewBundle(Long projectId) {
        StudioProject project = selectById(projectId);
        StudioPreviewBundle bundle = new StudioPreviewBundle();
        bundle.setProject(project);
        bundle.setPages(studioPageApplicationService.selectListWithContentByProject(projectId));
        bundle.setCanvases(studioCanvasApplicationService.selectListByProject(projectId));
        bundle.setFolders(studioFolderApplicationService.selectListByProject(projectId));
        return bundle;
    }

    /**
     * 新建项目
     * <p>
     * 建项目同时建首个空页面。原因是编辑器打开项目后必须立刻有页面可渲染，
     * 若让前端在打开时再补建，会出现"首次保存前页面不存在"的竞态。
     * <p>
     * 先建默认画布，首页挂 canvasId（文档 17）。
     *
     * @return 新项目 ID
     */
    @Transactional(rollbackFor = Exception.class)
    public Long insert(StudioProject entity) {
        entity.validateForCreate();
        entity.setCreateBy(LoginHelper.getUserIdStr());
        entity.setCreateTime(LocalDateTime.now());
        entity.setUpdateBy(entity.getCreateBy());
        entity.setUpdateTime(entity.getCreateTime());
        entity.setDelFlag("0");
        entity.setRevision(0);
        entity.setStatus(StringUtils.isBlank(entity.getStatus()) ? "0" : entity.getStatus());
        entity.setStarred(StringUtils.isBlank(entity.getStarred()) ? "0" : entity.getStarred());
        if (entity.getCanvasWidth() == null) {
            entity.setCanvasWidth(DEFAULT_CANVAS_WIDTH);
        }
        if (entity.getCanvasHeight() == null) {
            entity.setCanvasHeight(DEFAULT_CANVAS_HEIGHT);
        }
        studioProjectRepository.insert(entity);

        StudioCanvas firstCanvas = new StudioCanvas()
                .setProjectId(entity.getId())
                .setCanvasName(DEFAULT_CANVAS_NAME)
                .setSortOrder(0)
                .setWidth(entity.getCanvasWidth())
                .setHeight(entity.getCanvasHeight());
        Long canvasId = studioCanvasApplicationService.insert(firstCanvas);

        StudioPage firstPage = new StudioPage()
                .setProjectId(entity.getId())
                .setCanvasId(canvasId)
                .setPageName(DEFAULT_PAGE_NAME)
                .setSortOrder(1)
                .setWidth(entity.getCanvasWidth())
                .setHeight(entity.getCanvasHeight());
        studioPageApplicationService.insert(firstPage);

        return entity.getId();
    }

    /**
     * 以指定员工身份新建设计项目（AI 能力 studio.project.create 的领域写入口）。
     * <p>
     * 20261227-chenweihua：与编辑器入口 {@link #insert(StudioProject)} 语义对齐——同样执行
     * {@link StudioProject#validateForCreate()} 校验、默认画布/首屏页面创建与默认值填充；
     * 区别仅在于创建人取自显式传入的 userId 而非 LoginHelper。旧 5 参签名保留并委托完整重载，
     * 既有 Action 调用方不回归。
     *
     * @return 新项目实体（ID 已由仓储回填）
     */
    @Transactional(rollbackFor = Exception.class)
    public StudioProject createOwned(String tenantId, Long userId, String projectName, String projectType,
                                     String description) {
        return createOwned(tenantId, userId, projectName, projectType, description,
                null, null, null, null, null, null);
    }

    /**
     * 20261227-chenweihua：项目创建完整入口（与 legacy StudioProjectService.insert 同构语义）。
     * 补齐 libraryJson / canvasWidth / canvasHeight / status / coverUrl / starred 可选字段：
     * 名称与类型走实体校验、画布尺寸缺省 1440×900、status/starred 缺省 "0"、revision=0，
     * 并创建默认画布（"画布"）与首屏页面（"页面 1"）。
     */
    @Transactional(rollbackFor = Exception.class)
    public StudioProject createOwned(String tenantId, Long userId, String projectName, String projectType,
                                     String description, String libraryJson, Integer canvasWidth,
                                     Integer canvasHeight, String status, String coverUrl, String starred) {
        TenantIsolationGuard.requireTenantForRequest(tenantId, "StudioProjectApplicationService.createOwned");
        if (userId == null) {
            throw new ServiceException("缺少当前员工身份");
        }
        StudioProject entity = new StudioProject()
                .setProjectName(projectName)
                .setProjectType(projectType)
                .setDescription(description)
                .setLibraryJson(libraryJson)
                .setCanvasWidth(canvasWidth)
                .setCanvasHeight(canvasHeight)
                .setCoverUrl(coverUrl)
                .setStatus(StringUtils.isBlank(status) ? "0" : status)
                .setStarred(StringUtils.isBlank(starred) ? "0" : starred);
        entity.validateForCreate();
        // 能力参数上限 2000，但 studio_project.description 列宽 1000，保持可读报错避免落库失败
        if (entity.getDescription() != null && entity.getDescription().length() > 1000) {
            throw new ServiceException("项目描述不能超过 1000 个字符");
        }
        if (entity.getCanvasWidth() == null) {
            entity.setCanvasWidth(DEFAULT_CANVAS_WIDTH);
        }
        if (entity.getCanvasHeight() == null) {
            entity.setCanvasHeight(DEFAULT_CANVAS_HEIGHT);
        }
        String uid = String.valueOf(userId);
        LocalDateTime now = LocalDateTime.now();
        entity.setRevision(0)
                .setCreateBy(uid)
                .setCreateTime(now)
                .setUpdateBy(uid)
                .setUpdateTime(now)
                .setDelFlag("0");
        studioProjectRepository.insert(entity);

        StudioCanvas firstCanvas = new StudioCanvas()
                .setProjectId(entity.getId())
                .setCanvasName(DEFAULT_CANVAS_NAME)
                .setSortOrder(0)
                .setWidth(entity.getCanvasWidth())
                .setHeight(entity.getCanvasHeight());
        Long canvasId = studioCanvasApplicationService.insert(firstCanvas);

        StudioPage firstPage = new StudioPage()
                .setProjectId(entity.getId())
                .setCanvasId(canvasId)
                .setPageName(DEFAULT_PAGE_NAME)
                .setSortOrder(1)
                .setWidth(entity.getCanvasWidth())
                .setHeight(entity.getCanvasHeight());
        studioPageApplicationService.insert(firstPage);
        return entity;
    }

    /**
     * 更新项目
     * <p>
     * 走乐观锁。项目元信息可能被两个入口同时改
     * （编辑器内的重命名 / 列表页的收藏），无版本校验会互相覆盖。
     * <p>
     * 与页面保存同理，必须把新 revision 回给调用方：连续两次重命名时，
     * 第二次若仍带旧版本号会被判为冲突，用户看到的是「保存失败」而非自己的操作结果。
     *
     * @return 更新后的新 revision
     */
    @Transactional(rollbackFor = Exception.class)
    public int update(StudioProject entity) {
        // 这里原作者刻意用 System.out.println，
        //    因为 logback-plus.xml 的 console appender 配了 <level>ERROR</level>，
        //    log.info/debug 在控制台不上屏。
        //    但 System.out 不受日志框架管控：不能按包调级别、不能落文件、
        //    不参与异步与脱敏，生产上等于把内部状态裸打到 stdout。
        //    现已改为 log.debug —— 调试时把 o.flowengine.studio 调成 DEBUG 即可看到，
        //    且会进 sys-console.log 文件，比 println 更可控。
        // 强制输出。libraryJson 长度能直接反映「组件库 / 变量 / 画板背景」是否随保存落库。
        log.debug("[StudioSave] 项目保存请求: projectId=" + entity.getId()
                + ", revision=" + entity.getRevision()
                + ", projectName=" + entity.getProjectName()
                + ", libraryJsonLength=" + (entity.getLibraryJson() == null ? "null" : entity.getLibraryJson().length()));
        if (entity.getId() == null) {
            log.debug("[StudioSave] 项目保存失败: 项目ID不能为空");
            throw new ServiceException("项目ID不能为空");
        }
        // 更新前校验归属，防越权改名 / 改类型
        try {
            studioAccessGuard.assertAccessible(entity.getId());
        } catch (Exception e) {
            log.debug("[StudioSave] 项目保存失败: 项目权限校验不通过, projectId=" + entity.getId());
            throw e;
        }
        if (entity.getRevision() == null) {
            log.debug("[StudioSave] 项目保存失败: 缺少版本号, projectId=" + entity.getId());
            throw new ServiceException("缺少版本号，无法保存");
        }
        if (StringUtils.isNotBlank(entity.getProjectName()) && entity.getProjectName().length() > 200) {
            log.debug("[StudioSave] 项目保存失败: 项目名称过长, projectId=" + entity.getId()
                    + ", nameLength=" + entity.getProjectName().length());
            throw new ServiceException("项目名称不能超过 200 个字符");
        }
        entity.setUpdateBy(LoginHelper.getUserIdStr());
        int rows = studioProjectRepository.updateWithRevision(entity);
        if (rows == 0) {
            log.debug("[StudioSave] 项目保存失败: 乐观锁冲突, projectId=" + entity.getId()
                    + ", clientRevision=" + entity.getRevision());
            throw new ServiceException("该项目已被其他会话修改，请刷新后重试");
        }
        // 仓储实现固定按 +1 递增，与页面保存保持一致
        log.debug("[StudioSave] 项目保存成功: projectId=" + entity.getId()
                + ", newRevision=" + (entity.getRevision() + 1));
        return entity.getRevision() + 1;
    }

    /**
     * 显式身份项目更新入口：供 AI Action 在审批通过后以申请人身份执行，不读取审批人登录态。
     * 仅覆盖调用方显式传入的字段，沿用仓储乐观锁语义。
     */
    @Transactional(rollbackFor = Exception.class)
    public int updateOwned(String tenantId, Long userId, boolean admin, Long projectId, Integer revision,
                           String projectName, String projectType, String description, String coverUrl) {
        return updateOwned(tenantId, userId, admin, projectId, revision, projectName, projectType,
                description, coverUrl, null, null, null, null);
    }

    /**
     * 20261227-chenweihua：项目更新完整入口，按 legacy StudioProjectService.update 补齐
     * libraryJson / canvasWidth / canvasHeight / status 等 legacy 会写的可选字段，
     * 乐观锁 revision 语义与冲突文案保持不变。
     */
    @Transactional(rollbackFor = Exception.class)
    public int updateOwned(String tenantId, Long userId, boolean admin, Long projectId, Integer revision,
                           String projectName, String projectType, String description, String coverUrl,
                           String libraryJson, Integer canvasWidth, Integer canvasHeight, String status) {
        TenantIsolationGuard.requireTenantForRequest(tenantId, "StudioProjectApplicationService.updateOwned");
        if (userId == null) {
            throw new ServiceException("缺少当前员工身份");
        }
        if (projectId == null) {
            throw new ServiceException("项目ID不能为空");
        }
        studioAccessGuard.assertAccessibleOwned(projectId, userId, admin);
        if (revision == null) {
            throw new ServiceException("缺少版本号，无法保存");
        }
        if (projectName == null && projectType == null && description == null && coverUrl == null
                && libraryJson == null && canvasWidth == null && canvasHeight == null && status == null) {
            throw new ServiceException("至少提供一个可修改字段");
        }
        if (projectName != null) {
            String name = projectName.trim();
            if (name.isEmpty()) {
                throw new ServiceException("项目名称不能为空");
            }
            if (name.length() > 200) {
                throw new ServiceException("项目名称不能超过 200 个字符");
            }
            projectName = name;
        }
        if (projectType != null) {
            String type = projectType.trim();
            if (type.isEmpty()) {
                throw new ServiceException("项目类型不能为空");
            }
            if (type.length() > 32) {
                throw new ServiceException("项目类型不能超过 32 个字符");
            }
            projectType = type;
        }
        if (description != null && description.length() > 1000) {
            throw new ServiceException("项目描述不能超过 1000 个字符");
        }
        if (coverUrl != null && coverUrl.length() > 500) {
            throw new ServiceException("封面地址不能超过 500 个字符");
        }
        StudioProject entity = new StudioProject()
                .setId(projectId)
                .setRevision(revision)
                .setProjectName(projectName)
                .setProjectType(projectType)
                .setDescription(description)
                .setCoverUrl(coverUrl)
                .setLibraryJson(libraryJson)
                .setCanvasWidth(canvasWidth)
                .setCanvasHeight(canvasHeight)
                .setStatus(status)
                .setUpdateBy(String.valueOf(userId));
        int rows = studioProjectRepository.updateWithRevision(entity);
        if (rows == 0) {
            throw new ServiceException("该项目已被其他会话修改，请刷新后重试");
        }
        return revision + 1;
    }

    /**
     * 切换收藏状态
     * <p>
     * 收藏不参与乐观锁（见仓储实现注释），
     * 否则用户在编辑器里保存内容时点收藏会报"已被其他会话修改"。
     */
    @Transactional(rollbackFor = Exception.class)
    public void toggleStarred(Long id, String starred) {
        if (id == null) {
            throw new ServiceException("项目ID不能为空");
        }
        // 收藏他人项目同样属于越权写操作
        studioAccessGuard.assertAccessible(id);
        if (!"0".equals(starred) && !"1".equals(starred)) {
            throw new ServiceException("收藏状态取值非法");
        }
        int rows = studioProjectRepository.updateStarred(id, starred, LoginHelper.getUserIdStr());
        if (rows == 0) {
            throw new ServiceException("项目不存在或已被删除");
        }
    }

    /**
     * 统计项目下的页面数（列表页展示用；G4-4 校验归属后再统计）。
     */
    public long countPages(Long projectId) {
        studioAccessGuard.assertAccessible(projectId);
        return studioProjectRepository.countPages(projectId);
    }

    /**
     * 项目内页面的最大修订号（preview-bundle ETag 校验用）。
     * 页面保存只递增页面 revision，ETag 组合它后，
     * 只改页面不动项目时 304 缓存也不会命中旧内容。
     */
    public int selectMaxPageRevision(Long projectId) {
        return studioPageApplicationService.selectMaxPageRevision(projectId);
    }

    /**
     * 项目内活跃画布的最大修订号（preview-bundle ETag 校验用）。
     * 画布保存（含尺寸）只递增画布 revision，ETag 缺此维度时
     * 改画布尺寸不会引起 ETag 变化，浏览器 304 会命中旧 bundle，预览拿到旧画布尺寸。
     */
    public int selectMaxCanvasRevision(Long projectId) {
        return studioCanvasApplicationService.selectMaxCanvasRevision(projectId);
    }

    /**
     * 批量删除项目
     * <p>
     * 级联逻辑删除项目下的全部页面。
     * 只删项目不删页面会留下大量孤儿页面数据，且这些页面的 content 快照可能很大，
     * 长期累积会显著膨胀数据库。
     * <p>
     * 同步级联删画布与文件夹（文档 17 C9）。
     * <p>
     * 3）：级联补全版本 / 评论 / 素材 / 组件 / 组件集 / 变量集合，
     * 消除 6 张子表的孤儿数据；（G4-4）删除前逐项目校验归属。
     * <p>
     * 删除顺序改为「先删项目、校验影响行数，再级联子表」。
     * 原先先级联再删项目，且不看影响行数 —— 传入一个已被删除（或拼错）的 id 时，
     * 子表照样删一遍、项目更新影响 0 行，接口仍返回成功。前端拿不到失败就没有任何提示，
     * 用户看到卡片还在，只能得出「删不掉」的结论。现在这种情况直接报错，一次都不做。
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的项目");
        }
        // 先去重：同一个 id 重复出现会让后面的「影响行数 == 请求条数」校验误判成删除失败
        List<Long> uniqueIds = ids.stream().distinct().toList();
        // 去重后的项目集合一次性校验归属（原先逐条查库、逐条校验）
        studioAccessGuard.assertProjectsAccessible(uniqueIds);
        int rows = studioProjectRepository.deleteByIds(uniqueIds);
        if (rows != uniqueIds.size()) {
            throw new ServiceException("项目不存在或已被删除，本次删除已取消");
        }
        for (Long id : uniqueIds) {
            studioPageApplicationService.deleteByProjectId(id);
            studioCanvasApplicationService.deleteByProjectId(id);
            studioFolderApplicationService.deleteByProjectId(id);
            studioVersionApplicationService.deleteByProjectId(id);
            studioCommentApplicationService.deleteByProjectId(id);
            studioAssetApplicationService.deleteByProjectId(id);
            studioComponentApplicationService.deleteByProjectId(id);
            studioComponentSetApplicationService.deleteByProjectId(id);
            studioTokenCollectionApplicationService.deleteByProjectId(id);
            // 补齐最后三处。视口与项目级偏好是纯数据，漏了只是孤儿；
            // 协作那四张表更麻烦 —— 它们背后还有服务端内存态，不清会被内存态写回来。
            studioViewSessionRepository.deleteByProjectId(id);
            studioProjectPreferenceRepository.deleteByProjectId(id);
            studioCollabApplicationService.deleteProjectData(String.valueOf(id));
            if (studioReleaseRepository != null) {
                studioReleaseRepository.deleteByProjectId(id);
            }
        }
    }
}
