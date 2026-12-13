package org.flowengine.infrastructure.hr.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.time.LocalDateTime;

/**
 * 人事编制（部门×岗位×年度）持久化对象（表 hr_headcount）。
 *
 * <p>规范 R1/R2（ADR-0006）：表映射注解只允许出现在 infrastructure 侧 PO，领域实体保持纯 JavaBean。
 * 列集与剥离前域实体逐字一致：仅 @TableName + @TableId(ASSIGN_ID)，无 fill/@TableLogic/@Version，
 * 逻辑删与乐观锁由仓储实现显式处理。
 */
@Data
@Accessors(chain = true)
@TableName("hr_headcount")
public class HrHeadcountPO {

    /** 主键（雪花 ID，应用层生成，序列化为字符串避免前端精度丢失） */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 部门 sys_dept.dept_id */
    private Long deptId;

    /** 岗位 sys_post.post_id */
    private Long postId;

    /** 编制年度 */
    private Integer year;

    /** 编制人数 */
    private Integer count;

    /** 编制说明/调整原因 */
    private String reason;

    /** 备注 */
    private String remark;

    /** 逻辑删除标志（0 存在 1 删除；显式 UPDATE，不用 @TableLogic） */
    private String delFlag;

    /** 租户 id */
    private String tenantId;

    /** 乐观锁版本号：修改必带，仓储显式 WHERE revision 且 SET revision+1（不用 @Version） */
    private Integer revision;

    private String createBy;

    private LocalDateTime createTime;

    private String updateBy;

    private LocalDateTime updateTime;
}
