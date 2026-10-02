package org.flowengine.configuration.infrastructure.configuration.mapper;

import java.util.List;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 个人设置-系统配置 KV 访问 Mapper（configuration 侧）
 * 直访 sys_personal_config 表，与 admin 侧 PersonalConfigService 共用同一张表。
 * B 组 /config/* 业务配置（waga/contract/record/memberChannl/address/appIndex/loginUrl/appUrlSetting）真实落库，
 * 保存失败返回受影响行数，杜绝"假成功"。
 *
 * @author ChenWeihua
 */
@Mapper
public interface PersonalConfigKVMapper {

    /**
     * 按配置键读取配置值
     */
    @Select("SELECT config_value FROM sys_personal_config WHERE config_key = #{configKey} AND del_flag = '0' LIMIT 1")
    String selectValue(@Param("configKey") String configKey);

    /**
     * 20261002-整改：批量读取配置值（findConfig 单请求 6 次 KV 查询压缩为 1 次 IN 查询）
     * 返回 key -> value 映射；命中行只有 config_key/config_value 两列即够
     */
    @Select({"<script>",
            "SELECT config_key AS \"configKey\", config_value AS \"configValue\" FROM sys_personal_config",
            "WHERE del_flag = '0' AND config_key IN",
            "<foreach collection='keys' item='k' open='(' separator=',' close=')'>#{k}</foreach>",
            "</script>"})
    List<java.util.Map<String, String>> selectBatch(@Param("keys") List<String> keys);

    /**
     * 20261002-整改：原子 upsert（PG 部分唯一索引 uk_sys_personal_config_key 兜底并发双插）
     * 存在则更新、不存在则插入，单条语句完成，消除先 update 后 insert 的竞态窗口
     */
    @Insert("INSERT INTO sys_personal_config (id, config_key, config_value, description, create_by, create_time, update_by, update_time, del_flag) "
            + "VALUES (#{id}, #{configKey}, #{configValue}, #{description}, #{operator}, now(), #{operator}, now(), '0') "
            + "ON CONFLICT (config_key) WHERE del_flag = '0' DO UPDATE SET "
            + "config_value = EXCLUDED.config_value, description = EXCLUDED.description, "
            + "update_by = #{operator}, update_time = now()")
    int upsert(@Param("id") Long id,
               @Param("configKey") String configKey,
               @Param("configValue") String configValue,
               @Param("description") String description,
               @Param("operator") String operator);
}