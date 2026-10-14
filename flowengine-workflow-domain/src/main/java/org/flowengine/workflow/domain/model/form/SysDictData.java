package org.flowengine.workflow.domain.model.form;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 系统字典数据领域模型 - 对应 sys_dict_data 表
 * <p>
 * 字段与 {@code SysDictDataPO} 逐字同名同序（含 dictCode / dictType / dictLabel 等既有拼写）。
 * <p>
 * 本模型服务于"表单数据源引用系统字典"这一条链路：步骤表单数据源 sourceType = 3 时
 * 需要按 dictType 取候选项。
 *
 * @author chenweihua
 * @since JDK 25
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SysDictData {

    /** 字典编码 */
    private Long dictCode;

    /** 字典类型 */
    private String dictType;

    /** 字典标签 */
    private String dictLabel;

    /** 字典键值 */
    private String dictValue;

    /** 字典排序 */
    private Integer dictSort;

    /** 样式属性 */
    private String cssClass;

    /** 表格回显样式 */
    private String listClass;

    /** 是否默认: Y-是, N-否 */
    private String isDefault;

    /** 状态: 0-正常, 1-停用 */
    private String status;

    /** 创建者 */
    private String createBy;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新者 */
    private String updateBy;

    /** 更新时间 */
    private LocalDateTime updateTime;

    /** 备注 */
    private String remark;
}
