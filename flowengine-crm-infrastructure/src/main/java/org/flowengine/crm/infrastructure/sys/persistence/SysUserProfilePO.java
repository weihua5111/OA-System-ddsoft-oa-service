package org.flowengine.crm.infrastructure.sys.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 员工档案（对应宿主 {@code sys_user} 表）的只读映射。
 *
 * <p>20261031-chenweihua（BP-05a-2）：提成规则的「时间档」要按入职年限算，
 * 入职日期只存在于员工档案里，CRM 的业务表（订单 / 回款 / 客户）上都没有。
 *
 * <p><b>为什么在 CRM 域里建这个映射</b>：宿主 {@code flowengine-system} 模块
 * 不被 CRM 模块依赖（CRM 的 pom 里只有 domain / common-core / common-mybatis），
 * 提成端点又必须拿到入职日期，所以在这层建一个只读兼容映射。
 * 域层与应用层看不到这个类 —— 它们只认领域对象
 * {@code CrmEmployeeProfileStat}。
 *
 * <p><b>为什么不用 {@code @Select}</b>：CRM 域的硬约束是零裸 SQL。
 * 宿主 workflow 模块的同类兼容层用的是 {@code @Select}，CRM 不能跟那条路走，
 * 所以这里用 {@code BaseMapper} + 条件构造器。
 */
@Data
@TableName("sys_user")
public class SysUserProfilePO {

    @TableId(value = "user_id", type = IdType.INPUT)
    private Long userId;

    /** 昵称（显示用） */
    private String nickName;

    /** 所属部门 id */
    private Long deptId;

    /** 入职日期 */
    private LocalDate entryDate;

    /** 账号创建时间 */
    private LocalDateTime createTime;

    /** 逻辑删除标记：0 有效 / 1 已删除 */
    private String delFlag;
}
