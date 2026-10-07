package org.flowengine.reservation.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 门户品牌配置（白标）。
 * 20261007-chenweihua：对应 fe_rsv_portal，承载「换 Logo 换配色换文案即成另一套系统」的白标能力。
 *
 * <p>本类是领域模型与持久化对象合一，与项目 avue/freeflow 模块的既有约定一致，
 * 不另设 DO 层——多一层转换只为换个类名，收益为零而映射错误风险翻倍。
 *
 * <p>九个 jsonb 字段（colorTokens/bannerUrls/navLabels/actionLabels/statusLabels/
 * quickEntries/layoutBlocks/featureFlags/defaultConfig）一律声明为 String：
 * 它们的结构随门户形态与前端渲染需求演进，此刻定死强类型等于给自己埋下改不动的债。
 * String 承接后在应用层用 ObjectMapper 与 {@code PortalConfigVO} 互转，
 * 契约变更只动转换代码，不动表结构。
 */
@Data
@Accessors(chain = true)
@TableName("fe_rsv_portal")
public class FeRsvPortal implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 门户编码（内部管理用，可重复） */
    private String code;

    /** 门户名称（管理后台列表展示用） */
    private String name;

    /** 业务形态 booking/signup/workorder/repair/onsite，五系统合一的归口字段 */
    private String bizForm;

    /**
     * 上级门户 ID，用于品牌级联继承：本级未配的项向上回落，再回落 bizForm 默认档。
     * 为空表示形态默认档门户（五个预置门户本身就是这个角色）。
     */
    private Long parentId;

    /** 门户标识（对外访问键，URL 里用它，一个门户对外就是一个可分享的地址） */
    private String portalKey;

    // ===== 品牌 =====

    private String siteName;
    private String siteSubtitle;
    private String logoUrl;
    private String logoDarkUrl;
    private String faviconUrl;

    // ===== 主题 =====

    private String brandColor;
    private String accentColor;

    /** 颜色令牌 JSON：主色/强调色/侧栏背景/文字/边框等，前端灌入 CSS 变量 */
    private String colorTokens;

    private String themeMode;
    private String fontFamily;
    private String radiusStyle;
    private String density;

    // ===== 登录页 =====

    private String loginBgUrl;
    private String loginDisplayMode;
    private String welcomeText;
    private String termsText;
    private String showPowerBy;

    // ===== 首页 =====

    private String heroTitle;
    private String heroSubtitle;

    /** 轮播图 JSON 数组 */
    private String bannerUrls;

    private String noticeText;

    /** 快捷入口 JSON 数组 */
    private String quickEntries;

    /** 首页区块 JSON 数组，type 决定渲染哪种区块，order 决定排序，enabled 决定是否渲染 */
    private String layoutBlocks;

    // ===== 文案 =====

    /** 导航文案 JSON：菜单、页签、面包屑 */
    private String navLabels;

    /** 动作文案 JSON：提交、取消、改约、评价等按钮 */
    private String actionLabels;

    /** 状态文案 JSON：订单状态到「标签名+展示色」的映射 */
    private String statusLabels;

    // ===== 通知与扩展 =====

    private String notifySenderName;
    private String notifyFooter;
    private String smsSign;

    /** 差异开关 JSON */
    private String featureFlags;

    /**
     * 该形态默认配置档 JSON（环节开关 noPrefix/SLA 口径/默认术语）。
     * 服务级未配某项时读此值——这是「五系统合一开箱即用」的数据基础：
     * 换形态只是换一条门户记录的 default_config，不改一行代码。
     */
    private String defaultConfig;

    // ===== 通用 =====

    private String status;
    private String remark;

    /**
     * 逻辑删除标记。
     * 刻意不加 @TableLogic：本项目的 MybatisPlusConfig 手工创建 SqlSessionFactory，
     * 全局 logic-delete-field 配置未必被 MP 自动装配读取，@TableLogic 行为不确定。
     * 改为在 Repository 层用 LambdaWrapper 显式处理，与 avue 模块同一约定。
     */
    private String delFlag;

    private Long createBy;
    private LocalDateTime createTime;
    private Long updateBy;
    private LocalDateTime updateTime;
}
