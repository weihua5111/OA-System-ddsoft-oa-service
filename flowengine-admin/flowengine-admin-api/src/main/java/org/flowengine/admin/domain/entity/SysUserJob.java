package org.flowengine.admin.domain.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 用户工作经历实体
 * 参照oa-jees… UserJobInfo实体
 */
@Data
@TableName("sys_user_job")
public class SysUserJob implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId("job_id")
    private Long jobId;

    /** 用户ID */
    private Long userId;

    /** 开始日期 */
    private LocalDateTime startDate;

    /** 结束日期 */
    private LocalDateTime endDate;

    /** 单位名称 */
    private String unitName;

    /** 岗位 */
    private String post;

    /** 离职证明 */
    private String certificate;

    /** 备注 */
    private String remark;

    /** 删除标志（0=存在，1=删除） */
    private String delFlag;

    /** 创建者 */
    private String createBy;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新者 */
    private String updateBy;

    /** 更新时间 */
    private LocalDateTime updateTime;
}
