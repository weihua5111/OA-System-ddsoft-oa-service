package org.flowengine.filemanager.domain.model.filemanager.aggregate;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 用户文件记录领域模型
 * 
 * 开发时间：2026-09-04
 * 职责：表示用户的文件操作记录（最近访问、常用文件、收藏）
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FileUserRecord {
    
    private Long id;
    private String userId;
    private Long fileId;
    private String fileName;
    private String fileType;
    private Integer type;
    /**
     * 20261026-chenweihua：本人对该文件的累计操作次数（访问/编辑/分享/下载）。
     * 最近使用的收录与排序都以它为准，见 {@link #RECENT_MIN_ACCESS}。
     */
    private Integer accessCount;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    
    public static final int TYPE_RECENT = 1;
    public static final int TYPE_COMMON = 2;
    public static final int TYPE_FAVORITE = 3;

    /**
     * 20261026-chenweihua：进入【最近使用】的最低操作次数。
     *
     * <p>产品口径是「每记三次就放进最近使用，并按次数（3 的倍数）排序」，
     * 所以阈值固定为 3；不是「访问一次就上榜」，否则最近使用会退化成操作流水。</p>
     */
    public static final int RECENT_MIN_ACCESS = 3;

    
    /**
     * 判断是否为最近访问记录
     */
    public boolean isRecent() {
        return TYPE_RECENT == type;
    }
    
    /**
     * 判断是否为常用文件记录
     */
    public boolean isCommon() {
        return TYPE_COMMON == type;
    }
    
    /**
     * 判断是否为收藏记录
     */
    public boolean isFavorite() {
        return TYPE_FAVORITE == type;
    }
}