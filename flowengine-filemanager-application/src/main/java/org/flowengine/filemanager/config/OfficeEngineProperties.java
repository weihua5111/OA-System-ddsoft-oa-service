package org.flowengine.filemanager.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 多引擎 Office 路由配置（flowengine.office.*）。
 *
 * <p>「某个类型的文件用 oa-office、OnlyOffice 还是 mini-office 打开」必须只有一个权威来源——
 * 后端配置文件。前端与编辑器入口都不允许自己写死清单，否则切换引擎要改多处、
 * 且各端结论会漂移。引擎路由接口每次调用都读本对象，改配置重启即生效。</p>
 *
 * <p>写法约束（见 OnlyOfficeProperties 的踩坑注释）：@ConfigurationProperties 类
 * 绝不能同时加 @Component，注册统一由 OfficeEngineConfig 的
 * @EnableConfigurationProperties 完成。</p>
 */
@Data
@ConfigurationProperties(prefix = "flowengine.office")
public class OfficeEngineProperties {

    /** OnlyOffice 引擎标识 */
    public static final String ENGINE_ONLYOFFICE = "onlyoffice";
    /** mini-office 引擎标识 */
    public static final String ENGINE_MINI_OFFICE = "mini-office";
    /** 20261111-chenweihua：oa-office 首通道引擎标识 */
    public static final String ENGINE_OA_OFFICE = "oa-office";

    /**
     * 按文档类型配置的默认引擎，键为小写后缀（docx/xlsx/pptx）。
     * 值只认 oa-office / mini-office / onlyoffice 三个字面量，其余按未配置处理。
     */
    private java.util.Map<String, String> engine = new java.util.HashMap<>();

    /** mini-office 子配置 */
    private MiniOffice miniOffice = new MiniOffice();

    /** oa-office 是静态产物，后端不探活；关掉开关即整体回退既有双引擎 */
    private boolean oaOfficeEnabled = true;

    @Data
    public static class MiniOffice {
        /** 是否启用 mini-office 引擎（禁用时路由自动回退 OnlyOffice） */
        private boolean enabled = true;
        /** mini-office 前端静态资源访问路径（同源子路径，SPA 入口基址） */
        private String basePath = "/mini-office";
        /** 覆盖保存允许的字节上限，防 PUT 通道灌超大文件撑爆磁盘 */
        private long maxFileSize = 50 * 1024 * 1024L;
    }

    /**
     * 解析某后缀应走哪个引擎：优先取类型配置，缺省 OnlyOffice。
     * 返回值仅表达「配置意图」，引擎实际可用性由路由服务做回退判定。
     */
    public String resolveEngine(String suffix) {
        if (suffix == null || suffix.isBlank()) {
            return ENGINE_ONLYOFFICE;
        }
        String configured = engine.get(suffix.trim().toLowerCase());
        if (ENGINE_MINI_OFFICE.equalsIgnoreCase(configured)) {
            return ENGINE_MINI_OFFICE;
        }
        if (ENGINE_OA_OFFICE.equalsIgnoreCase(configured)) {
            return ENGINE_OA_OFFICE;
        }
        return ENGINE_ONLYOFFICE;
    }

    /** 判断是否配置为该类型走 mini-office（供回退链判断是否有回退空间） */
    public boolean wantsMiniOffice(String suffix) {
        return ENGINE_MINI_OFFICE.equals(resolveEngine(suffix));
    }
}
