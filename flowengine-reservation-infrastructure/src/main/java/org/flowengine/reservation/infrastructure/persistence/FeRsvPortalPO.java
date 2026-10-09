package org.flowengine.reservation.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;
import java.time.LocalDateTime;
import org.flowengine.common.mybatis.handler.JsonbTypeHandler;

/**
 * 20261009-chenweihua
 * FeRsvPortal 持久化对象（fe_rsv_portal）。
 * 规范 §5.3：表映射注解只允许出现在 infrastructure 侧 PO，领域实体保持零 MyBatis 依赖的纯 POJO。
 */
@Data
@Accessors(chain = true)
@TableName("fe_rsv_portal")
public class FeRsvPortalPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String code;

    private String name;

    private String bizForm;

    private Long parentId;

    private String portalKey;

    private String siteName;

    private String siteSubtitle;

    private String logoUrl;

    private String logoDarkUrl;

    private String faviconUrl;

    private String brandColor;

    private String accentColor;

    @TableField(typeHandler = JsonbTypeHandler.class)
    private String colorTokens;

    private String themeMode;

    private String fontFamily;

    private String radiusStyle;

    private String density;

    private String loginBgUrl;

    private String loginDisplayMode;

    private String welcomeText;

    private String termsText;

    private String showPowerBy;

    private String heroTitle;

    private String heroSubtitle;

    @TableField(typeHandler = JsonbTypeHandler.class)
    private String bannerUrls;

    private String noticeText;

    @TableField(typeHandler = JsonbTypeHandler.class)
    private String quickEntries;

    @TableField(typeHandler = JsonbTypeHandler.class)
    private String layoutBlocks;

    @TableField(typeHandler = JsonbTypeHandler.class)
    private String navLabels;

    @TableField(typeHandler = JsonbTypeHandler.class)
    private String actionLabels;

    @TableField(typeHandler = JsonbTypeHandler.class)
    private String statusLabels;

    private String notifySenderName;

    private String notifyFooter;

    private String smsSign;

    @TableField(typeHandler = JsonbTypeHandler.class)
    private String featureFlags;

    @TableField(typeHandler = JsonbTypeHandler.class)
    private String defaultConfig;

    private String status;

    private String remark;

    private String delFlag;

    private Long createBy;

    private LocalDateTime createTime;

    private Long updateBy;

    private LocalDateTime updateTime;

}
