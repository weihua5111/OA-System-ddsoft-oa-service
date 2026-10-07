package org.flowengine.reservation.domain.enums;

/**
 * 业务形态枚举（五系统合一的核心开关）
 * 20261007-chenweihua：依据功能方案 §4.7 定义。
 *
 * <p>这是「预约/报名/工单/报修/上门服务五合一」的落点——五者不是五套代码，
 * 而是同一套内核的五组默认配置。形态只决定三件事：
 * <ol>
 *   <li>默认开启哪些环节（工单免评价与申请人确认，上门免结果确认）；</li>
 *   <li>编号前缀（预约 RSV / 报名 ENR / 工单 WO / 维修 RP / 上门 OS），避免不同形态单号混淆；</li>
 *   <li>台账术语与首页文案。</li>
 * </ol>
 * 差异<b>只体现在数据与配置</b>，代码路径必须共用；服务级可覆盖形态默认值。
 */
public enum BizFormEnum {

    /** 预约：会议室、门诊、试驾、面试等按时段占位的场景 */
    BOOKING("booking", "预约", "RSV"),
    /** 报名：活动、培训、发布会等按总量计数的场景 */
    SIGNUP("signup", "报名", "ENR"),
    /** 工单：IT 报障、咨询类，有 SLA 双时钟与优先级判定 */
    WORKORDER("workorder", "工单", "WO"),
    /** 报修维修：关联资产（设备/车辆/场地），有巡检维保与配件计费 */
    REPAIR("repair", "报修", "RP"),
    /** 上门服务：地理围栏派单，按距离排序 */
    ONSITE("onsite", "上门服务", "OS");

    private final String code;
    private final String label;
    private final String orderNoPrefix;

    BizFormEnum(String code, String label, String orderNoPrefix) {
        this.code = code;
        this.label = label;
        this.orderNoPrefix = orderNoPrefix;
    }

    public String getCode() {
        return code;
    }

    /** 默认中文名；门户文案可覆盖，前端不得硬编码 */
    public String getLabel() {
        return label;
    }

    /** 单号前缀，与 fe_rsv_portal.default_config.noPrefix 二者取其一，门户优先 */
    public String getOrderNoPrefix() {
        return orderNoPrefix;
    }

    public static BizFormEnum ofCode(String code) {
        for (BizFormEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        // 存量数据或门户配置缺失时回落预约，宁可少差异化也不让下单失败
        return BOOKING;
    }
}