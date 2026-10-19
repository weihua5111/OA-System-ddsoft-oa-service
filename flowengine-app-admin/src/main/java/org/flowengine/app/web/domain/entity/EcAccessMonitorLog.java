package org.flowengine.app.web.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.flowengine.common.mybatis.core.domain.BaseEntity;

import java.io.Serial;
import java.time.LocalDateTime;

/**
 * 访问监控日志实体
 * <p>合并渲染进程（source=renderer）与主进程（source=main）两类上报，
 * keywords 在库中以 JSON 数组字符串存储。</p>
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("ec_access_monitor_log")
public class EcAccessMonitorLog extends BaseEntity {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键，数据库序列自增 */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    // ec_ 表按手册 DDL 建表：无 create_dept 列、create_by 为 varchar，
    // BaseEntity 的 Long 型审计字段与之不符，参照 NewtabPageSettings 先例屏蔽
    @TableField(exist = false)
    private Long createDept;

    @TableField(exist = false)
    private Long createBy;

    @TableField(exist = false)
    private Long updateBy;

    /** 所属用户 */
    private Long userId;

    /** 命中的配置 ID（可为空） */
    private Long configId;

    /** 来源：renderer-渲染进程 main-主进程 */
    private String source;

    /** 被访问/被拦截的地址 */
    private String url;

    /** 站点名称（渲染进程上报） */
    private String websiteName;

    /** 访问者（渲染进程上报） */
    private String visitor;

    /** 访问时间，分页主排序键 */
    private LocalDateTime visitTime;

    /** 命中关键词，JSON 数组字符串 */
    private String keywords;

    /** 威胁类型：malware/phishing/suspicious/blocked */
    private String threatType;

    /** 拦截原因 */
    private String reason;

    /** 用户动作：blocked/allowed/ignored */
    private String userAction;

    /** 删除标志：0-正常 1-已删除 */
    @TableLogic
    private Integer delFlag;
}
