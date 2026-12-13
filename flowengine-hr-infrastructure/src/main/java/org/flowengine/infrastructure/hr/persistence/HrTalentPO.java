package org.flowengine.infrastructure.hr.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.time.LocalDateTime;

/**
 * 人才库持久化对象（表 hr_talent）。
 *
 * <p>规范 R1/R2（ADR-0006）：表映射注解只允许出现在 infrastructure 侧 PO，领域实体保持纯 JavaBean。
 * 列集与剥离前域实体逐字一致：仅 @TableName + @TableId(ASSIGN_ID)，无 fill/@TableLogic/@Version，
 * 逻辑删与乐观锁由仓储实现显式处理。
 */
@Data
@Accessors(chain = true)
@TableName("hr_talent")
public class HrTalentPO {

    /** 主键（雪花 ID，应用层生成，序列化为字符串避免前端精度丢失） */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 人才姓名 */
    private String name;

    /** 来源：internal 内部员工 / candidate 外部候选人 */
    private String source;

    /** 内部员工 sys_user.user_id（外部候选人为空） */
    private Long userId;

    /** 标签数组 JSON 文本，整块读写 */
    private String tags;

    /** 绩效评级（如 A/B/C，可空） */
    private String performance;

    /** 潜力评级（如 高/中/低，可空） */
    private String potential;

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
