package org.flowengine.avue.domain.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * Avue 表格的数据来源绑定
 * <p>
 * 为什么单独一张表而不是塞进 avue_config.option_json：
 * option_json 是人工微调产物，"从来源同步字段"会重写它，绑定关系若混在其中必然被覆盖；
 * 且数据库侧无法按绑定关系索引校验。分离后 option 只管"长什么样"，本表只管"数据从哪来"。
 */
@Data
@Accessors(chain = true)
@TableName("fe_avue_binding")
public class FeAvueBinding implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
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

    /** 已绑定数据来源：bindType 非空白且非 none（数据执行器入口守卫的判定单点） */
    public boolean isBound() {
        return bindType != null && !bindType.isBlank() && !"none".equals(bindType);
    }

    /** crud=直接增删改查；freeflow/process 有流程语义，导入等直存通道只认 crud */
    public boolean isCrudBehavior() {
        return "crud".equals(addBehavior);
    }
}
