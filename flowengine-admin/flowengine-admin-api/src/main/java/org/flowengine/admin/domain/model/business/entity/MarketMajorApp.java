package org.flowengine.admin.domain.model.business.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 市场专业应用 - 充血模型
 * <p>
 * 参照oa-jees… ConfigurationCustomProgram实现
 *
 * @author ChenWeihua
 */
@Data
@TableName("sys_market_major_app")
public class MarketMajorApp implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 应用名称 */
    private String name;

    /** 应用编码 */
    private String code;

    /** 应用图标 */
    private String icon;

    /** 分类ID */
    private Long classifyId;

    /** 类型：1-接口，2-SQL语句 */
    private String type;

    /** SQL配置名称 */
    private String sqlConfigName;

    /** SQL内容 */
    private String content;

    /** 请求方式 */
    private String reqType;

    /** 请求头JSON */
    private String headersJson;

    /** 请求体原始JSON */
    private String rawJsonData;

    /** SQL结果返回结构 */
    private String sqlResultStructures;

    /** 背景颜色 */
    private String backgroundColor;

    /** 文字颜色 */
    private String textColor;

    /** 边框颜色 */
    private String borderColor;

    /** 字体大小 */
    private Integer fontSize;

    /** 宽度 */
    private Integer width;

    /** 高度 */
    private Integer height;

    /** 图片1 */
    private String img1;

    /** 图片2 */
    private String img2;

    /** 是否启用 */
    private String enabled;

    /** 是否新窗口打开 */
    private Integer isNewWindow;

    /** 是否显示 */
    private Integer isShow;

    /** 关联用户ID(JSON数组) */
    private String userIds;

    /** 关联部门ID(JSON数组) */
    private String deptIds;

    /** 关联角色ID(JSON数组) */
    private String roleIds;

    /** 排序 */
    private Integer sort;

    /** 备注 */
    private String remark;

    /** 租户ID */
    private Long tenantId;

    /** 删除标志：0-未删除，1-已删除 */
    private String delFlag;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 创建者 */
    private String createBy;

    /** 更新时间 */
    private LocalDateTime updateTime;

    /** 更新者 */
    private String updateBy;

    /** 乐观锁版本 */
    private Long version;

    // ==================== 静态工厂方法 ====================

    public static MarketMajorApp createInterfaceApp(String name, String code, String icon,
                                                     Long classifyId, String operator) {
        MarketMajorApp app = new MarketMajorApp();
        app.name = name;
        app.code = code;
        app.icon = icon;
        app.classifyId = classifyId;
        app.type = TYPE_INTERFACE;
        app.enabled = ENABLED;
        app.isShow = 1;
        app.isNewWindow = 0;
        app.sort = 0;
        app.createTime = LocalDateTime.now();
        app.createBy = operator;
        app.delFlag = "0";
        return app;
    }

    public static MarketMajorApp createSqlApp(String name, String code, String icon,
                                              Long classifyId, String sqlConfigName,
                                              String content, String operator) {
        MarketMajorApp app = new MarketMajorApp();
        app.name = name;
        app.code = code;
        app.icon = icon;
        app.classifyId = classifyId;
        app.type = TYPE_SQL;
        app.sqlConfigName = sqlConfigName;
        app.content = content;
        app.enabled = ENABLED;
        app.isShow = 1;
        app.isNewWindow = 0;
        app.sort = 0;
        app.createTime = LocalDateTime.now();
        app.createBy = operator;
        app.delFlag = "0";
        return app;
    }

    // ==================== 业务方法 ====================

    public void updateBasic(String name, String code, String icon) {
        this.name = name;
        this.code = code;
        this.icon = icon;
    }

    public void updateInterfaceConfig(String reqType, String headersJson, String rawJsonData) {
        this.type = TYPE_INTERFACE;
        this.reqType = reqType;
        this.headersJson = headersJson;
        this.rawJsonData = rawJsonData;
    }

    public void updateSqlConfig(String sqlConfigName, String sqlResultStructures, String content) {
        this.type = TYPE_SQL;
        this.sqlConfigName = sqlConfigName;
        this.sqlResultStructures = sqlResultStructures;
        this.content = content;
    }

    public void updateStyle(String backgroundColor, String textColor, String borderColor,
                            Integer fontSize, Integer width, Integer height) {
        this.backgroundColor = backgroundColor;
        this.textColor = textColor;
        this.borderColor = borderColor;
        this.fontSize = fontSize;
        this.width = width;
        this.height = height;
    }

    public void enable() {
        this.enabled = ENABLED;
    }

    public void disable() {
        this.enabled = DISABLED;
    }

    public boolean isEnabled() {
        return ENABLED.equals(this.enabled);
    }

    public boolean isDisabled() {
        return !isEnabled();
    }

    public boolean isInterfaceType() {
        return TYPE_INTERFACE.equals(this.type);
    }

    public boolean isSqlType() {
        return TYPE_SQL.equals(this.type);
    }

    public boolean isNewWindow() {
        return this.isNewWindow != null && this.isNewWindow == 1;
    }

    public boolean isShow() {
        return this.isShow != null && this.isShow == 1;
    }

    // ==================== with方法（不可变更新） ====================

    public MarketMajorApp withName(String newName) {
        MarketMajorApp copy = new MarketMajorApp();
        copy.id = this.id;
        copy.name = newName;
        copy.code = this.code;
        copy.icon = this.icon;
        copy.classifyId = this.classifyId;
        copy.type = this.type;
        copy.sqlConfigName = this.sqlConfigName;
        copy.content = this.content;
        copy.reqType = this.reqType;
        copy.headersJson = this.headersJson;
        copy.rawJsonData = this.rawJsonData;
        copy.sqlResultStructures = this.sqlResultStructures;
        copy.backgroundColor = this.backgroundColor;
        copy.textColor = this.textColor;
        copy.borderColor = this.borderColor;
        copy.fontSize = this.fontSize;
        copy.width = this.width;
        copy.height = this.height;
        copy.img1 = this.img1;
        copy.img2 = this.img2;
        copy.enabled = this.enabled;
        copy.isNewWindow = this.isNewWindow;
        copy.isShow = this.isShow;
        copy.userIds = this.userIds;
        copy.deptIds = this.deptIds;
        copy.roleIds = this.roleIds;
        copy.sort = this.sort;
        copy.remark = this.remark;
        copy.tenantId = this.tenantId;
        copy.delFlag = this.delFlag;
        copy.createTime = this.createTime;
        copy.createBy = this.createBy;
        copy.updateTime = this.updateTime;
        copy.updateBy = this.updateBy;
        copy.version = this.version;
        copy.deleted = this.deleted;
        return copy;
    }

    // ==================== 常量定义 ====================
    public static final String TYPE_INTERFACE = "1";
    public static final String TYPE_SQL = "2";

    public static final String ENABLED = "1";
    public static final String DISABLED = "0";

    private Boolean deleted = false;
}

