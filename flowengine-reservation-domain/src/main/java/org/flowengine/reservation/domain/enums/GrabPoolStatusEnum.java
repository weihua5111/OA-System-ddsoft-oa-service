package org.flowengine.reservation.domain.enums;

/**
 * 抢单池状态枚举。
 * 20261007-chenweihua：抢单是典型的「一单只能成交一次」场景，
 * 状态必须与库存一样用条件更新推进——所以可抢的前置态只有一个（in_pool），
 * claimed 是终态，后续再有人点抢单必须拿到明确失败而不是静默成功。
 */
public enum GrabPoolStatusEnum {

    /** 在池中，可被抢 */
    IN_POOL("in_pool", "待抢"),
    /** 已被抢走 */
    CLAIMED("claimed", "已抢"),
    /** 超过 grab_deadline 无人抢 */
    EXPIRED("expired", "已超时"),
    /** 管理员转人工派单 */
    CONVERTED("converted", "已转人工");

    private final String code;
    private final String label;

    GrabPoolStatusEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }
}
