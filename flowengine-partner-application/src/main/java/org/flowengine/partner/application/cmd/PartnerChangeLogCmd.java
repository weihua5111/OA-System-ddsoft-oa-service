package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 伙伴变更流水新增入参（契约 01 卷资源 changelog，附录 A.8）。
 * 20261115-chenweihua：只写不改 —— 无修改/删除入参。
 * createTime（变更时间）服务端置当前时刻；operator 缺省取当前登录人展示名；
 * reasonCode 是内部列（N10），仅系统副作用写入，不接受客户端入参。
 */
@Data
public class PartnerChangeLogCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 所属伙伴 id（必带） */
    private Long partnerId;

    /** 变更类型：status / merge / sensitive / field 等 */
    private String changeType;

    /** 变更字段名 */
    private String fieldName;

    /** 旧值 */
    private String oldValue;

    /** 新值 */
    private String newValue;

    /** 操作人姓名（缺省取当前登录人展示名） */
    private String operator;
}