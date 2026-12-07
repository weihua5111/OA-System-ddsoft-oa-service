package org.flowengine.domain.model.form.value;

import lombok.Getter;

import java.util.Arrays;
import java.util.List;

/**
 *
 * 定义表单设计中支持的字段类型
 * 值对象是不可变的，只能通过工厂方法创建
 *
 */
@Getter
public enum FieldType {

    // ==================== 基础输入类型 ====================

    /** 单行文本 */
    INPUT_TEXT("input", "单行文本"),

    /** 多行文本 */
    TEXTAREA("textarea", "多行文本"),

    /** 数字输入 */
    INPUT_NUMBER("number", "数字输入"),

    // ==================== 日期时间类型 ====================

    /** 日期选择 */
    DATE_PICKER("date", "日期选择"),

    /** 时间选择 */
    TIME_PICKER("time", "时间选择"),

    /** 日期时间选择 */
    DATETIME_PICKER("datetime", "日期时间选择"),

    // ==================== 选择类型 ====================

    /** 下拉选择 */
    SELECT("select", "下拉选择"),

    /** 单选按钮 */
    RADIO("radio", "单选按钮"),

    /** 复选框 */
    CHECKBOX("checkbox", "复选框"),

    /** 开关 */
    SWITCH("switch", "开关"),

    /** 滑块 */
    SLIDER("slider", "滑块"),

    // ==================== 文件上传类型 ====================

    /** 图片上传 */
    IMAGE_UPLOAD("image", "图片上传"),

    /** 文件上传 */
    FILE_UPLOAD("file", "文件上传"),

    /** 多媒体上传 */
    MULTIMEDIA_UPLOAD("multimedia", "多媒体上传"),

    // ==================== 高级类型 ====================

    /** 富文本编辑器 */
    RICH_TEXT("richtext", "富文本编辑器"),

    /** 编辑器 */
    EDITOR("editor", "编辑器"),

    /** Markdown编辑器 */
    MARKDOWN("markdown", "Markdown编辑器"),

    // ==================== 数据展示类型 ====================

    /** 静态文本 */
    STATIC_TEXT("static", "静态文本"),

    /** 分隔符 */
    DIVIDER("divider", "分隔符"),

    /** 分组标题 */
    GROUP_TITLE("groupTitle", "分组标题"),

    // ==================== 业务相关类型 ====================

    /** 用户选择 */
    USER_SELECT("userSelect", "用户选择"),

    /** 部门选择 */
    DEPT_SELECT("deptSelect", "部门选择"),

    /** 角色选择 */
    ROLE_SELECT("roleSelect", "角色选择"),

    /** 岗位选择 */
    POST_SELECT("postSelect", "岗位选择"),

    // ==================== 其他类型 ====================

    /** 评分 */
    RATE("rate", "评分"),

    /** 颜色选择 */
    COLOR_PICKER("color", "颜色选择"),

    /** 省市区选择 */
    CASCADER("cascader", "省市区选择"),

    /** 二维码 */
    QRCODE("qrcode", "二维码"),

    /** 条形码 */
    BARCODE("barcode", "条形码"),

    /** 签名 */
    SIGNATURE("signature", "手写签名"),

    /** 地理位置 */
    LOCATION("location", "地理位置"),

    /** 隐藏字段 */
    HIDDEN("hidden", "隐藏字段");

    /** 类型编码 */
    private final String code;

    /** 类型名称 */
    private final String name;

    FieldType(String code, String name) {
        this.code = code;
        this.name = name;
    }

    /**
     * 获取类型编码
     */
    public String getCode() {
        return code;
    }

    /**
     * 获取类型名称
     */
    public String getName() {
        return name;
    }

    /**
     *
     * @param code 类型编码
     * @return 对应的枚举值，如果未找到则返回null
     */
    public static FieldType fromCode(String code) {
        if (code == null) {
            return null;
        }
        for (FieldType type : values()) {
            if (type.code.equalsIgnoreCase(code)) {
                return type;
            }
        }
        return null;
    }

    /**
     *
     * @param name 类型名称
     * @return 对应的枚举值，如果未找到则返回null
     */
    public static FieldType fromName(String name) {
        if (name == null) {
            return null;
        }
        for (FieldType type : values()) {
            if (type.name.equals(name)) {
                return type;
            }
        }
        return null;
    }

    /**
     *
     * @param code 类型编码
     * @return true 表示是文本类型
     */
    public static boolean isTextType(String code) {
        FieldType type = fromCode(code);
        return type == INPUT_TEXT || type == TEXTAREA;
    }

    /**
     *
     * @param code 类型编码
     * @return true 表示是日期时间类型
     */
    public static boolean isDateTimeType(String code) {
        FieldType type = fromCode(code);
        return type == DATE_PICKER || type == TIME_PICKER || type == DATETIME_PICKER;
    }

    /**
     *
     * @param code 类型编码
     * @return true 表示是选择类型
     */
    public static boolean isSelectType(String code) {
        FieldType type = fromCode(code);
        return type == SELECT || type == RADIO || type == CHECKBOX;
    }

    /**
     *
     * @param code 类型编码
     * @return true 表示是文件上传类型
     */
    public static boolean isUploadType(String code) {
        FieldType type = fromCode(code);
        return type == IMAGE_UPLOAD || type == FILE_UPLOAD || type == MULTIMEDIA_UPLOAD;
    }

    /**
     *
     * @param code 类型编码
     * @return true 表示是组织机构选择类型
     */
    public static boolean isOrgSelectType(String code) {
        FieldType type = fromCode(code);
        return type == USER_SELECT || type == DEPT_SELECT || type == ROLE_SELECT || type == POST_SELECT;
    }

    /**
     *
     * @param code 类型编码
     * @return true 表示是编辑器类型
     */
    public static boolean isEditorType(String code) {
        FieldType type = fromCode(code);
        return type == RICH_TEXT || type == EDITOR || type == MARKDOWN;
    }

    /**
     *
     * @param code 类型编码
     * @return true 表示需要存储值
     */
    public static boolean needsStorage(String code) {
        FieldType type = fromCode(code);
        return type != null && type != DIVIDER && type != GROUP_TITLE && type != STATIC_TEXT;
    }

    /**
     *
     * @param code 类型编码
     * @return true 表示支持默认值
     */
    public static boolean supportsDefaultValue(String code) {
        FieldType type = fromCode(code);
        return type != null && type != HIDDEN && type != DIVIDER && type != GROUP_TITLE;
    }

    /**
     *
     * @return 输入类型列表
     */
    public static List<FieldType> getInputTypes() {
        return Arrays.asList(INPUT_TEXT, TEXTAREA, INPUT_NUMBER);
    }

    /**
     *
     * @return 日期时间类型列表
     */
    public static List<FieldType> getDateTimeTypes() {
        return Arrays.asList(DATE_PICKER, TIME_PICKER, DATETIME_PICKER);
    }

    /**
     *
     * @return 选择类型列表
     */
    public static List<FieldType> getSelectTypes() {
        return Arrays.asList(SELECT, RADIO, CHECKBOX, SWITCH, SLIDER);
    }

    /**
     *
     * @return 上传类型列表
     */
    public static List<FieldType> getUploadTypes() {
        return Arrays.asList(IMAGE_UPLOAD, FILE_UPLOAD, MULTIMEDIA_UPLOAD);
    }

    /**
     *
     * @return 编辑器类型列表
     */
    public static List<FieldType> getEditorTypes() {
        return Arrays.asList(RICH_TEXT, EDITOR, MARKDOWN);
    }

    /**
     *
     * @return 组织机构选择类型列表
     */
    public static List<FieldType> getOrgSelectTypes() {
        return Arrays.asList(USER_SELECT, DEPT_SELECT, ROLE_SELECT, POST_SELECT);
    }

    /**
     *
     * @param code 类型编码
     * @return true 表示是数值类型
     */
    public static boolean isNumberType(String code) {
        return INPUT_NUMBER.code.equals(code);
    }

    /**
     *
     * @param code 类型编码
     * @return true 表示是布尔类型
     */
    public static boolean isBooleanType(String code) {
        return SWITCH.code.equals(code);
    }
}
