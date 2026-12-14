package org.flowengine.infrastructure.superform.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import java.util.List;
import lombok.Data;
import lombok.experimental.Accessors;
import org.flowengine.superform.domain.model.entity.SuperFormInstanceRecord;

/** super_form_instance 持久化对象（M4 super-form 批：表映射注解只允许出现在基础设施侧，字段集与纯化前实体逐字一致）。 */
@Data
@Accessors(chain = true)
@TableName("super_form_instance")
public class SuperFormInstancePO {

    /** 主键ID（雪花ID） */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 所属超级表单配置ID（super_form_config.id） */
    private Long configId;

    /** 主表表单数据在 fe_frm_* 物理表中的业务键 */
    private String bizKey;

    /** 实例标题快照 */
    private String title;

    /** 状态（0正常 1停用） */
    private String status;

    /** 负责人（用户 ID） */
    private String ownerId;

    /** 协作人（用户 ID 逗号分隔） */
    private String collaboratorIds;

    /** 创建者 */
    private String createBy;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新者 */
    private String updateBy;

    /** 更新时间 */
    private LocalDateTime updateTime;

    /** 逻辑删除标志（0存在 1删除），仓储层显式条件处理，不用 @TableLogic */
    private String delFlag;

    /** 聚合的 tab 业务记录（不落库），瞬态列 exist=false 逐字承接自纯化前实体 */
    @TableField(exist = false)
    private List<SuperFormInstanceRecord> records;
}
