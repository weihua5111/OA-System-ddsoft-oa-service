package org.flowengine.system.domain.vo;

import cn.idev.excel.annotation.ExcelIgnoreUnannotated;
import cn.idev.excel.annotation.ExcelProperty;
import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;
import org.flowengine.common.excel.annotation.ExcelDictFormat;
import org.flowengine.common.excel.convert.ExcelDictConvert;
import org.flowengine.system.domain.SysDept;

import java.io.Serial;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/**
 * 部门视图对象 sys_dept
 *
 * @author Michelle.Chung
 */
@Data
@ExcelIgnoreUnannotated
@AutoMapper(target = SysDept.class)
public class SysDeptVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 部门id
     */
    @ExcelProperty(value = "部门id")
    private Long deptId;

    /**
     * 父部门id
     */
    private Long parentId;

    /**
     * 父部门名称
     */
    private String parentName;

    /**
     * 祖级列表
     */
    private String ancestors;

    /**
     * 机构编码（6-8 位数字）
     */
    @ExcelProperty(value = "机构编码")
    private String deptCode;

    /**
     * 部门级别（1-10）
     */
    @ExcelProperty(value = "部门级别")
    private Integer deptLevel;

    /**
     * 部门名称
     */
    @ExcelProperty(value = "部门名称")
    private String deptName;

    /**
     * 部门类别编码
     */
    @ExcelProperty(value = "部门类别编码")
    private String deptCategory;

    /**
     * 显示顺序
     */
    private Integer orderNum;

    /**
     * 负责人ID
     */
    private Long leader;

    /**
     * 负责人
     */
    @ExcelProperty(value = "负责人")
    private String leaderName;

    /**
     * 部门副负责人（用户ID JSON 数组，如 [1,2,3]）
     */
    private String deputyLeader;

    /**
     * 部门文员（用户ID JSON 数组，如 [1,2,3]）
     */
    private String clerk;

    /**
     * 联系电话
     */
    @ExcelProperty(value = "联系电话")
    private String phone;

    /**
     * 邮箱
     */
    @ExcelProperty(value = "邮箱")
    private String email;

    /**
     * 地址
     */
    @ExcelProperty(value = "地址")
    private String address;

    /**
     * 部门状态（0正常 1停用）
     */
    @ExcelProperty(value = "部门状态", converter = ExcelDictConvert.class)
    @ExcelDictFormat(dictType = "sys_normal_disable")
    private String status;

    /**
     * 是否启用（0启用 1停用）
     */
    @ExcelProperty(value = "是否启用", converter = ExcelDictConvert.class)
    @ExcelDictFormat(dictType = "sys_normal_disable")
    private String isEnable;

    /**
     * 是否审批（0否 1是）
     */
    @ExcelProperty(value = "是否审批", converter = ExcelDictConvert.class)
    @ExcelDictFormat(dictType = "sys_normal_disable")
    private String isApprove;

    /**
     * 审批人员枚举（逗号分隔：LEADER/DEPUTY_LEADER/CLERK）
     */
    private String approvers;

    /**
     * 创建时间
     */
    @ExcelProperty(value = "创建时间")
    private Date createTime;

    /**
     * 子部门
     * 20261118：类型由 List&lt;SysDept&gt; 改为 List&lt;SysDeptVo&gt;，与 /system/dept/tree 自洽。
     */
    private List<SysDeptVo> children = new ArrayList<>();

}
