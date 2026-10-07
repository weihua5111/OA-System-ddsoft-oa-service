package org.flowengine.reservation.domain.enums;

/**
 * 签到方式枚举。
 * 20261007-chenweihua：依据功能方案 §5.3 步骤 7 与 fe_rsv_service_rule.checkin_mode 定义。
 *
 * <p>四种方式的取证强度不同：二维码与核销码能证明「本人到场」，定位只能证明「设备在附近」，
 * 手动则是兜底（门禁坏了、老人不会用手机）。所以核验端必须记录用的是哪种方式——
 * 发生「他说他来了」的争议时，只有 qrcode/code 能作为强证据。
 */
public enum CheckinModeEnum {

    /** 扫动态二维码，防截屏盗用，访客与活动的默认方式 */
    QRCODE("qrcode", "二维码"),
    /** 输入核销码，无摄像头或离线场景 */
    CODE("code", "核销码"),
    /** 定位签到，需落在服务地点围栏内 */
    LOCATION("location", "定位"),
    /** 人工代签，必须留操作人与原因 */
    MANUAL("manual", "手动");

    private final String code;
    private final String label;

    CheckinModeEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    /** 配置缺失时回落二维码：它是取证强度最高且用户成本最低的一种 */
    public static CheckinModeEnum ofCode(String code) {
        for (CheckinModeEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return QRCODE;
    }
}
