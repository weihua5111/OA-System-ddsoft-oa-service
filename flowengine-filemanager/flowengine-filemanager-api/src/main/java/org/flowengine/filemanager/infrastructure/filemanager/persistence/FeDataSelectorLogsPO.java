package org.flowengine.filemanager.infrastructure.filemanager.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 20260603-数据选择器日志表
 * 对应j系统 hao_file_data_selector_logs
 */
@Data
@TableName("fe_data_selector_logs")
public class FeDataSelectorLogsPO implements Serializable {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * 查询人员ID
     */
    private String queryUserId;

    /**
     * 查询人员名称
     */
    private String queryUserName;

    /**
     * 查询时间
     */
    private LocalDateTime queryTime;

    /**
     * 查询的关键字
     */
    private String queryKeyword;

    /**
     * 查询结果
     */
    private String queryResult;

    /**
     * 表格数据选择器ID
     */
    private Long orderId;

    /**
     * 数据选择器名称
     */
    private String selectorName;

    /**
     * 备注
     */
    private String remark;

    private String createBy;

    private LocalDateTime createTime;

    private String updateBy;

    private LocalDateTime updateTime;

    @TableLogic
    private String delFlag;

    private String tenantCode;
}
