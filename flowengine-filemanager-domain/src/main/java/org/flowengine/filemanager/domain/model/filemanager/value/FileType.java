package org.flowengine.filemanager.domain.model.filemanager.value;

/**
 * 20260402-文件类型值对象
 *
 * 定义系统中支持的文件类型分类
 * 值对象是不可变的，只能通过工厂方法创建
 *
 * @author 陈伟华
 */
public enum FileType {

    // ==================== 文档类型 ====================

    /** Word文档 */
    WORD("word", "Word文档", new String[]{"doc", "docx"}),

    /** Excel表格 */
    EXCEL("excel", "Excel表格", new String[]{"xls", "xlsx", "csv"}),

    /** PowerPoint演示 */
    PPT("ppt", "PowerPoint演示", new String[]{"ppt", "pptx", "pptm"}),

    /** PDF文档 */
    PDF("pdf", "PDF文档", new String[]{"pdf"}),

    /** 文本文件 */
    TEXT("text", "文本文件", new String[]{"txt", "md", "rtf"}),

    // ==================== 图片类型 ====================

    /** 图片 */
    IMAGE("image", "图片", new String[]{"jpg", "jpeg", "png", "gif", "bmp", "webp", "svg", "ico"}),

    // ==================== 音视频类型 ====================

    /** 音频 */
    AUDIO("audio", "音频", new String[]{"mp3", "wav", "ogg", "flac", "aac", "m4a"}),

    /** 视频 */
    VIDEO("video", "视频", new String[]{"mp4", "avi", "mov", "wmv", "flv", "mkv", "webm"}),

    // ==================== 压缩文件类型 ====================

    /** 压缩文件 */
    ARCHIVE("archive", "压缩文件", new String[]{"zip", "rar", "7z", "tar", "gz"}),

    // ==================== 代码类型 ====================

    /** 代码 */
    CODE("code", "代码", new String[]{"java", "js", "ts", "py", "cpp", "c", "h", "css", "html", "xml", "json", "sql"}),

    // ==================== 其他类型 ====================

    /** 可执行文件 */
    EXECUTABLE("exe", "可执行文件", new String[]{"exe", "msi", "dmg", "app"}),

    /** 字体文件 */
    FONT("font", "字体文件", new String[]{"ttf", "otf", "woff", "woff2", "eot"}),

    /** 其他文件 */
    OTHER("other", "其他文件", new String[]{});

    /** 类型编码 */
    private final String code;

    /** 类型名称 */
    private final String name;

    /** 关联的扩展名 */
    private final String[] extensions;

    FileType(String code, String name, String[] extensions) {
        this.code = code;
        this.name = name;
        this.extensions = extensions;
    }

    // Lombok @Getter 手动生成
    public String getCode() { return code; }
    public String getName() { return name; }
    public String[] getExtensions() { return extensions; }

    /**
     * 20260402-根据文件扩展名获取文件类型
     *
     * @param extension 文件扩展名（不含点）
     * @return 对应的文件类型
     */
    public static FileType fromExtension(String extension) {
        if (extension == null || extension.isEmpty()) {
            return OTHER;
        }

        String ext = extension.toLowerCase();

        for (FileType type : values()) {
            for (String e : type.extensions) {
                if (e.equalsIgnoreCase(ext)) {
                    return type;
                }
            }
        }

        return OTHER;
    }

    /**
     * 20260402-根据文件名称获取文件类型
     *
     * @param fileName 文件名称
     * @return 对应的文件类型
     */
    public static FileType fromFileName(String fileName) {
        if (fileName == null || fileName.isEmpty()) {
            return OTHER;
        }

        int dotIndex = fileName.lastIndexOf('.');
        if (dotIndex == -1 || dotIndex == fileName.length() - 1) {
            return OTHER;
        }

        String extension = fileName.substring(dotIndex + 1);
        return fromExtension(extension);
    }

    /**
     * 20260402-检查是否为文档类型
     *
     * @param extension 文件扩展名
     * @return true 表示是文档类型
     */
    public static boolean isDocument(String extension) {
        FileType type = fromExtension(extension);
        return type == WORD || type == EXCEL || type == PPT || type == PDF || type == TEXT;
    }

    /**
     * 20260402-检查是否为图片类型
     *
     * @param extension 文件扩展名
     * @return true 表示是图片类型
     */
    public static boolean isImage(String extension) {
        return fromExtension(extension) == IMAGE;
    }

    /**
     * 20260402-检查是否为音频类型
     *
     * @param extension 文件扩展名
     * @return true 表示是音频类型
     */
    public static boolean isAudio(String extension) {
        return fromExtension(extension) == AUDIO;
    }

    /**
     * 20260402-检查是否为视频类型
     *
     * @param extension 文件扩展名
     * @return true 表示是视频类型
     */
    public static boolean isVideo(String extension) {
        return fromExtension(extension) == VIDEO;
    }

    /**
     * 20260402-检查是否为压缩文件类型
     *
     * @param extension 文件扩展名
     * @return true 表示是压缩文件类型
     */
    public static boolean isArchive(String extension) {
        return fromExtension(extension) == ARCHIVE;
    }

    /**
     * 20260402-检查是否为代码类型
     *
     * @param extension 文件扩展名
     * @return true 表示是代码类型
     */
    public static boolean isCode(String extension) {
        return fromExtension(extension) == CODE;
    }

    /**
     * 20260402-检查是否支持预览
     *
     * @param extension 文件扩展名
     * @return true 表示支持预览
     */
    public static boolean isPreviewable(String extension) {
        FileType type = fromExtension(extension);
        return type == IMAGE || type == PDF || type == TEXT || type == WORD || type == EXCEL || type == PPT;
    }

    /**
     * 20260402-检查是否为可编辑文件
     *
     * @param extension 文件扩展名
     * @return true 表示可编辑
     */
    public static boolean isEditable(String extension) {
        FileType type = fromExtension(extension);
        return type == WORD || type == EXCEL || type == PPT || type == TEXT || type == CODE;
    }

    /**
     * 20260402-获取MIME类型
     *
     * @param extension 文件扩展名
     * @return MIME类型字符串
     */
    public static String getMimeType(String extension) {
        if (extension == null) {
            return "application/octet-stream";
        }

        String ext = extension.toLowerCase();

        switch (ext) {
            case "jpg":
            case "jpeg":
                return "image/jpeg";
            case "png":
                return "image/png";
            case "gif":
                return "image/gif";
            case "bmp":
                return "image/bmp";
            case "webp":
                return "image/webp";
            case "svg":
                return "image/svg+xml";
            case "pdf":
                return "application/pdf";
            case "doc":
                return "application/msword";
            case "docx":
                return "application/vnd.openxmlformats-officedocument.wordprocessingml.document";
            case "xls":
                return "application/vnd.ms-excel";
            case "xlsx":
                return "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
            case "ppt":
                return "application/vnd.ms-powerpoint";
            case "pptx":
                return "application/vnd.openxmlformats-officedocument.presentationml.presentation";
            case "txt":
                return "text/plain";
            case "md":
                return "text/markdown";
            case "json":
                return "application/json";
            case "xml":
                return "application/xml";
            case "html":
            case "htm":
                return "text/html";
            case "css":
                return "text/css";
            case "js":
                return "application/javascript";
            case "ts":
                return "application/typescript";
            case "zip":
                return "application/zip";
            case "rar":
                return "application/x-rar-compressed";
            case "7z":
                return "application/x-7z-compressed";
            case "tar":
                return "application/x-tar";
            case "gz":
                return "application/gzip";
            case "mp3":
                return "audio/mpeg";
            case "mp4":
                return "video/mp4";
            case "avi":
                return "video/x-msvideo";
            case "mov":
                return "video/quicktime";
            default:
                return "application/octet-stream";
        }
    }

    /**
     * 20260402-获取常用图片扩展名
     *
     * @return 图片扩展名数组
     */
    public static String[] getImageExtensions() {
        return IMAGE.extensions;
    }

    /**
     * 20260402-获取常用文档扩展名
     *
     * @return 文档扩展名数组
     */
    public static String[] getDocumentExtensions() {
        return new String[]{"doc", "docx", "xls", "xlsx", "ppt", "pptx", "pdf", "txt", "md"};
    }
}
