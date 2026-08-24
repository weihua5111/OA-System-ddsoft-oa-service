package org.flowengine.workflow.infrastructure.workflow.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * 用户印章图片 - 对应 oa_user_stamp_png 表
 */
@Data
@TableName("fe_wf_user_stamp_png")
public class UserStampPngPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 用户ID */
    private String userId;

    /** 用户名 */
    private String userName;

    /** 印章名称 */
    private String stampName;

    /** 印章图片URL */
    private String stampUrl;

    /** 是否默认: 0-否, 1-是 */
    private Integer isDefault;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 删除标志: 0-正常, 1-已删除 */
    private Integer delFlag;
}
