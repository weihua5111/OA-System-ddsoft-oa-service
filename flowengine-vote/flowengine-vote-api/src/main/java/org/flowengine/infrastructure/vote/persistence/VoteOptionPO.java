package org.flowengine.infrastructure.vote.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 20260417-投票选项持久化对象
 * 对应数据库表 sys_vote_option
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_vote_option")
public class VoteOptionPO extends BaseDO {

    private static final long serialVersionUID = 1L;

    /** 主键 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 投票ID */
    private Long parentId;

    /** 选项标题/问题 */
    private String contentTitle;

    /** 选择类型：1-单选 2-多选 */
    private String choiceType;

    /** 多选时最少要选多少个 */
    private Integer minChoiceNum;

    /** 多选时最大可以选多少个 */
    private Integer maxChoiceNum;

    /** 选项内容字符串（用___分隔） */
    private String contentStr;

    /** 备注 */
    private String remark;
}
