package org.flowengine.reservation.domain.enums;

import org.flowengine.common.core.exception.ServiceException;

/**
 * 服务资源类型（库存语义）枚举
 * 20261007-chenweihua：依据功能方案 §8.1.2 与任务清单 P1-6b 定义。
 *
 * <p>解决什么问题：{@code fe_rsv_service.service_type} 曾是与
 * {@code fe_rsv_resource.resource_type} 同义的裸 String（取值 person/asset/virtual），
 * 无枚举即无兜底，非法值原样穿透落库，后续读库侧拿它匹配资源/库存时静默失配。
 * 本轮补上枚举 + <b>fail-closed 白名单校验</b>：只有三个合法值能通过
 * {@link #requireValid(String)}，非法值直接抛错拒绝，而不是悄悄回落默认值
 * （回落会把运维的配置错误掩盖成「某个服务行为怪异」，更难排查）。
 *
 * <p>与展示语义 {@code resource_kind}（6 值）正交，不可混谈：本枚举只管
 * 「库存能不能被占用」这一件事。
 */
public enum ServiceTypeEnum {

    /** 人员：按个人能力/档期占用，派单匹配资源标签 */
    PERSON("person", "人员"),
    /** 空间物品：会议室、设备、车辆等按物理资源占用 */
    ASSET("asset", "空间物品"),
    /** 虚拟容量：名额池/号源等只计数不占物理资源 */
    VIRTUAL("virtual", "虚拟容量");

    private final String code;
    private final String label;

    ServiceTypeEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    /**
     * fail-closed 白名单校验：合法值原样返回，非法值抛错。
     *
     * <p>为什么拒绝而非回落：service_type 是「解析后直接决定走哪套库存逻辑」的字段，
     * 任何一个写入侧的笔误（如前端下拉失配、脏数据导入）都应立刻暴露给配置者，
     * 而不是让下单链路拿到意外值。这与 BizFormEnum#ofCode 的回落策略刻意不同——
     * bizForm 缺失回落到预约是「少差异化」，service_type 非法是「撞上未知分支」，
     * 两者风险性质不一样。
     *
     * @param raw 待校验值，可为空
     * @return 合法值原样
     * @throws ServiceException 值非法或为空时抛出，附可读原因（规范 §5.5：不用裸抛底层异常）
     */
    public static String requireValid(String raw) {
        for (ServiceTypeEnum item : values()) {
            if (item.code.equals(raw)) {
                return raw;
            }
        }
        throw new ServiceException(
                "服务资源类型非法：" + raw + "，仅支持 " + joinCodes() + "（person/asset/virtual）");
    }

    /** 合法的三个取值，用于报错信息。 */
    private static String joinCodes() {
        StringBuilder sb = new StringBuilder();
        for (ServiceTypeEnum item : values()) {
            if (!sb.isEmpty()) {
                sb.append('/');
            }
            sb.append(item.code);
        }
        return sb.toString();
    }
}