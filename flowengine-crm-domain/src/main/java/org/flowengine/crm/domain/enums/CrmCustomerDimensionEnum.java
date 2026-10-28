package org.flowengine.crm.domain.enums;

import java.util.Arrays;

/**
 * 客户数据分析的分组维度。
 * 20261026-chenweihua：维度取值必须是封闭集合 ——
 * 客户分析页的维度下拉框只有这九项，前端传了别的值要么报错要么静默回落，
 * 两种都会让页面上「我选的是 A，出来的却是 B 的数据」这件事很难被当场发现。
 *
 * <p>维度到列的映射放在基础设施侧（列名是持久化细节），
 * 维度到展示名的映射放在这里（枚举 code 对应哪个中文名是业务知识）。
 */
public enum CrmCustomerDimensionEnum {

    /** 客户来源 */
    SOURCE("source", "客户来源"),
    /** 客户状态 */
    STATUS("status", "客户状态"),
    /** 客户类型 */
    TYPE("type", "客户类型"),
    /** 客户星级 */
    LEVEL("level", "客户星级"),
    /** 所属行业 */
    INDUSTRY("industry", "所属行业"),
    /** 所在城市 */
    CITY("city", "所在城市"),
    /** 所在省份 */
    PROVINCE("province", "所在省份"),
    /** 归属部门 */
    DEPT("dept", "归属部门"),
    /** 归属人 */
    OWNER("owner", "归属人");

    /** 分组值为空时的展示文案 */
    private static final String EMPTY_GROUP_NAME = "未填写";

    private final String code;
    private final String label;

    CrmCustomerDimensionEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    /** 按 code 取维度，取不到返回 null（由调用方决定回落还是报错） */
    public static CrmCustomerDimensionEnum ofCode(String code) {
        if (code == null) {
            return null;
        }
        return Arrays.stream(values())
                .filter(item -> item.code.equalsIgnoreCase(code.trim()))
                .findFirst()
                .orElse(null);
    }

    /**
     * 分组值转展示名。
     * 20261026-chenweihua：枚举维度翻成契约 §3 的中文名，自由文本维度原样返回 ——
     * 出参里只有一个 groupName 字段，没有第二个 label 字段，
     * 所以展示名必须在这里一次给全，前端拿到的就能直接渲染。
     */
    public String displayName(String value) {
        if (value == null || value.isBlank()) {
            return EMPTY_GROUP_NAME;
        }
        return switch (this) {
            case SOURCE -> {
                CustomerSourceEnum source = CustomerSourceEnum.ofCode(value);
                yield source == null ? value : source.getLabel();
            }
            case STATUS -> {
                CustomerStatusEnum status = CustomerStatusEnum.ofCode(value);
                yield status == null ? value : status.getLabel();
            }
            case TYPE -> {
                CustomerTypeEnum type = CustomerTypeEnum.ofCode(value);
                yield type == null ? value : type.getLabel();
            }
            case LEVEL -> {
                CustomerLevelEnum level = levelOf(value);
                yield level == null ? value : level.getLabel();
            }
            default -> value;
        };
    }

    /** 星级分组值转枚举；星级列是整数，分组值是十进制文本 */
    private CustomerLevelEnum levelOf(String value) {
        try {
            int code = Integer.parseInt(value.trim());
            return Arrays.stream(CustomerLevelEnum.values())
                    .filter(item -> item.getCode() == code)
                    .findFirst()
                    .orElse(null);
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
