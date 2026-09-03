package org.flowengine.system.domain.vo;

import cn.idev.excel.annotation.ExcelProperty;
import org.flowengine.common.excel.annotation.ExcelDictFormat;
import org.flowengine.common.excel.convert.ExcelDictConvert;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serial;
import java.io.Serializable;

/**
 * 用户对象导入VO
 *
 * @author 陈伟华
 */

@Data
@NoArgsConstructor
// @Accessors(chain = true) // 导入不允许使用 会找不到set方法
public class SysUserImportVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 用户ID
     */
    @ExcelProperty(value = "用户序号")
    private Long userId;

    /**
     * 部门ID
     */
    @ExcelProperty(value = "部门编号")
    private Long deptId;

    /**
     * 用户账号
     */
    @ExcelProperty(value = "用户账号")
    private String userName;

    /**
     * 用户昵称
     */
    @ExcelProperty(value = "用户昵称")
    private String nickName;

    /**
     * 用户邮箱
     */
    @ExcelProperty(value = "用户邮箱")
    private String email;

    /**
     * 手机号码
     */
    @ExcelProperty(value = "手机号码")
    private String phonenumber;

    /**
     * 用户性别
     */
    @ExcelProperty(value = "用户性别", converter = ExcelDictConvert.class)
    @ExcelDictFormat(dictType = "sys_user_sex")
    private String sex;

    /**
     * 账号状态（0正常 1停用）
     */
    @ExcelProperty(value = "账号状态", converter = ExcelDictConvert.class)
    @ExcelDictFormat(dictType = "sys_normal_disable")
    private String status;

    // ========== 新增导入字段 ==========

    /**
     * 工号
     */
    @ExcelProperty(value = "工号")
    private String employeeNo;

    /**
     * 用户级别（1-10级）
     */
    @ExcelProperty(value = "用户级别")
    private Integer userLevel;

    /**
     * 学历
     */
    @ExcelProperty(value = "学历")
    private String education;

    /**
     * 地址
     */
    @ExcelProperty(value = "地址")
    private String address;

    /**
     * 身份证号
     */
    @ExcelProperty(value = "身份证")
    private String idCard;

    /**
     * 微信
     */
    @ExcelProperty(value = "微信")
    private String wechat;

    /**
     * 入职日期
     */
    @ExcelProperty(value = "入职日期")
    private String entryDate;

    /**
     * 转正日期
     */
    @ExcelProperty(value = "转正日期")
    private String formalDate;

    /**
     * 用户类型
     */
    @ExcelProperty(value = "用户类型")
    private String extUserType;

}
