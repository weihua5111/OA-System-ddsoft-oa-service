package org.flowengine.application.im.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 表情数据响应 DTO
 *
 * @author 陈伟华
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EmojiDTO {
    
    /**
     * 表情分类列表
     */
    private List<EmojiCategoryDTO> categories;
    
    /**
     * Emoji 表情数据（按分类）
     */
    private List<CatEmojiDTO> emojis;
    
    /**
     * GIF 表情分类列表
     */
    private List<EmojiCategoryDTO> gifCategories;
    
    /**
     * GIF 表情数据（按分类）
     */
    private List<CatEmojiDTO> gifEmojis;
    
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class EmojiCategoryDTO {
        /**
         * 分类 ID
         */
        private String id;
        
        /**
         * 分类名称
         */
        private String name;
        
        /**
         * 分类图标（emoji）
         */
        private String icon;
    }
    
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CatEmojiDTO {
        /**
         * 表情唯一标识
         */
        private String id;
        
        /**
         * 表情名称
         */
        private String name;
        
        /**
         * 表情值（emoji 字符 或 GIF key）
         */
        private String value;
        
        /**
         * GIF 资源路径（仅 GIF 表情）
         */
        private String url;
    }
}
