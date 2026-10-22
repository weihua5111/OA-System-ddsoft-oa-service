package org.flowengine.admin.domain.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 用户学历信息实体
 * 参照oa-jees… UserDegree实体
 */
@Data
@TableName("sys_user_degree")
public class SysUserDegree implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId("id")
    private Long degreeId;

    /** 用户ID */
    private Long userId;

    /** 开始日期 */
    @com.baomidou.mybatisplus.annotation.TableField("entrance_date")
    private LocalDateTime startDate;

    /** 结束日期 */
    @com.baomidou.mybatisplus.annotation.TableField("graduation_date")
    private LocalDateTime endDate;

    /** 学校 */
    @com.baomidou.mybatisplus.annotation.TableField("school_name")
    private String school;

    /** 专业 */
    @com.baomidou.mybatisplus.annotation.TableField("major")
    private String profession;

    /** 教育程度 */
    @com.baomidou.mybatisplus.annotation.TableField("education")
    private String educationalLevel;

    /** 学历证书 */
    @com.baomidou.mybatisplus.annotation.TableField("certificate_no")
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
