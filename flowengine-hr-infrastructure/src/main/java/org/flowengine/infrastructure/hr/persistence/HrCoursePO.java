package org.flowengine.infrastructure.hr.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 培训课程持久化对象（表 hr_course）。
 *
 * <p>规范 R1/R2（ADR-0006）：表映射注解只允许出现在 infrastructure 侧 PO，领域实体保持纯 JavaBean。
 * 列集与剥离前域实体逐字一致：仅 @TableName + @TableId(ASSIGN_ID)，无 fill/@TableLogic/@Version，
 * 逻辑删与乐观锁由仓储实现显式处理。
 */
@Data
@Accessors(chain = true)
@TableName("hr_course")
public class HrCoursePO {

    /** 主键（雪花 ID，应用层生成，序列化为字符串避免前端精度丢失） */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 课程名称（契约 name） */
    private String name;

    /** 课程类别（契约 category，种子中文枚举逐字）：通用 / 专业 / 管理 */
    private String category;

    /** 讲师（契约 lecturer） */
    private String lecturer;

    /** 课时（小时，契约 hours；种子整数 2~8，DTO number 允许小数） */
    private BigDecimal hours;

    /** 学分（契约 credits；完成态报名按课程学分沉淀） */
    private BigDecimal credits;

    /** 课程大纲与目标说明（契约 description，长文本，不作查询过滤） */
    private String description;

    /** 课件附件 JSON 文本 [{name, url}]（契约 attachments HrAttachment[]），整块读写 */
    private String attachments;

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
