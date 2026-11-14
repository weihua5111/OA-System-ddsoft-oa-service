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
     * <p>20261022-chenweihua：实表 sys_user_extension 已被重做为人事档案结构
     * （id/birth_date/nation/political/marital_status/blood_type/height/weight/
     * id_card/native_place/id_card_address/live_address/emergency_contact/emergency_phone/
     * id_card_front/id_card_back…），原 SQL 里的 extension_id、address、home_address、birthday、
     * religion、qq_id、wechat_id、entry_date、regular_date、work_years、employee_status、
     * leave_date、leave_reason、contract_*、signature_url、photo_url 等列已不存在，
     * 原写法一执行就报「列不存在」。
     * <p>改为只写实表真实列；被摘掉的旧字段在 PO 侧是 {@code exist = false}，不再落库。
     * <p>原 ON CONFLICT (user_id) 依赖 user_id 上的唯一索引，而实表只有普通索引
     * idx_sys_user_extension_user_id，PG 会直接报「no unique or exclusion constraint
     * matching the ON CONFLICT specification」。改用 CTE 写法实现「有则更新、无则插入」，
     * 不依赖唯一索引，也不需要为此改表结构。
     */
    @Update("""
        WITH upd AS (
            UPDATE sys_user_extension SET
                birth_date = #{birthday},
                nation = #{nation},
                nationality = #{nationality},
                english_name = #{englishName},
                political = #{political},
                marital_status = #{maritalStatus},
                blood_type = #{bloodType},
                id_card = #{idCard},
                id_type = #{idType},
                id_expiry = #{idExpiry},
                native_place = #{nativePlace},
                id_card_address = #{homeAddress},
                live_address = #{address},
                hukou_type = #{hukouType},
                hukou_address = #{hukouAddress},
                first_work_date = #{firstWorkDate},
                social_security_no = #{socialSecurityNo},
                housing_fund_no = #{housingFundNo},
                qq = #{qq},
                family_address = #{familyAddress},
                height = #{height},
                weight = #{weight},
                emergency_contact = #{emergencyContact},
                emergency_phone = #{emergencyPhone},
                update_by = #{updateBy},
                update_time = #{updateTime},
                remark = #{remark}
            WHERE user_id = #{userId} AND del_flag = '0'
            RETURNING 1
        )
        INSERT INTO sys_user_extension (
            user_id, birth_date, nation, nationality, english_name, political, marital_status, blood_type,
            id_card, id_type, id_expiry, native_place, id_card_address, live_address,
            hukou_type, hukou_address, first_work_date, social_security_no, housing_fund_no,
            qq, family_address,
            height, weight,
            emergency_contact, emergency_phone,
            del_flag, create_by, create_time, update_by, update_time, remark
        )
        SELECT
            #{userId}, #{birthday}, #{nation}, #{nationality}, #{englishName}, #{political},
            #{maritalStatus}, #{bloodType},
            #{idCard}, #{idType}, #{idExpiry}, #{nativePlace}, #{homeAddress}, #{address},
            #{hukouType}, #{hukouAddress}, #{firstWorkDate}, #{socialSecurityNo}, #{housingFundNo},
            #{qq}, #{familyAddress},
            #{height}, #{weight},
            #{emergencyContact}, #{emergencyPhone},
            '0', #{createBy}, #{createTime}, #{updateBy}, #{updateTime}, #{remark}
        WHERE NOT EXISTS (SELECT 1 FROM upd)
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
     * <p>20261022-chenweihua：实表主键列名是 id（没有 extension_id），原 WHERE 用 extension_id
     * 会直接报「列不存在」。
     */
    @Select("SELECT * FROM sys_user_extension WHERE id = #{extensionId} AND del_flag = '0' LIMIT 1")
    SysUserExtension selectByExtensionId(@Param("extensionId") Long extensionId);

    /**
     * 逻辑删除扩展信息
     * <p>20261022-chenweihua：同上，主键列名是 id。
     */
    @Update("UPDATE sys_user_extension SET del_flag = '1' WHERE id = #{extensionId}")
    int deleteByExtensionId(@Param("extensionId") Long extensionId);

    /**
     * 根据员工状态查询用户扩展信息（使用 XML 定义）
     * 注意：XML 中参数名为 status
     */
    List<SysUserExtension> selectByEmployeeStatus(@Param("status") String status);
}
