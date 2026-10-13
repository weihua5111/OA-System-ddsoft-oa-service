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

import java.util.List;
import java.util.Map;

/**
 * 「全自定义」登录入口指向 Studio 预览页时的动态免登录白名单（20261013-chenweihua）
 *
 * <p>【触发条件】</p>
 * 管理员在 /svc/login-settings 把登录风格设为「全自定义」，且自定义路由形如
 * {@code /studio/preview/{projectId}[/{pageId}]}。此时未登录用户会被前端路由守卫
 * 直接送到该预览页，预览页要拉的只读接口必须对匿名可达，否则用户面对的是 401 白屏。
 *
 * <p>【放行范围（刻意收窄到「配置的那一个」）】</p>
 * <ul>
 *   <li>{@code GET /studio/project/{projectId}/preview-bundle} —— 预览包一次拉齐，
 *       按配置里的 projectId 精确匹配（{@code path.equals}，绝无 /studio/project/
 *       前缀放行：别的项目 ID 字符串不相等，直接落 401）；</li>
 *   <li>{@code GET /studio/variable/{projectId}} —— 项目全局变量（预览 hydrate 第一跳）；</li>
 *   <li>{@code GET /studio/event/{pageId}} / {@code GET /studio/variable/page/{pageId}}
 *       —— 只放行「配置的那一页」：URL 里指定的 pageId，或（URL 没带页时）项目默认页
 *       （sortOrder 首个活跃页，与前端 currentPageId 失效兜底 pages[0] 同序）。
 *       <b>同项目的其他页一律 401</b>：预览会话只水合当前页，其余页内容本就随
 *       preview-bundle 一次拉齐，匿名拿它们的事件/变量没有任何功能必要。</li>
 * </ul>
 * 只放行 GET：预览页是纯只读会话（usePreviewSession 无 autosave、无协作写），
 * 写接口（PUT /studio/event 等）一旦免登录就是把系统数据开放给匿名用户。
 *
 * <p>【页面归属校验的时机】</p>
 * 20261014 起页面级从「每个匿名请求回查 studio_page」改为「解析时一次性验证」：
 * 配置带 pageId 时校验它是该项目活跃页（配错/被删则兜底默认页并 warn），
 * 结果随 projectId 一起进 5s 缓存。收敛语义不变（仍只放行一页），
 * 但匿名请求不再次次打库。
 *
 * <p>【刻意不支持】</p>
 * 自定义路由指向 Studio <b>编辑器</b>（/studio/editor/{projectId}）时不放行任何接口：
 * 编辑器是重写曲面（autosave / 协作 / 版本点），匿名可达等于开放匿名写库。
 * 管理员若把编辑器配成登录页，预览数据 401、页面报错 —— 这是配置错误应有的反馈，
 * 由设置页的输入校验（仅接受 /studio/preview 形态）在前端就挡掉。
 *
 * <p>【失败兜底】</p>
 * 读不到登录设置（库抖动 / 配置损坏）按「未配置」处理返回 false，用户落到内置登录页，
 * 绝不把异常抛进 Sa-Token 拦截器把整个站拦死。页面解析失败（无活跃页 / 查询异常）
 * 只丢页面级放行，项目级两个接口不受影响。projectId 解析结果带 5s 缓存，
 * 避免每个匿名请求都打一次配置查询（getLoginSettings 内部虽走 Redis 缓存，
 * 仍含 JSON 解析）。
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

    /** 解析结果整体缓存（projectId + 放行的 pageId + 命中时刻），避免多字段非原子更新 */
    private record ResolvedEntry(Long projectId, Long pageId, long resolvedAt) {
    }

    /** 自定义路由解析结果：projectId 必有，pageId 可空（URL 没带页） */
    private record PreviewEntry(Long projectId, Long pageId) {
    }

    private volatile ResolvedEntry cache = new ResolvedEntry(null, null, 0L);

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
        // 项目级：全局变量
        if (path.equals("/studio/variable/" + projectId)) {
            return true;
        }
        // 页面级：只放行「配置的那一页」，同项目其他页一律 401
        Long pageId = parsePageIdFromPath(path);
        return pageId != null && pageId.equals(entry.pageId());
    }

    /** 带 5s TTL 的解析结果读取；过期重解析（管理员改设置后最多 5s 全站生效） */
    private ResolvedEntry resolveLoginEntry() {
        ResolvedEntry current = cache;
        if (System.currentTimeMillis() - current.resolvedAt() < RESOLVE_CACHE_MILLIS) {
            return current;
        }
        ResolvedEntry resolved = resolveLoginEntryUncached();
        cache = resolved;
        return resolved;
    }

    private ResolvedEntry resolveLoginEntryUncached() {
        Long projectId = null;
        Long urlPageId = null;
        try {
            LoginSettingsVo settings = loginSettingsService.getLoginSettings();
            if (settings != null && TEMPLATE_CUSTOM.equals(settings.getActiveTemplate())) {
                Map<String, LoginTemplateConfigVo> templates = settings.getTemplates();
                LoginTemplateConfigVo custom = templates == null ? null : templates.get(TEMPLATE_CUSTOM);
                PreviewEntry entry = parsePreviewEntry(custom == null ? null : custom.getCustomRoute());
                if (entry != null) {
                    projectId = entry.projectId();
                    urlPageId = entry.pageId();
                }
            }
        } catch (Exception e) {
            // 读不到按「未配置」处理：返回 false 让用户落到内置登录页，
            // 不把异常抛进拦截器（那会把整个站的所有未登录请求都打成 500）
            log.warn("[StudioLoginEntry] 读取登录设置失败，按未配置自定义入口处理: {}", e.getMessage());
            return new ResolvedEntry(null, null, System.currentTimeMillis());
        }
        Long pageId = projectId == null ? null : resolvePreviewPageId(projectId, urlPageId);
        return new ResolvedEntry(projectId, pageId, System.currentTimeMillis());
    }

    /**
     * 从自定义登录路由解析预览项目 ID 与（可选的）页面 ID。
     * 只认 {@code /studio/preview/{projectId}[/{pageId}]}（忽略查询串 / hash / 结尾斜杠）；
     * pageId 段只认单段数字，多段（/a/b/c）按「没带页」处理。
     */
    private PreviewEntry parsePreviewEntry(String route) {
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
        String projectIdRaw = slash >= 0 ? rest.substring(0, slash) : rest;
        Long projectId = parsePositiveLong(projectIdRaw);
        if (projectId == null) {
            return null;
        }
        Long pageId = null;
        if (slash >= 0) {
            String tail = rest.substring(slash + 1);
            if (!tail.isEmpty() && tail.indexOf('/') < 0) {
                pageId = parsePositiveLong(tail);
            }
        }
        return new PreviewEntry(projectId, pageId);
    }

    /**
     * 确定匿名放行的「唯一页面」ID：
     * <ul>
     *   <li>URL 带了 pageId 且是该项目活跃页 → 就是它；</li>
     *   <li>URL 带了 pageId 但不是活跃页（被删进回收站 / 配错项目）→ 兜底项目默认页
     *       （预览前端此时渲染的也正是默认页：applyTargetPage 找不到配置页就落在首页）；</li>
     *   <li>URL 没带 pageId → 项目默认页：sortOrder 首个活跃页，与前端
     *       currentPageId 失效兜底（pages[0]，bundle 同排序）一致；</li>
     *   <li>项目无活跃页 / 查询异常 → null（页面级接口全部 401，项目级不受影响）。</li>
     * </ul>
     */
    private Long resolvePreviewPageId(Long projectId, Long urlPageId) {
        try {
            List<StudioPage> pages = studioPageRepository.selectListByProject(projectId);
            if (pages == null || pages.isEmpty()) {
                log.warn("[StudioLoginEntry] 项目 {} 下无活跃页面，页面级接口不放行", projectId);
                return null;
            }
            if (urlPageId != null) {
                boolean active = pages.stream().anyMatch(p -> urlPageId.equals(p.getId()));
                if (active) {
                    return urlPageId;
                }
                log.warn("[StudioLoginEntry] 配置的页面 {} 不是项目 {} 的活跃页，兜底放行默认页", urlPageId, projectId);
            }
            return pages.get(0).getId();
        } catch (Exception e) {
            log.warn("[StudioLoginEntry] 解析预览页失败，页面级接口不放行, projectId={}: {}", projectId, e.getMessage());
            return null;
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
