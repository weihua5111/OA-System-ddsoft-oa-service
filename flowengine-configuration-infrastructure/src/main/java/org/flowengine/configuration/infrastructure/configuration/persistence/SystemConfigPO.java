package org.flowengine.configuration.infrastructure.configuration.persistence;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.experimental.Accessors;

/** sys_configuration 持久化对象（M4 configuration 批：表映射注解只允许出现在基础设施侧，列集与字段顺序与纯化前实体逐字一致）。 */
@Data
@Accessors(chain = true)
@TableName("sys_configuration")
public class SystemConfigPO {

    /** 配置ID */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 全局字体大小 */
    private String fontSize;

    /** 菜单样式 */
    private String menuCss;

    /** 菜单宽度 */
    private Integer menuWidth;

    /** 折叠图标 */
    private String collapseIcon;

    /** 菜单位置 */
    private String menuAddress;

    /** 菜单边距 */
    private String menuAddressMargin;

    /** 边距值 */
    private Integer menuAddressValue;

    /** 后缀 */
    private String menuAddressSuffix;

    /** 系统全局宽度 */
    private String systemWidth;

    /** 系统全局宽度值 */
    private Integer systemWidthValue;

    /** 首页背景 */
    private String indexBackground;

    /** 首页背景值 */
    private String indexBackgroundValue;

    /** 新建流程样式 */
    private String flowCss;

    /** 工作应用样式 */
    private String workCss;

    /** 应用市场服务器 */
    private String marketServer;

    /** 系统标题 */
    private String systemTitle;

    /** 系统标题图标 */
    private String systemTitleIcon;

    /** 登录logo */
    private String loginIcon;

    /** 是否启用水印 */
    private String isEnableWatermark;

    /** 水印透明度 */
    private String watermarkTransparent;

    /** 水印显示内容 */
    private String watermarkShowContent;

    /** 是否加粗 */
    private String isBold;

    /** 是否自动转换 */
    private String isAutoConvert;

    /** 自动保存开关 */
    private String autoSaveSwitch;

    /** 协同开关 */
    private String cooperateWithSwitch;

    /** IM WebSocket开关 (0=关闭, 1=开启) */
    private String imWebsocketEnabled;

    /** 同一用户最多同时登录数 */
    private Integer maxConcurrentLogins;

    // ====================  system-setting.vue） ====================

    /** 内容区宽度 */
    private Integer contentWith;

    /** 内容区背景类型：0-颜色, 1-图片 */
    private String contentWithBackground;

    /** 内容区背景值（颜色或图片路径） */
    private String contentWithBackgroundValue;

    /** 标签页模式：0-不启用, 1-启用 */
    private String labelMode;

    /** 消息推送类型：0-个推, 1-极光 */
    private String messagPushType;

    /** 消息推送Key */
    private String messagPushKey;

    /** 消息推送Secret */
    private String messagPushSecret;

    /** 短信通知开关：0-关闭, 1-开启 */
    private String smsSwitch;

    /** 短信平台：0-企业宝, 1-云mas, 2-致晟, 3-阿里云 */
    private String smsPlatform;

    /** 短信账号 */
    private String smsAccount;

    /** 短信密码 */
    private String smsPassword;

    /** 短信签名 */
    private String smsSignature;

    /** 短信通知生效用户列表（JSON 数组文本） */
    private String useSmsMemberList;

    /** 引导页配置列表（JSON 数组文本） */
    private String bootPageSwitchList;

    /** 在线预览文件插件地址 */
    private String previewIp;

    /** 在线预览端口号 */
    private String previewPost;

    /** 在线预览文件来源地址 */
    private String previewSource;

    /** 表格协同WebSocket地址 */
    private String websocketUrl;

    /** 表格协同自动保存时间(秒) */
    private Integer autoSave;

    /** 客服经理名片图片 */
    private String card;

    // ==================== 流程详情界面配置字段（对齐trunk前端 process-setting.vue） ====================

    /** 流程整体宽度 */
    private Integer indexWith;

    /** 流程头宽度 */
    private Integer headWith;

    /** 步骤条宽度 */
    private Integer flowWith;

    /** 表单区宽度 */
    private Integer formWith;

    /** 公共附件宽度 */
    private Integer publicFileWith;

    /** 相关数据宽度 */
    private Integer relatedDataWith;

    /** 意见区宽度 */
    private Integer opinionWith;

    /** 附件阅读插件类型：1-onlyoffice, 2-专用阅读器, 3-wps桌面, 4-wps协同 */
    private Integer plugInWith;

    /** 附件阅读插件配置地址 */
    private String plugInWithUrl;

    /** 附件阅读插件端口号 */
    private String plugInWithPost;

    /** 附件阅读插件文件来源地址 */
    private String plugInWithFileUrl;

    /** 附件编辑插件类型：1-onlyoffice, 2-专用阅读器, 3-wps桌面, 4-wps协同 */
    private Integer perview;

    /** 附件编辑插件配置地址 */
    private String perviewUrl;

    /** 附件编辑插件端口号 */
    private String perviewPost;

    /** 附件编辑插件文件来源地址 */
    private String perviewFileUrl;

    /** WPS协同AppID */
    private String appid;

    /** WPS协同AppKey */
    private String appkey;

    /** WPS下载地址 */
    private String downloadHost;

    /** WPS原生地址 */
    private String domain;

    /** WPS加密规则 */
    private String modifier;

    /** 文件服务器启用开关 */
    private String fileServerFlag;

    /** 文件服务器IP */
    private String fileServerIp;

    /** 文件服务器端口 */
    private String fileServerPort;

    /** 文件服务器存放路径1 */
    private String fileServerRouteOne;

    /** 文件服务器存放路径2 */
    private String fileServerRouteTwo;

    /** 文件服务器存放路径3 */
    private String fileServerRouteThree;

    /** 创建者 */
    @TableField(fill = FieldFill.INSERT)
    private String createBy;

    /** 创建时间 */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /** 更新者 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private String updateBy;

    /** 更新时间 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    /** 删除标志 */
    @TableLogic
    private String delFlag;

    /** 租户编号 */
    private String tenantCode;
}
