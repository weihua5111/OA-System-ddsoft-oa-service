package org.flowengine.studio.application.security;

import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.satoken.whitelist.LoginEntryWhitelist;
import org.flowengine.studio.domain.model.entity.StudioPage;
import org.flowengine.studio.domain.repository.StudioPageRepository;
import org.flowengine.system.domain.vo.LoginSettingsVo;
import org.flowengine.system.domain.vo.LoginTemplateConfigVo;
import org.flowengine.system.service.ISysLoginSettingsService;
import org.springframework.stereotype.Component;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 「全自定义」登录入口指向 Studio 预览页时的动态免登录白名单（20261013-chenweihua）
 *
 * <p>【触发条件】</p>
 * 管理员在 /svc/login-settings 把登录风格设为「全自定义」，且自定义路由形如
 * {@code /studio/preview/{projectId}[/{pageId}]}。此时未登录用户会被前端路由守卫
 * 直接送到该预览页，预览页要拉的只读接口必须对匿名可达，否则用户面对的是 401 白屏。
 *
 * <p>【放行范围：项目级精确匹配 + 页面级按项目归属】</p>
 * <ul>
 *   <li>{@code GET /studio/project/{projectId}/preview-bundle} —— 预览包一次拉齐，
 *       按配置里的 projectId 精确匹配（{@code path.equals}，绝无 /studio/project/
 *       前缀放行：别的项目 ID 字符串不相等，直接落 401）；</li>
 *   <li>{@code GET /studio/variable/{projectId}} —— 项目全局变量（预览 hydrate 第一跳），
 *       同样精确匹配；</li>
 *   <li>{@code GET /studio/event/{pageId}} / {@code GET /studio/variable/page/{pageId}}
 *       —— 这两个接口按 pageId 寻址，路径上看不出项目归属，因此回查 studio_page：
 *       该页属于**配置的那个项目**才放行。跨项目的页一律 401。</li>
 * </ul>
 * 只放行 GET：预览页是纯只读会话（usePreviewSession 无 autosave、无协作写），
 * 写接口（PUT /studio/event 等）一旦免登录就是把系统数据开放给匿名用户。
 *
 * <p>【为什么页面级不能收敛成「只放行配置 URL 里那一页」（20261014 实证踩坑）】</p>
 * 前端预览水合的是 <b>currentPageId</b>（bundle 里 sortOrder 最小的活跃页），
 * <b>不是 URL 里写的 pageId</b>。实测：自定义路由写的是
 * {@code /studio/preview/2100402580249108482/2100402580249108483}，而匿名请求打到的是
 * {@code GET /studio/event/2102362890866495490}（同项目「页面 2」，sortOrder=2，才是
 * bundle 首页）—— 当时「只放行配置那一页」让它吃了 401，前端 axios 随即走换发分支、
 * 换发失败 ⇒ 清登录态 + 弹「登录状态已失效」+ 页面「the backend request error」重试。
 * 结论：页面级必须按「属于配置项目的活跃页」放行，否则只要 URL 里的 pageId 与
 * 项目默认页不是同一页，匿名首访就必然报错。
 *
 * <p>【页面归属校验的时机】</p>
 * 项目活跃页 ID 集合在解析登录设置时一次性查出，随 projectId 一起进 5s 缓存；
 * 匿名请求只做一次 Set 包含判断，不再逐个请求打库。
 *
 * <p>【刻意不支持】</p>
 * 自定义路由指向 Studio <b>编辑器</b>（/studio/editor/{projectId}）时不放行任何接口：
 * 编辑器是重写曲面（autosave / 协作 / 版本点），匿名可达等于开放匿名写库。
 * 管理员若把编辑器配成登录页，预览数据 401、页面报错 —— 这是配置错误应有的反馈，
 * 由设置页的输入校验（仅接受 /studio/preview 形态）在前端就挡掉。
 *
 * <p>【失败兜底】</p>
 * 读不到登录设置（库抖动 / 配置损坏）按「未配置」处理返回 false，用户落到内置登录页，
 * 绝不把异常抛进 Sa-Token 拦截器把整个站拦死。页面集合查询失败只丢页面级放行，
 * 项目级两个接口不受影响。解析结果带 5s 缓存，避免每个匿名请求都打一次配置查询
 * （getLoginSettings 内部虽走 Redis 缓存，仍含 JSON 解析）。
 *
 * @author chenweihua
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class StudioLoginEntryWhitelist implements LoginEntryWhitelist {

    /** Studio 预览路由前缀：/studio/preview/{projectId}[/{pageId}] */
    private static final String PREVIEW_PATH_PREFIX = "/studio/preview/";
    /** 「全自定义」模板 ID，与前端 customLoginEntryCore.CUSTOM_LOGIN_TEMPLATE_ID 一致 */
    private static final String TEMPLATE_CUSTOM = "custom";
    /** 解析结果缓存时长：管理员改设置后最多这么久全站生效 */
    private static final long RESOLVE_CACHE_MILLIS = 5000L;

    private final ISysLoginSettingsService loginSettingsService;
    private final StudioPageRepository studioPageRepository;

    /**
     * 解析结果整体缓存（配置项目 + 该项目活跃页 ID 集合 + 命中时刻），
     * 避免多字段各自更新造成非原子状态。
     */
    private record ResolvedEntry(Long projectId, Set<Long> pageIds, long resolvedAt) {
    }

    private volatile ResolvedEntry cache = new ResolvedEntry(null, Set.of(), 0L);

    @Override
    public boolean allows(HttpServletRequest request) {
        // 只放行只读请求：写接口免登录等于开放匿名写库
        if (!"GET".equalsIgnoreCase(request.getMethod())) {
            return false;
        }
        ResolvedEntry entry = resolveLoginEntry();
        Long projectId = entry.projectId();
        if (projectId == null) {
            return false;
        }
        String path = pathWithinApplication(request);
        // 项目级：预览包（project + pages + canvases + folders 一次拉齐）
        if (path.equals("/studio/project/" + projectId + "/preview-bundle")) {
            return true;
        }
        // 项目级：预览保鲜指纹（20261028-chenweihua）——浏览器端缓存的协商接口，
        // 只读且仅返回项目 revision 聚合散列，无内容泄露面；与 preview-bundle 同口径放行，
        // 否则匿名访客的缓存命中路径会在指纹检查这一步被 401 打断。
        if (path.equals("/studio/project/" + projectId + "/preview-fingerprint")) {
            return true;
        }
        // 项目级：全局变量
        if (path.equals("/studio/variable/" + projectId)) {
            return true;
        }
        // 页面级：路径上只有 pageId，回查归属 —— 属于配置项目的活跃页才放行
        Long pageId = parsePageIdFromPath(path);
        return pageId != null && entry.pageIds().contains(pageId);
    }

    /**
     * 带 5s TTL 的解析结果读取；过期重解析（管理员改设置后最多 5s 全站生效）
     */
    private ResolvedEntry resolveLoginEntry() {
        ResolvedEntry current = cache;
        if (System.currentTimeMillis() - current.resolvedAt() < RESOLVE_CACHE_MILLIS) {
            return current;
        }
        ResolvedEntry resolved = resolveLoginEntryUncached();
        cache = resolved;
        return resolved;
    }

    /**
     * 判断某个项目是否就是「全自定义」登录入口指向的那个项目。
     *
     * <p>供业务层（{@code StudioAccessGuard}）判定「匿名预览让位」使用：管理员把登录入口
     * 配成 Studio 预览页后，未登录用户访问该页面时没有可比对的登录用户，项目归属校验
     * 必须让位，否则 {@code preview-bundle} 会返回业务码 500「无权访问该项目」
     * （20261014 实测：HTTP 200 + 业务码 500，前端弹 toast 并停在
     * 「the backend request error」重试页）。</p>
     *
     * <p>复用同一个 5s 缓存，不额外打库；读配置失败时返回 false（fail-closed，
     * 归属校验按原规则执行）。</p>
     */
    public boolean isLoginEntryProject(Long projectId) {
        if (projectId == null) {
            return false;
        }
        return projectId.equals(resolveLoginEntry().projectId());
    }

    private ResolvedEntry resolveLoginEntryUncached() {
        Long projectId = null;
        try {
            LoginSettingsVo settings = loginSettingsService.getLoginSettings();
            if (settings != null && TEMPLATE_CUSTOM.equals(settings.getActiveTemplate())) {
                Map<String, LoginTemplateConfigVo> templates = settings.getTemplates();
                LoginTemplateConfigVo custom = templates == null ? null : templates.get(TEMPLATE_CUSTOM);
                projectId = parsePreviewProjectId(custom == null ? null : custom.getCustomRoute());
            }
        } catch (Exception e) {
            // 读不到按「未配置」处理：返回 false 让用户落到内置登录页，
            // 不把异常抛进拦截器（那会把整个站的所有未登录请求都打成 500）
            log.warn("[StudioLoginEntry] 读取登录设置失败，按未配置自定义入口处理: {}", e.getMessage());
            return new ResolvedEntry(null, Set.of(), System.currentTimeMillis());
        }
        Set<Long> pageIds = projectId == null ? Set.of() : resolveProjectPageIds(projectId);
        return new ResolvedEntry(projectId, pageIds, System.currentTimeMillis());
    }

    /**
     * 从自定义登录路由解析预览项目 ID。
     * 只认 {@code /studio/preview/{projectId}}（忽略后续 path 段 / 查询串 / hash / 结尾斜杠）；
     * 路径不是预览形态（含编辑器 /studio/editor）返回 null ⇒ 不放行任何接口。
     */
    private Long parsePreviewProjectId(String route) {
        if (route == null || route.isBlank()) {
            return null;
        }
        String path = route.trim();
        int cut = path.indexOf('?');
        if (cut >= 0) {
            path = path.substring(0, cut);
        }
        cut = path.indexOf('#');
        if (cut >= 0) {
            path = path.substring(0, cut);
        }
        while (path.length() > 1 && path.endsWith("/")) {
            path = path.substring(0, path.length() - 1);
        }
        if (!path.startsWith(PREVIEW_PATH_PREFIX)) {
            return null;
        }
        String rest = path.substring(PREVIEW_PATH_PREFIX.length());
        int slash = rest.indexOf('/');
        return parsePositiveLong(slash >= 0 ? rest.substring(0, slash) : rest);
    }

    /** 项目下的活跃页 ID 集合；无活跃页 / 查询异常返回空集（页面级接口全部 401，项目级不受影响） */
    private Set<Long> resolveProjectPageIds(Long projectId) {
        try {
            List<StudioPage> pages = studioPageRepository.selectListByProject(projectId);
            if (pages == null || pages.isEmpty()) {
                log.warn("[StudioLoginEntry] 项目 {} 下无活跃页面，页面级接口不放行", projectId);
                return Set.of();
            }
            Set<Long> ids = new HashSet<>(pages.size());
            for (StudioPage page : pages) {
                if (page != null && page.getId() != null) {
                    ids.add(page.getId());
                }
            }
            return ids;
        } catch (Exception e) {
            log.warn("[StudioLoginEntry] 解析项目页面失败，页面级接口不放行, projectId={}: {}", projectId, e.getMessage());
            return Set.of();
        }
    }

    /** 页面级两个只读接口的 pageId 提取；都不是则返回 null */
    private Long parsePageIdFromPath(String path) {
        Long pageId = parseTrailingId(path, "/studio/event/");
        if (pageId != null) {
            return pageId;
        }
        return parseTrailingId(path, "/studio/variable/page/");
    }

    /**
     * 取 {@code prefix + 单段数字} 形态路径里的 ID。
     * 多段（/studio/event/123/extra）或非数字一律不认 —— 宁少放行，不多放行。
     */
    private Long parseTrailingId(String path, String prefix) {
        if (!path.startsWith(prefix)) {
            return null;
        }
        String raw = path.substring(prefix.length());
        if (raw.isEmpty() || raw.indexOf('/') >= 0) {
            return null;
        }
        return parsePositiveLong(raw);
    }

    /** 应用内路径（剥掉 context-path 与结尾斜杠），与 SaRouter 的匹配基准一致 */
    private String pathWithinApplication(HttpServletRequest request) {
        String uri = request.getRequestURI();
        String contextPath = request.getContextPath();
        if (contextPath != null && !contextPath.isEmpty() && uri.startsWith(contextPath)) {
            uri = uri.substring(contextPath.length());
        }
        if (uri.length() > 1 && uri.endsWith("/")) {
            uri = uri.substring(0, uri.length() - 1);
        }
        return uri;
    }

    private Long parsePositiveLong(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            long value = Long.parseLong(raw.trim());
            return value > 0 ? value : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
