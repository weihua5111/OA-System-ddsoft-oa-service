package org.flowengine.form.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.form.infrastructure.persistence.po.FrmTableSyncStatusPO;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 20261013-chenweihua: 物理表同步状态 Mapper
 *
 * <p>全部用注解写 SQL，零 XML —— 本表结构简单（无 JSONB、无特殊类型），
 * MyBatis-Plus 的 BaseMapper + 少量 {@code @Select/@Update} 已够用。</p>
 *
 * <p>⚠️ 写 SQL 时<b>不用</b>字符串拼接标识符：本表只按 form_key/form_version
 * 定位，参数走 {@code #{}} 预编译，没有注入面。</p>
 *
 * @author chenweihua
 */
@Mapper
@Repository
public interface FrmTableSyncStatusMapper extends BaseMapper<FrmTableSyncStatusPO> {

    /**
     * 按 (form_key, form_version) 插入或更新状态
     *
     * <p>用 {@code INSERT ... ON CONFLICT DO UPDATE} 而非「先查后写」：
     * 异步建表 + 前端轮询可能并发，先查后写有 TOCTOU 竞争窗口。</p>
     *
     * @return 影响行数
     */
    @org.apache.ibatis.annotations.Insert("""
            INSERT INTO fe_frm_table_sync_status
                (id, form_key, form_version, table_name, status, error_message,
                 total_fields, added_fields, retired_fields, total_columns, record_count,
                 retry_count, created_by, created_time, updated_time, tenant_id)
            VALUES
                (#{id}, #{formKey}, #{formVersion}, #{tableName,jdbcType=VARCHAR}, #{status},
                 #{errorMessage,jdbcType=VARCHAR},
                 #{totalFields,jdbcType=INTEGER}, #{addedFields,jdbcType=INTEGER},
                 #{retiredFields,jdbcType=INTEGER}, #{totalColumns,jdbcType=INTEGER},
                 #{recordCount,jdbcType=BIGINT},
                 COALESCE(#{retryCount}, 0), #{createdBy,jdbcType=VARCHAR},
                 CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, '000000')
            ON CONFLICT (form_key, form_version) DO UPDATE SET
                table_name     = EXCLUDED.table_name,
                status         = EXCLUDED.status,
                error_message  = EXCLUDED.error_message,
                total_fields   = EXCLUDED.total_fields,
                added_fields   = EXCLUDED.added_fields,
                retired_fields = EXCLUDED.retired_fields,
                total_columns  = EXCLUDED.total_columns,
                record_count   = EXCLUDED.record_count,
                retry_count    = COALESCE(EXCLUDED.retry_count, 0),
                updated_time   = CURRENT_TIMESTAMP
            """)
    int upsert(FrmTableSyncStatusPO po);

    /**
     * 更新状态（保留统计字段）
     *
     * <p>用于 PENDING→SYNCING→SUCCESS/FAILED 的状态跃迁。
     * 统计字段不在这里更新 —— 只有 SUCCESS 时才知道最终值。</p>
     */
    @org.apache.ibatis.annotations.Update("""
            UPDATE fe_frm_table_sync_status
               SET status        = #{status},
                   table_name    = COALESCE(#{tableName,jdbcType=VARCHAR}, table_name),
                   error_message = #{errorMessage,jdbcType=VARCHAR},
                   updated_time  = CURRENT_TIMESTAMP,
                   retry_count   = COALESCE(retry_count, 0) + CASE WHEN #{status} = 'FAILED' THEN 1 ELSE 0 END
             WHERE form_key = #{formKey}
               AND form_version = #{formVersion}
            """)
    int updateStatus(@Param("formKey") String formKey,
                     @Param("formVersion") Integer formVersion,
                     @Param("status") String status,
                     @Param("tableName") String tableName,
                     @Param("errorMessage") String errorMessage);

    /**
     * 更新成功态的统计信息
     */
    @org.apache.ibatis.annotations.Update("""
            UPDATE fe_frm_table_sync_status
               SET status        = 'SUCCESS',
                   table_name    = #{tableName},
                   error_message = NULL,
                   total_fields  = #{totalFields,jdbcType=INTEGER},
                   added_fields  = #{addedFields,jdbcType=INTEGER},
                   retired_fields= #{retiredFields,jdbcType=INTEGER},
                   total_columns = #{totalColumns,jdbcType=INTEGER},
                   record_count  = #{recordCount,jdbcType=BIGINT},
                   updated_time  = CURRENT_TIMESTAMP
             WHERE form_key = #{formKey}
               AND form_version = #{formVersion}
            """)
    int markSuccess(@Param("formKey") String formKey,
                    @Param("formVersion") Integer formVersion,
                    @Param("tableName") String tableName,
                    @Param("totalFields") Integer totalFields,
                    @Param("addedFields") Integer addedFields,
                    @Param("retiredFields") Integer retiredFields,
                    @Param("totalColumns") Integer totalColumns,
                    @Param("recordCount") Long recordCount);

    /**
     * 按 (form_key, form_version) 查询单条
     */
    @org.apache.ibatis.annotations.Select("""
            SELECT id, form_key, form_version, table_name, status, error_message,
                   total_fields, added_fields, retired_fields, total_columns, record_count,
                   retry_count, created_by, created_time, updated_time
              FROM fe_frm_table_sync_status
             WHERE form_key = #{formKey}
               AND form_version = #{formVersion}
            """)
    FrmTableSyncStatusPO selectByKeyAndVersion(@Param("formKey") String formKey,
                                               @Param("formVersion") Integer formVersion);

    /**
     * 批量查询（前端表单列表页用）
     *
     * <p>⚠️ 用 {@code IN (...)} 但<b>不</b>动态拼 SQL 字符串 ——
     * MyBatis 的 {@code <foreach>} 会对每个元素做预编译占位，无注入面。</p>
     *
     * @param formKeys 表单 key 列表；为空则由 service 层直接返回空列表，不调本方法
     */
    @org.apache.ibatis.annotations.Select("""
            <script>
            SELECT id, form_key, form_version, table_name, status, error_message,
                   total_fields, added_fields, retired_fields, total_columns, record_count,
                   retry_count, created_by, created_time, updated_time
              FROM fe_frm_table_sync_status
             WHERE form_version = #{formVersion}
               AND form_key IN
               <foreach item="k" collection="formKeys" open="(" separator="," close=")">
                   #{k}
               </foreach>
            </script>
            """)
    List<FrmTableSyncStatusPO> selectBatch(@Param("formKeys") List<String> formKeys,
                                            @Param("formVersion") Integer formVersion);
}
