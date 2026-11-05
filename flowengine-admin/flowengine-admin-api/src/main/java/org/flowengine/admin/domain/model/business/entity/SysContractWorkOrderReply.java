package org.flowengine.admin.domain.model.business.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 合同工单回复实体（前端 {@code WorkOrderReplyItem}）
 *
 * <p>20261105-chenweihua 需求「工单任何人都可以一直回复、回复以时间轴展示」的载体。
 * 只追加不编辑：没有更新单条回复的接口，因此实体上除主键与审计列外，
 * 业务列一次写定就不再改。</p>
 *
 * <p>{@code contractId} 是冗余列（同 {@link SysContractTaskComment}）：删合同时一条 UPDATE
 * 就能清掉全部回复，不用先查工单ID再 IN 删除。{@code userId/userName/userAvatar} 一律
 * 由服务端按登录态写入，不采信前端传值——否则可以以他人名义在工单下留痕。</p>
 */
@Data
@Accessors(chain = true)
@TableName("sys_contract_work_order_reply")
public class SysContractWorkOrderReply implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long workOrderId;

    /** 冗余合同ID，只为级联清理用 */
    private Long contractId;

    private String content;

    private Long userId;

    /** 回复人姓名快照 */
    private String userName;

    private String userAvatar;

    @TableField(fill = FieldFill.INSERT)
    private String createBy;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private String updateBy;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    @TableLogic
    private String delFlag;
}
