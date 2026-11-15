package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 伙伴跟进记录新增/修改入参（契约 01 卷资源 follow，附录 A.7）。
 * 20261115-chenweihua：字段以附录 A 为准；version 修改必带。remark 不在对外形状，不收。
 * 修改时 partnerId 不可变更，服务层以存量记录的 partnerId 为准；
 * createTime（跟进时间）新建时由服务端置当前时刻，修改不接受客户端入参。
 */
@Data
public class PartnerFollowCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    /** 所属伙伴 id（新建必带） */
    private Long partnerId;

    /** partner_follow_type 枚举：phone / visit / online / meeting / other */
    private String followType;

    /** 跟进内容（必填） */
    private String content;

    /** 下一步计划 */
    private String nextPlan;

    /** 下次跟进时间，yyyy-MM-dd HH:mm:ss */
    private String nextTime;

    /** 跟进人姓名（缺省取当前登录人展示名） */
    private String followerName;

    /** 乐观锁版本号：修改必带 */
    private Integer version;
}