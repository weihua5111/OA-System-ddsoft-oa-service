package org.flowengine.reservation.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;

/**
 * 预约单资源关联。
 * 20261007-chenweihua：一场服务可能是「主刀医生 + 助手护士」「主讲人 + 助教」，
 * 主受约人同时冗余在 fe_rsv_order.assignee_user_id（列表页免联表），
 * 协作者只在本表，用 resource_role 区分主次。
 */
@Data
@Accessors(chain = true)
@TableName("fe_rsv_order_resource")
public class FeRsvOrderResource implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long orderId;
    private Long resourceId;

    /** main 主受约人 / assistant 协作 */
    private String resourceRole;

    private Long userId;
    private String roleDesc;

    /** pending 待确认 / accepted 已接受 / rejected 已拒绝 */
    private String status;
}
