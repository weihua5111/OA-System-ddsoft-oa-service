package org.flowengine.reservation.api.vo;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;
import java.util.Map;

/**
 * 门户品牌与文案出参。
 * 20261007-chenweihua：依据功能方案 §4.7.2 与开发手册 §1.6.2 冻结的字段名，
 * 与前端 {@code src/typings/api/reservation.d.ts} 的 {@code Api.Reservation.PortalConfig} 逐字段对应。
 *
 * <p><b>匿名可取</b>：外部人员（未登录）打开预约/报名/访客链接时必须先能拿到本配置渲染页面骨架，
 * 因此本接口不进登录拦截，Logo、favicon、主题色都不能要求登录后才可见。
 *
 * <p><b>级联继承</b>：门户 → 场景 → 服务三层配置，服务级未覆盖的项回落到场景、场景未覆盖的回落门户。
 * 回落由后端在组装时完成，前端拿到的永远是「已合并完毕的最终值」，不做任何回退计算——
 * 前端做回退就意味着同一套配色规则在两处实现，改色时会漏改。
 *
 * <p>白标能力（换 Logo 换配色换文案即成另一套系统）全部靠本类承载，是本系统「零代码交付新形态」的关键。
 */
@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "门户配置：品牌 + 文案 + 首页布局 + 快捷入口，匿名可取")
public class PortalConfigVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "门户标识")
    private String portalKey;

    @Schema(description = "业务形态", allowableValues = {"booking", "signup", "workorder", "repair", "onsite"})
    private String bizForm;

    // ===== 品牌 =====

    @Schema(description = "站点名称")
    private String siteName;

    @Schema(description = "站点副标题")
    private String siteSubtitle;

    @Schema(description = "浅色模式下 Logo")
    private String logoUrl;

    @Schema(description = "深色模式下 Logo")
    private String logoDarkUrl;

    @Schema(description = "浏览器标签页图标")
    private String faviconUrl;

    // ===== 主题 =====

    @Schema(description = "主色")
    private String brandColor;

    @Schema(description = "强调色")
    private String accentColor;

    @Schema(description = "颜色令牌集合：主色/强调色/侧栏背景/文字/边框等，前端灌入 CSS 变量")
    private Map<String, String> colorTokens;

    @Schema(description = "主题模式", allowableValues = {"light", "dark", "follow"})
    private String themeMode;

    @Schema(description = "字体族")
    private String fontFamily;

    @Schema(description = "圆角风格", allowableValues = {"flat", "rounded"})
    private String radiusStyle;

    @Schema(description = "界面密度", allowableValues = {"compact", "loose"})
    private String density;

    // ===== 首页文案与素材 =====

    @Schema(description = "首页主标题")
    private String heroTitle;

    @Schema(description = "首页副标题")
    private String heroSubtitle;

    @Schema(description = "轮播图地址列表")
    private List<String> bannerUrls;

    @Schema(description = "公告文案")
    private String noticeText;

    // ===== 首页结构 =====
    // 首页不写死区块顺序：渲染哪种区块由 type 决定、是否渲染由 enabled 决定、展示次序由 order 决定。
    // 新增一种首页区块只改配置，不改前端渲染框架代码。

    @Schema(description = "快捷入口")
    private List<QuickEntry> quickEntries;

    @Schema(description = "首页区块配置，type 决定渲染哪种区块，order 决定排序，enabled 决定是否渲染")
    private List<LayoutBlock> layoutBlocks;

    /**
     * 快捷入口。
     * 20261007-chenweihua：抽成内部类而非用 Map 承接——入口结构是固定的四个字段，
     * 用 Map 会让前端失去类型提示、拼错 key 要到运行时才发现。
     */
    @Data
    @Schema(description = "首页快捷入口")
    public static class QuickEntry implements Serializable {

        @Serial
        private static final long serialVersionUID = 1L;

        @Schema(description = "所属业务形态，同一形态可配置多个入口")
        private String bizForm;

        @Schema(description = "图标标识")
        private String icon;

        @Schema(description = "入口标题")
        private String title;

        @Schema(description = "点击跳转路由")
        private String route;
    }

    /**
     * 首页区块。
     * 20261007-chenweihua：props 用 Map 承接是刻意的——不同区块类型（轮播/表单/列表/说明）
     * 的参数结构完全不同，强行定义统一 DTO 只会得到一个塞满可空字段的臃肿类，
     * 且每加一种区块就要改后端类。区块类型由前端渲染组件按 type 分发，props 原样透传即可。
     */
    @Data
    @Schema(description = "首页区块配置")
    public static class LayoutBlock implements Serializable {

        @Serial
        private static final long serialVersionUID = 1L;

        @Schema(description = "区块类型，决定前端用哪个渲染组件")
        private String type;

        @Schema(description = "是否渲染")
        private Boolean enabled;

        @Schema(description = "排序序号，升序排列")
        private Integer order;

        @Schema(description = "区块私有参数，按 type 由对应组件自行解释")
        private Map<String, Object> props;
    }

    // ===== 文案 =====
    // 三张文案表分别管导航、动作、状态。键缺失时前端回落到 bizForm 默认档，
    // 后端不做兜底填充：让前端能观察到「键确实缺失」并走兜底，避免配置错误被静默掩盖。

    @Schema(description = "导航文案：菜单、页签、面包屑")
    private Map<String, String> navLabels;

    @Schema(description = "动作文案：提交、取消、改约、评价等按钮")
    private Map<String, String> actionLabels;

    @Schema(description = "状态文案：订单状态标签，值为标签名与展示色")
    private Map<String, StatusLabel> statusLabels;

    /**
     * 状态标签。
     * 20261007-chenweihua：颜色随门户走而不能写死在代码里，不同形态的「已取消」配色可能不同，
     * 因此由后台配置 label 与 color 一对下发。
     */
    @Data
    @Schema(description = "状态标签")
    public static class StatusLabel implements Serializable {

        @Serial
        private static final long serialVersionUID = 1L;

        @Schema(description = "标签文案")
        private String label;

        @Schema(description = "标签展示色")
        private String color;
    }
}
