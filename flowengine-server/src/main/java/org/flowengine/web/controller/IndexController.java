package org.flowengine.web.controller;

import cn.dev33.satoken.annotation.SaIgnore;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.SpringUtils;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 首页
 *
 * <p>20261018-chenweihua-安全整改（L-6）：类级 {@code @SaIgnore} 已改为方法级。
 * 首页必须匿名可访问，写在类上会让将来新增的端点默认匿名且无提示。</p>
 *
 * <p>20261125-chenweihua-授权合规：后端端口（默认 8083）被直接访问时同样必须能看到
 * 「技术支持」字样与其链接，不能只剩一句「请通过前端地址访问」。页面文案、链接
 * 与前端登录页的技术支持弹框、各仓库《许可协议》保持一致，改动前请同步核对。</p>
 *
 * @author 陈伟华
 */
@RequiredArgsConstructor
@RestController
public class IndexController {

    /**
     * 访问首页，提示语 + 技术支持信息
     */
    @SaIgnore
    @GetMapping(value = "/", produces = MediaType.TEXT_HTML_VALUE + ";charset=UTF-8")
    public String index() {
        String appName = escapeHtml(SpringUtils.getApplicationName());
        return """
                <!doctype html>
                <html lang="zh-CN">
                <head>
                <meta charset="utf-8" />
                <meta name="viewport" content="width=device-width, initial-scale=1" />
                <title>%1$s · 后台服务已启动</title>
                <style>
                  *{box-sizing:border-box}
                  html,body{height:100%%;margin:0}
                  body{display:flex;align-items:center;justify-content:center;padding:24px;
                       background:#f5f7fa;color:#334155;
                       font:14px/1.65 -apple-system,"Segoe UI","Microsoft YaHei",sans-serif}
                  .card{width:100%%;max-width:560px;padding:28px 30px 24px;border:1px solid #e2e8f0;
                        border-radius:14px;background:#fff;box-shadow:0 12px 32px rgba(15,23,42,.1)}
                  h1{margin:0;font-size:18px;font-weight:700;color:#0f172a}
                  .tip{margin-top:6px;font-size:12.5px;color:#94a3b8}
                  .sec{margin-top:22px;font-size:13px;font-weight:600;color:#334155}
                  .row{margin-top:4px;font-size:13px}
                  .row span{display:inline-block;width:66px;color:#64748b}
                  a{color:#2563eb;text-decoration:none}
                  a:hover{text-decoration:underline}
                  .foot{margin-top:22px;padding-top:12px;border-top:1px solid #e2e8f0;
                        font-size:12px;color:#64748b}
                </style>
                </head>
                <body>
                  <div class="card">
                    <h1>欢迎使用%1$s后台管理框架，请通过前端地址访问。</h1>
                    <div class="tip">%1$s · 广东思软信息科技有限公司</div>

                    <div class="sec">技术支持</div>
                    <div class="row"><span>邮箱</span><a href="mailto:18826425029@qq.com">18826425029@qq.com</a></div>
                    <div class="row"><span>源码仓库</span><a href="https://gitcode.com/chen-weihua/oa-service" target="_blank" rel="noopener noreferrer">gitcode.com/chen-weihua/oa-service</a></div>
                    <div class="row"><span>许可</span><a href="https://gitcode.com/chen-weihua/oa-service/blob/main/LICENSE" target="_blank" rel="noopener noreferrer">《软件许可协议》</a>、<a href="https://gitcode.com/chen-weihua/oa-service/blob/main/EULA.md" target="_blank" rel="noopener noreferrer">《最终用户许可协议》</a></div>
                    <div class="foot">免费自用仅限被许可单位自身（单一法人或其他组织）内部使用；母公司、子公司、兄弟公司、关联公司、集团内其他法人等关联主体不在授权范围，须各自登记并另行取得书面授权。商用前请发送邮件自助登记（发信即生效）；对外服务、分发、OEM、二次开发须另行取得书面授权。</div>
                  </div>
                </body>
                </html>
                """
                .formatted(appName);
    }

    /** 应用名来自配置，做一次最小转义，避免配置里出现标签影响页面结构 */
    private static String escapeHtml(String raw) {
        if (raw == null || raw.isEmpty()) {
            return "DDSOFT";
        }
        return raw.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

}
