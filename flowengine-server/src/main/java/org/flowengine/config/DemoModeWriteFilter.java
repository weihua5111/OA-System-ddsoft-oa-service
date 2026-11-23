package org.flowengine.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.demo.DemoModeGuard;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Set;

/**
 * 演示模式入口守卫：拦「不写库、但会产生副作用」的写请求。
 *
 * <p>20261123-chenweihua：为什么还需要这一层——库里的数据已由 {@code DemoWriteGuardInterceptor}
 * 与 {@code DemoModeJdbcTemplate} 兜住，但有三类写没有经过它们：
 * <ol>
 *   <li>Flowable 自带 servlet 的 REST 接口（{@code /process-api} 等），走引擎自己的 SqlSessionFactory；</li>
 *   <li>OnlyOffice / mini-office 的保存回调，先把字节写进磁盘再更新记录；</li>
 *   <li>文件重命名、粘贴、回收站清空等「先动文件系统、再写库」的入口。</li>
 * </ol>
 * 这三类如果只靠库层守卫，会出现「库没变、盘上多了一个文件」的状态。
 *
 * <p>为什么不按 HTTP 方法一律拦：本仓 POST 里混着大量查询
 * （{@code /admin/file_manager/getTreeCatalog}、{@code /fe/file/office/preview/convert}），
 * 一刀切会把演示站的列表与预览打成空白。所以这里只登记「确定有副作用」的路径，
 * 库层守卫继续负责其余写操作。
 *
 * <p>响应刻意用 HTTP 200 + {@code {"code":403,"msg":…}}，与
 * {@code GlobalExceptionHandler} 处理 {@code ServiceException} 的形态一致，
 * 前端沿用既有错误提示链路，无需改动。
 */
@Slf4j
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
@RequiredArgsConstructor
public class DemoModeWriteFilter extends OncePerRequestFilter {

    private static final Set<String> WRITE_METHODS = Set.of("POST", "PUT", "PATCH", "DELETE");

    /** 登记「不写库 / 先写盘 / 绕开 Mapper」的写入口；新增此类入口时在此追加并说明理由。 */
    private static final String[] NON_DB_WRITE_PATHS = {
            // Flowable 各引擎自带的 REST servlet（写方法才拦，GET 查询照常放行）
            "/process-api/**",
            "/cmmn-api/**",
            "/dmn-api/**",
            "/event-registry-api/**",
            // 文件系统先动、库记录后写的入口
            "/admin/file_manager_del/**",
            "/admin/file_manager/rename",
            "/admin/file_manager/createFile",
            "/admin/file_manager/createFileDoc",
            "/admin/file_manager/paste",
            "/admin/file_manager/updateFileTemplate",
            // OnlyOffice 保存回调（DS 把字节回传，服务端落盘 + 回写记录）
            "/fe/file/office/callback",
            // mini-office 覆盖保存 / 另存为 / 标签写入
            "/fe/file/office/mini/**",
            // oa-office 表格：单元格值、字段权限、schema 发布、密码
            "/fe/file/office/quire/**",
            // 文件版本回滚（覆盖当前文件）
            "/fe/file/version/restore",
            // ===== 上传入口（20261123-chenweihua）=====
            // 演示模式下上传会先落盘、再写 fe_file_manager/sys_oss/附件表，库层守卫拦不住磁盘侧，
            // 拦在入口才是"演示站不新增任何内容"的完整口径。以下清单与
            // docs/20260812-统一附件上传使用指南.md 的端点映射表一一对应，新增上传入口时两处同步。
            // 统一上传入口（含普通上传、切片上传、断点续传）
            "/admin/file_upload/**",
            // 工作流：流程附件、附件表单、外部应用附件、印章
            "/flowengine/file/upload",
            "/workflow/attachment/upload",
            "/workflow/attachment/uploadWithModule",
            "/workflow/workflow/form/attachment/upload",
            "/workflow/workflow/form/attachment/uploadWithModule",
            "/flow/external/use/uploadAttachment",
            "/workflow/stamp/upload",
            // OA 业务：任务附件、轮播图、合同附件、图标
            "/oa/task/attachment/upload",
            "/system/carousel/image/upload",
            "/system/contract/file/upload",
            "/fe/business/icon/upload",
            // 文件管理器（普通上传、分片上传）
            "/fe/file-manager/upload",
            "/fe/file/slice/upload",
            // IM 图片/文件/语音/视频
            "/fe/im/message/upload",
            "/fe/im/voice/upload",
            "/fe/im/video/upload",
            // 系统对象存储
            "/resource/oss/upload",
            // 外部预览服务上传（FileController#fileUpload，供 kkfileview 拉取时写入临时文件）
            "/deleteFile/captcha/fileUpload"
    };

    private final DemoModeGuard demoModeGuard;

    private final AntPathMatcher pathMatcher = new AntPathMatcher();

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (!demoModeGuard.isEnabled() || !WRITE_METHODS.contains(request.getMethod())
                || !isGuardedPath(request.getRequestURI())) {
            chain.doFilter(request, response);
            return;
        }
        log.warn("[DemoMode] 拦截非库写入入口: {} {}", request.getMethod(), request.getRequestURI());
        if (demoModeGuard.isLogOnly()) {
            chain.doFilter(request, response);
            return;
        }
        writeForbidden(response);
    }

    private boolean isGuardedPath(String uri) {
        if (uri == null || uri.isEmpty()) {
            return false;
        }
        for (String pattern : NON_DB_WRITE_PATHS) {
            if (pathMatcher.match(pattern, uri)) {
                return true;
            }
        }
        return false;
    }

    private void writeForbidden(HttpServletResponse response) throws IOException {
        response.setContentType("application/json;charset=UTF-8");
        String message = demoModeGuard.getMessage().replace("\"", "\\\"");
        response.getWriter().write("{\"code\":403,\"msg\":\"" + message + "\"}");
    }
}
