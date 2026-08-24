package org.flowengine.bi.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.flowengine.bi.domain.entity.BiExportTask;

import java.util.List;

/**
 * BI导出任务Mapper接口
 * <p>
 * ⚠️ 约束：所有方法必须显式指定列名，禁止 SELECT *
 * <p>
 * 列白名单说明（bi_export_task表）：
 * <ul>
 *   <li>查询可用列：id, task_name, report_id, export_type, params, file_path,
 *       file_name, file_size, status, error_msg, download_count,
 *       user_id, user_name, expire_time, create_by, create_time,
 *       update_by, update_time, del_flag, remark</li>
 *   <li>BI 层仅使用：id, task_name, report_id, export_type,
 *       file_path, file_name, file_size, status,
 *       user_id, user_name, expire_time, create_time, del_flag</li>
 *   <li>BI 层不使用：params（JSON过长无统计价值）、remark（备注字段无统计价值）</li>
 * </ul>
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface BiExportTaskMapper extends BaseMapper<BiExportTask> {

    /**
     * BI 导出任务列表查询（显式列白名单）
     * ⚠️ 必须显式指定列名，禁止 SELECT *
     * <p>
     * 显式返回列（18列）：
     * id, task_name, report_id, export_type, file_path, file_name, file_size,
     * status, error_msg, download_count, user_id, user_name, expire_time,
     * create_by, create_time, update_by, update_time, del_flag
     * <p>
     * 已排除列：params（JSON过长）、remark（无统计价值）
     *
     * @return 导出任务列表
     */
    @Select("""
        SELECT
            id,
            task_name,
            report_id,
            export_type,
            file_path,
            file_name,
            file_size,
            status,
            error_msg,
            download_count,
            user_id,
            user_name,
            expire_time,
            create_by,
            create_time,
            update_by,
            update_time,
            del_flag
        FROM bi_export_task
        WHERE del_flag = '0'
        ORDER BY create_time DESC
        """)
    List<BiExportTask> selectBiExportTaskList();

    /**
     * BI 导出任务分页查询（显式列白名单）
     * ⚠️ 必须显式指定列名，禁止 SELECT *
     * <p>
     * 显式返回列（18列）：与 selectBiExportTaskList 相同
     *
     * @param page 分页参数
     * @return 分页导出任务列表
     */
    @Select("""
        SELECT
            id,
            task_name,
            report_id,
            export_type,
            file_path,
            file_name,
            file_size,
            status,
            error_msg,
            download_count,
            user_id,
            user_name,
            expire_time,
            create_by,
            create_time,
            update_by,
            update_time,
            del_flag
        FROM bi_export_task
        WHERE del_flag = '0'
        ORDER BY create_time DESC
        """)
    IPage<BiExportTask> selectBiExportTaskPage(Page<BiExportTask> page);

    /**
     * 根据用户ID查询导出任务分页列表
     * ⚠️ 必须显式指定列名，禁止 SELECT *
     *
     * @param page 分页参数
     * @param userId 用户ID
     * @param pageNo 页码
     * @param pageSize 每页大小
     * @return 分页导出任务列表
     */
    @Select("""
        SELECT
            id,
            task_name,
            report_id,
            export_type,
            file_path,
            file_name,
            file_size,
            status,
            error_msg,
            download_count,
            user_id,
            user_name,
            expire_time,
            create_by,
            create_time,
            update_by,
            update_time,
            del_flag
        FROM bi_export_task
        WHERE del_flag = '0'
          AND user_id = #{userId}
        ORDER BY create_time DESC
        LIMIT #{pageSize}
        OFFSET (#{pageNo} - 1) * #{pageSize}
        """)
    List<BiExportTask> selectByUserId(@Param("userId") Long userId,
                                       @Param("pageNo") Integer pageNo,
                                       @Param("pageSize") Integer pageSize);
}
