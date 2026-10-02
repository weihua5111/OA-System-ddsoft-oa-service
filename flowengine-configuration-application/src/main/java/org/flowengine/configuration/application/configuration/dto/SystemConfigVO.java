package org.flowengine.configuration.application.configuration.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;
import java.util.Map;

/**
 * 20260328-陈伟华-系统配置VO
 */
@Data
@Schema(description = "系统配置")
public class SystemConfigVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "ID")
    private Long id;

    @Schema(description = "字体大小")
    private String fontSize;

    @Schema(description = "菜单样式")
    private String menuCss;

    @Schema(description = "菜单宽度")
    private Integer menuWidth;

    @Schema(description = "折叠图标")
    private String collapseIcon;

    @Schema(description = "菜单位置")
    private String menuAddress;

    @Schema(description = "菜单位置边距")
    private String menuAddressMargin;

    @Schema(description = "菜单位置值")
    private Integer menuAddressValue;

    @Schema(description = "菜单位置后缀")
    private String menuAddressSuffix;

    @Schema(description = "系统宽度")
    private String systemWidth;

    @Schema(description = "系统宽度值")
    private Integer systemWidthValue;

    @Schema(description = "首页背景")
    private String indexBackground;

    @Schema(description = "首页背景值")
    private String indexBackgroundValue;

    @Schema(description = "流程样式")
    private String flowCss;

    @Schema(description = "工作样式")
    private String workCss;

    @Schema(description = "市场服务器")
    private String marketServer;

    @Schema(description = "系统标题")
    private String systemTitle;

    @Schema(description = "系统标题图标")
    private String systemTitleIcon;

    @Schema(description = "登录图标")
    private String loginIcon;

    @Schema(description = "是否启用水印")
    private String isEnableWatermark;

    @Schema(description = "水印透明度")
    private String watermarkTransparent;

    @Schema(description = "水印显示内容")
    private String watermarkShowContent;

    @Schema(description = "是否加粗")
    private String isBold;

    @Schema(description = "是否自动转换")
    private String isAutoConvert;

    @Schema(description = "自动保存开关")
    private String autoSaveSwitch;

    @Schema(description = "协同开关")
    private String cooperateWithSwitch;

    @Schema(description = "IM WebSocket启用")
    private String imWebsocketEnabled;

    @Schema(description = "最大并发登录数")
    private Integer maxConcurrentLogins;

    // ==================== 20260822-基础设置「系统设置」菜单字段（对齐trunk前端 system-setting.vue） ====================

    @Schema(description = "内容区宽度")
    private Integer contentWith;

    @Schema(description = "内容区背景类型：0-颜色, 1-图片")
    private String contentWithBackground;

    @Schema(description = "内容区背景值（颜色或图片路径）")
    private String contentWithBackgroundValue;

    @Schema(description = "标签页模式：0-不启用, 1-启用")
    private String labelMode;

    @Schema(description = "消息推送类型：0-个推, 1-极光")
    private String messagPushType;

    @Schema(description = "消息推送Key")
    private String messagPushKey;

    @Schema(description = "消息推送Secret")
    private String messagPushSecret;

    @Schema(description = "短信通知开关：0-关闭, 1-开启")
    private String smsSwitch;

    @Schema(description = "短信平台：0-企业宝, 1-云mas, 2-致晟, 3-阿里云")
    private String smsPlatform;

    @Schema(description = "短信账号")
    private String smsAccount;

    @Schema(description = "短信密码")
    private String smsPassword;

    @Schema(description = "短信签名")
    private String smsSignature;

    @Schema(description = "短信通知生效用户列表（JSON 数组文本）")
    private String useSmsMemberList;

    @Schema(description = "引导页配置列表（JSON 数组文本）")
    private String bootPageSwitchList;

    @Schema(description = "在线预览文件插件地址")
    private String previewIp;

    @Schema(description = "在线预览端口号")
    private String previewPost;

    @Schema(description = "在线预览文件来源地址")
    private String previewSource;

    @Schema(description = "表格协同WebSocket地址")
    private String websocketUrl;

    @Schema(description = "表格协同自动保存时间(秒)")
    private Integer autoSave;

    @Schema(description = "客服经理名片图片")
    private String card;

    // ==================== 流程详情界面配置字段（对齐trunk前端 process-setting.vue） ====================

    @Schema(description = "流程整体宽度")
    private Integer indexWith;

    @Schema(description = "流程头宽度")
    private Integer headWith;

    @Schema(description = "步骤条宽度")
    private Integer flowWith;

    @Schema(description = "表单区宽度")
    private Integer formWith;

    @Schema(description = "公共附件宽度")
    private Integer publicFileWith;

    @Schema(description = "相关数据宽度")
    private Integer relatedDataWith;

    @Schema(description = "意见区宽度")
    private Integer opinionWith;

    @Schema(description = "附件阅读插件类型：1-onlyoffice, 2-专用阅读器, 3-wps桌面, 4-wps协同")
    private Integer plugInWith;

    @Schema(description = "附件阅读插件配置地址")
    private String plugInWithUrl;

    @Schema(description = "附件阅读插件端口号")
    private String plugInWithPost;

    @Schema(description = "附件阅读插件文件来源地址")
    private String plugInWithFileUrl;

    @Schema(description = "附件编辑插件类型：1-onlyoffice, 2-专用阅读器, 3-wps桌面, 4-wps协同")
    private Integer perview;

    @Schema(description = "附件编辑插件配置地址")
    private String perviewUrl;

    @Schema(description = "附件编辑插件端口号")
    private String perviewPost;

    @Schema(description = "附件编辑插件文件来源地址")
    private String perviewFileUrl;

    @Schema(description = "WPS协同AppID")
    private String appid;

    @Schema(description = "WPS协同AppKey")
    private String appkey;

    @Schema(description = "WPS下载地址")
    private String downloadHost;

    @Schema(description = "WPS原生地址")
    private String domain;

    @Schema(description = "WPS加密规则")
    private String modifier;

    @Schema(description = "文件服务器启用开关")
    private String fileServerFlag;

    @Schema(description = "文件服务器IP")
    private String fileServerIp;

    @Schema(description = "文件服务器端口")
    private String fileServerPort;

    @Schema(description = "文件服务器存放路径1")
    private String fileServerRouteOne;

    @Schema(description = "文件服务器存放路径2")
    private String fileServerRouteTwo;

    @Schema(description = "文件服务器存放路径3")
    private String fileServerRouteThree;

    // ==================== 20260823-基础设置「样式相关」菜单：自定义皮肤列表 ====================

    @Schema(description = "自定义皮肤列表")
    private List<CssSettingVO> cssSettinList;

    @Schema(description = "创建者")
    private String createBy;

    @Schema(description = "创建时间")
    private String createTime;

    @Schema(description = "更新者")
    private String updateBy;

    @Schema(description = "更新时间")
    private String updateTime;

    // ==================== 20261002-业务配置 B 组（business-setting.vue 的 findData 期望字段） ====================

    @Schema(description = "工资维护人员列表")
    private List<Map<String, Object>> wagaMaintainList;

    @Schema(description = "工资监控人员列表")
    private List<Map<String, Object>> wagaMonitorList;

    @Schema(description = "合同维护人员列表")
    private List<Map<String, Object>> contractMaintainList;

    @Schema(description = "合同监控人员列表")
    private List<Map<String, Object>> contractMonitorList;

    @Schema(description = "人事档案维护人员列表")
    private List<Map<String, Object>> recordMaintainList;

    @Schema(description = "人事档案监控人员列表")
    private List<Map<String, Object>> recordtMonitorList;

    @Schema(description = "人员选择器默认权限")
    private String defaultSelect;

    @Schema(description = "全部公司-用户列表")
    private List<Map<String, Object>> allCompanyUserList;

    @Schema(description = "指定公司-用户列表")
    private List<Map<String, Object>> assignCompanyUserList;

    @Schema(description = "全部公司-角色列表")
    private List<Map<String, Object>> allCompanyRoleList;

    @Schema(description = "指定公司-角色列表")
    private List<Map<String, Object>> assignCompanyRoleList;

    @Schema(description = "通讯录查看权限列表")
    private List<Map<String, Object>> addressBookLookList;

    @Schema(description = "通讯录编辑权限列表")
    private List<Map<String, Object>> addressBookEditList;

    @Schema(description = "首页-专题类型(逗号分隔)")
    private String indexThematicType;

    @Schema(description = "首页-栏目(逗号分隔)")
    private String indexColumn;

    @Schema(description = "首页-类型(逗号分隔)")
    private String indexType;

    @Schema(description = "文章详情-专题类型(逗号分隔)")
    private String articleThematicType;

    @Schema(description = "文章详情-栏目(逗号分隔)")
    private String articleColumn;

    @Schema(description = "文章详情-类型(逗号分隔)")
    private String articleType;

    @Schema(description = "专题详情-专题类型(逗号分隔)")
    private String thematicType;

    @Schema(description = "专题详情-栏目(逗号分隔)")
    private String thematicColumn;

    @Schema(description = "专题详情-专题(逗号分隔)")
    private String thematic;
}
