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

import java.util.Map;

/**
 * 「全自定义」登录入口指向 Studio 预览页时的动态免登录白名单（20261013-chenweihua）
 *
 * <p>【触发条件】</p>
 * 管理员在 /svc/login-settings 把登录风格设为「全自定义」，且自定义路由形如
 * {@code /studio/preview/{projectId}[/{pageId}]}。此时未登录用户会被前端路由守卫
 * 直接送到该预览页，预览页要拉的只读接口必须对匿名可达，否则用户面对的是 401 白屏。
 *
 * <p>【放行范围（刻意收窄）】</p>
 * <ul>
 *   <li>{@code GET /studio/project/{projectId}/preview-bundle} —— 预览包一次拉齐，
 *       按配置里的 projectId 精确匹配，别的项目一律不放行；</li>
 *   <li>{@code GET /studio/variable/{projectId}} —— 项目全局变量（预览 hydrate 第一跳）；</li>
 *   <li>{@code GET /studio/event/{pageId}} / {@code GET /studio/variable/page/{pageId}}
 *       —— 按 pageId 寻址，**必须回查该页属于被配置的项目**才放行。
 *       这两个接口无法从路径看出项目归属，若按前缀整体放行，等于把全部项目的
 *       页面事件/变量开放给匿名用户，违背「特定预览页面」的收敛要求。</li>
 * </ul>
 * 只放行 GET：预览页是纯只读会话（usePreviewSession 无 autosave、无协作写），
 * 写接口（PUT /studio/event 等）一旦免登录就是把系统数据开放给匿名用户。
 *
 * <p>【刻意不支持】</p>
 * 自定义路由指向 Studio <b>编辑器</b>（/studio/editor/{projectId}）时不放行任何接口：
 * 编辑器是重写曲面（autosave / 协作 / 版本点），匿名可达等于开放匿名写库。
 * 管理员若把编辑器配成登录页，预览数据 401、页面报错 —— 这是配置错误应有的反馈，
 * 由设置页的输入校验（仅接受 /studio/preview 形态）在前端就挡掉。
 *
 * <p>【失败兜底】</p>
 * 读不到登录设置（库抖动 / 配置损坏）按「未配置」处理返回 false，用户落到内置登录页，
 * 绝不把异常抛进 Sa-Token 拦截器把整个站拦死。projectId 解析结果带 5s 缓存，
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
    /** projectId 解析结果缓存时长：管理员改设置后最多这么久全站生效 */
    private static final long RESOLVE_CACHE_MILLIS = 5000L;

    private final ISysLoginSettingsService loginSettingsService;
    private final StudioPageRepository studioPageRepository;

    /** 解析结果 + 命中时刻整体缓存，避免两个 volatile 字段非原子更新留下中间态 */
    private record ResolvedEntry(Long projectId, long resolvedAt) {
    }

    private volatile ResolvedEntry cache = new ResolvedEntry(null, 0L);

    @Override
    public boolean allows(HttpServletRequest request) {
        // 只放行只读请求：写接口免登录等于开放匿名写库
        if (!"GET".equalsIgnoreCase(request.getMethod())) {
            return false;
        }
        Long projectId = resolveLoginEntryProjectId();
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
        // 页面级：事件 / 页面变量按 pageId 寻址，必须回查归属
        Long pageId = parsePageIdFromPath(path);
        return pageId != null && isPageOfProject(pageId, projectId);
    }

    /**
     * 从登录设置解析「自定义登录入口指向的预览项目 ID」。
     *
     * @return null = 未配置 custom / 路由不是 /studio/preview 形态 / 读取失败
     */
    private Long resolveLoginEntryProjectId() {
        ResolvedEntry current = cache;
        if (System.currentTimeMillis() - current.resolvedAt() < RESOLVE_CACHE_MILLIS) {
            return current.projectId();
        }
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
        }
        cache = new ResolvedEntry(projectId, System.currentTimeMillis());
        return projectId;
    }

    /**
     * 从自定义登录路由解析预览项目 ID。
     * 只认 {@code /studio/preview/{projectId}[/{pageId}]}（忽略查询串 / hash / 结尾斜杠）。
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
        String projectIdRaw = slash >= 0 ? rest.substring(0, slash) : rest;
        return parsePositiveLong(projectIdRaw);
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

    /** 页面归属回查：该页必须属于被配置的项目。查询失败按「不属于」处理 */
    private boolean isPageOfProject(Long pageId, Long projectId) {
        try {
            StudioPage page = studioPageRepository.selectById(pageId);
            return page != null && projectId.equals(page.getProjectId());
        } catch (Exception e) {
            log.warn("[StudioLoginEntry] 校验页面归属失败，按不属于处理, pageId={}: {}", pageId, e.getMessage());
            return false;
        }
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
