package org.flowengine.crm.application.cmd;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 客户归属变更命令对象。
 *
 * <p>20261103-chenweihua（BP-10）：写归属流水的地方有好几个
 * （新增 / 领取 / 转移 / 移入公海 / 移入垃圾池 / 被合并），
 * 每次手搓十几个字段太啰嗦，用一个命令对象把「这次归属怎么变的」一次说清楚。
 *
 * <p><b>快照字段由调用方给，不在这里推算</b>：快照要的是**变更当时**的客户属性，
 * 应用层在写流水的那一刻拿到的就是变更后的实体 —— 但「变更当时」这几个字本身有歧义，
 * 所以这里约定：命令里带的是**这次变更完成后**客户的样子，
 * 「原来归属」由调用方在改动前单独填。
 */
@Data
public class CustomerOwnershipCmd {

    /** 客户主键 */
    private Long customerId;

    /** 客户名称（冗余，列表直接显示） */
    private String customerName;

    /** 变更后的客户类型 */
    private String customerType;

    /** 变更后的客户状态 */
    private String customerStatus;

    /** 变更后的所属行业 */
    private String industry;

    /** 变更后的归属人主键 */
    private Long ownerId;

    /** 变更后的归属人姓名 */
    private String ownerName;

    /** 变更前的归属人主键 */
    private Long previousOwnerId;

    /** 变更前的归属人姓名 */
    private String previousOwnerName;

    /** 变更后是否在公海：1 是 */
    private String isPublic;

    /** 变更后的保护期起始日 */
    private LocalDate protectStart;

    /** 变更后的保护期截止日 */
    private LocalDate protectEnd;

    /** 操作方式：create / claim / transfer / to_public / trash / restore / merge */
    private String actionType;

    /** 原因 / 备注 */
    private String reason;

    /** 操作人；不传时由服务端取当前登录人 */
    private Long operatorId;

    /** 操作人姓名；不传时由服务端取当前登录人 */
    private String operatorName;

    /** 操作人部门；不传时由服务端取当前登录人 */
    private Long deptId;

    /** 操作时间；不传时由服务端取当前时间 */
    private LocalDateTime operateTime;
}
