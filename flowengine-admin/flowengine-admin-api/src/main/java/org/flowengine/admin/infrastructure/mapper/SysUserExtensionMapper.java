package org.flowengine.admin.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.flowengine.admin.domain.entity.SysUserExtension;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 用户扩展信息Mapper接口
 * 高性能设计特点：
 * 1. 单表操作，无关联查询
 * 2. 逻辑删除，避免物理删除
 * 3. 支持批量操作
 * 
 * 注意：XML 中定义了 selectByUserId 和 selectByEmployeeStatus，其他方法使用注解
 */
@Mapper
public interface SysUserExtensionMapper extends BaseMapper<SysUserExtension> {

    /**
     * 根据用户ID查询扩展信息（使用 XML 定义）
     */
    SysUserExtension selectByUserId(@Param("userId") Long userId);

    /**
     * 检查用户是否有扩展信息
     */
    @Select("SELECT COUNT(1) FROM sys_user_extension WHERE user_id = #{userId} AND del_flag = '0'")
    int countByUserId(@Param("userId") Long userId);

    /**
     * 根据用户ID更新扩展信息（存在则更新，不存在则插入）
     */
    @Update("""
        INSERT INTO sys_user_extension (
            extension_id, user_id, id_card, native_place, address, home_address,
            birthday, nation, political, marital_status, blood_type, religion,
            height, weight, qq_id, wechat_id, emergency_contact, emergency_phone,
            entry_date, regular_date, work_years, employee_status, leave_date, leave_reason,
            contract_type, contract_start_date, contract_end_date, contract_period,
            signature_url, photo_url, id_card_front_url, id_card_back_url,
            del_flag, create_by, create_time, update_by, update_time, remark
        ) VALUES (
            #{extensionId}, #{userId}, #{idCard}, #{nativePlace}, #{address}, #{homeAddress},
            #{birthday}, #{nation}, #{political}, #{maritalStatus}, #{bloodType}, #{religion},
            #{height}, #{weight}, #{qqId}, #{wechatId}, #{emergencyContact}, #{emergencyPhone},
            #{entryDate}, #{regularDate}, #{workYears}, #{employeeStatus}, #{leaveDate}, #{leaveReason},
            #{contractType}, #{contractStartDate}, #{contractEndDate}, #{contractPeriod},
            #{signatureUrl}, #{photoUrl}, #{idCardFrontUrl}, #{idCardBackUrl},
            '0', #{createBy}, #{createTime}, #{updateBy}, #{updateTime}, #{remark}
        )
        ON CONFLICT (user_id) DO UPDATE SET
            id_card = EXCLUDED.id_card,
            native_place = EXCLUDED.native_place,
            address = EXCLUDED.address,
            home_address = EXCLUDED.home_address,
            birthday = EXCLUDED.birthday,
            nation = EXCLUDED.nation,
            political = EXCLUDED.political,
            marital_status = EXCLUDED.marital_status,
            blood_type = EXCLUDED.blood_type,
            religion = EXCLUDED.religion,
            height = EXCLUDED.height,
            weight = EXCLUDED.weight,
            qq_id = EXCLUDED.qq_id,
            wechat_id = EXCLUDED.wechat_id,
            emergency_contact = EXCLUDED.emergency_contact,
            emergency_phone = EXCLUDED.emergency_phone,
            entry_date = EXCLUDED.entry_date,
            regular_date = EXCLUDED.regular_date,
            work_years = EXCLUDED.work_years,
            employee_status = EXCLUDED.employee_status,
            leave_date = EXCLUDED.leave_date,
            leave_reason = EXCLUDED.leave_reason,
            contract_type = EXCLUDED.contract_type,
            contract_start_date = EXCLUDED.contract_start_date,
            contract_end_date = EXCLUDED.contract_end_date,
            contract_period = EXCLUDED.contract_period,
            signature_url = EXCLUDED.signature_url,
            photo_url = EXCLUDED.photo_url,
            id_card_front_url = EXCLUDED.id_card_front_url,
            id_card_back_url = EXCLUDED.id_card_back_url,
            update_by = EXCLUDED.update_by,
            update_time = EXCLUDED.update_time,
            remark = EXCLUDED.remark
        """)
    int upsert(SysUserExtension extension);

    /**
     * 根据用户ID删除扩展信息（逻辑删除）
     */
    @Update("UPDATE sys_user_extension SET del_flag = '1' WHERE user_id = #{userId}")
    int deleteByUserId(@Param("userId") Long userId);

    /**
     * 根据用户ID批量删除扩展信息（逻辑删除）
     */
    @Update("<script>" +
            "UPDATE sys_user_extension SET del_flag = '1' WHERE user_id IN " +
            "<foreach item='item' index='index' collection='userIds' open='(' separator=',' close=')'>" +
            "#{item}" +
            "</foreach>" +
            "</script>")
    int deleteByUserIds(@Param("userIds") List<Long> userIds);

    /**
     * 根据扩展ID查询
     */
    @Select("SELECT * FROM sys_user_extension WHERE extension_id = #{extensionId} AND del_flag = '0' LIMIT 1")
    SysUserExtension selectByExtensionId(@Param("extensionId") Long extensionId);

    /**
     * 逻辑删除扩展信息
     */
    @Update("UPDATE sys_user_extension SET del_flag = '1' WHERE extension_id = #{extensionId}")
    int deleteByExtensionId(@Param("extensionId") Long extensionId);

    /**
     * 根据员工状态查询用户扩展信息（使用 XML 定义）
     * 注意：XML 中参数名为 status
     */
    List<SysUserExtension> selectByEmployeeStatus(@Param("status") String status);
}
