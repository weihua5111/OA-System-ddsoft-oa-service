package org.flowengine.crm.infrastructure.attendance.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/**
 * 打卡记录（对应宿主 {@code attendance_checkin_record} 表）的只读映射。
 *
 * <p>20261031-chenweihua（BP-05 收尾）：综合数据统计的「考勤数」原先恒为 null，
 * 理由是「CRM 域里没有考勤数据源」。BP-05b 落地后事实源已经确定 ——
 * 考勤数据在宿主 {@code flowengine-attendance} 模块的表里，
 * CRM 域不重复建表（造第二份同义表就是造第二个事实源），
 * 所以这里建一个只读兼容映射，让统计口径能读到打卡记录。
 *
 * <p><b>为什么在 CRM 域里建这个映射</b>：与 {@code SysUserProfilePO} 同理 ——
 * 宿主 attendance 模块不被 CRM 模块依赖，而统计口径必须拿到考勤条数。
 * 域层与应用层看不到这个类。
 *
 * <p><b>为什么不用 {@code @Select}</b>：CRM 域的硬约束是零裸 SQL，
 * 所以用 {@code BaseMapper} + 条件构造器。
 *
 * <p><b>字段只留统计需要的几列</b>：映射的字段越少，MyBatis-Plus 生成的列清单越短，
 * 而这个域的 SQL 会被租户拦截器用 jsqlparser 解析 —— 列名撞保留字就会整条 SQL 解析失败。
 * 本表没有 {@code absent} 这类保留字列（{@code attendance_daily_summary} 有，见那张表的查询）。
 */
@Data
@TableName("attendance_checkin_record")
public class AttendanceCheckinProfilePO {

    @TableId(value = "id", type = IdType.INPUT)
    private Long id;

    /** 打卡人 */
    private Long userId;

    /** 打卡日期 yyyy-MM-dd */
    private String checkInDate;

    /** 打卡时间 HH:mm:ss */
    private String checkInTime;

    /** 打卡类型：1 上班 / 2 下班 */
    private String checkInType;

    /** 打卡状态：正常 / 迟到 / 早退 */
    private String status;

    /** 逻辑删除标记：0 有效 / 1 已删除 */
    private String delFlag;
}
