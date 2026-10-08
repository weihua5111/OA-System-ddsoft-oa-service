package org.flowengine.reservation.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * BI 大屏面板配置。
 * 20261007-chenweihua：P5，对应功能方案 §8.3.33 与表 fe_rsv_bi_panel。
 * layout 为 jsonb，String 承接（模块 Grid：位置、尺寸、指标引用）。
 */
@Data
@Accessors(chain = true)
@TableName("fe_rsv_bi_panel")
public class FeRsvBiPanel implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String name;

    /** 面板编码（前端 /reservation/bi-screen?panel= 用） */
    private String code;

    /** 面板布局 JSON */
    private String layout;

    /** 数据刷新频率（秒），默认 15 */
    private Integer refreshSeconds;

    /** ALL / DEPT / SERVICE */
    private String scope;

    /** dark / light */
    private String theme;
    private String status;
    private String remark;

    private String delFlag;
    private Long createBy;
    private LocalDateTime createTime;
    private Long updateBy;
    private LocalDateTime updateTime;
}
