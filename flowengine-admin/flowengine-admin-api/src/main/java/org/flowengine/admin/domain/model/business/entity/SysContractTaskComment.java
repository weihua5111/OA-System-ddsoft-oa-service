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
 * 合同任务评论实体（前端 {@code TaskComment}）
 *
 * <p>20261104-chenweihua {@code contractId} 是冗余列：删合同时可以一条 UPDATE 清掉全部评论，
 * 不用先查该合同的任务ID列表再 IN 删除——任务多时会踩到 IN 长度上限，也会漏掉并发新增的行。</p>
 */
@Data
@Accessors(chain = true)
@TableName("sys_contract_task_comment")
public class SysContractTaskComment implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long taskId;

    /** 冗余合同ID，只为级联清理用 */
    private Long contractId;

    private String content;

    private Long userId;

    /** 评论人姓名快照 */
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
