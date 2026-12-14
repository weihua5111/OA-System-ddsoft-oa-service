package org.flowengine.infrastructure.avue.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.experimental.Accessors;

/** fe_avue_binding 持久化对象（M4 avue 批：表映射注解只允许出现在基础设施侧，字段集与纯化前实体逐字一致）。 */
@Data
@Accessors(chain = true)
@TableName("fe_avue_binding")
public class FeAvueBindingPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** avue_config.id（字符串存，与配置表雪花 ID 对齐，避免精度问题） */
    private String configId;

    /** none=未绑定 form=常规表单 flow_step=流程步骤表单 */
    private String bindType;

    private String formId;

    /** 物理表键，形如 fd_1 */
    private String formKey;

    private Integer formVersion;

    /** 流程定义 ID（行为 C 与字段来源 2 用它定位步骤） */
    private String flowId;

    private String stepKey;

    /** crud=直接增删改查 freeflow=自由流 process=发起流程 */
    private String addBehavior;

    /** 行为 C 发起的流程 procKey */
    private String procKey;

    /** JSON 数组：需要联查展示的流程实例列 */
    private String instanceColumns;

    /** self=仅本人 dept=本部门 all=全部 */
    private String rowScope;

    private String createBy;

    private LocalDateTime createTime;

    private String updateBy;

    private LocalDateTime updateTime;

    private String delFlag;
}
