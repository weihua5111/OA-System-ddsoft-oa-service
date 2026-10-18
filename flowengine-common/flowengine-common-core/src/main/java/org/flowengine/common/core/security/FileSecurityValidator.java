package org.flowengine.common.core.security;

import lombok.experimental.Accessors;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.util.*;

/**
 * 文件上传安全验证工具类
 *
 * 安全策略：
 * 1. 禁止所有可执行文件上传（Windows/Linux/Mac/脚本/源码）
 * 2. 验证文件魔数（文件头）防止扩展名伪装
 * 3. 限制上传文件大小
 * 4. 检测危险文件内容模式
 *
 * @author 陈伟华 Security Team
 * @since JDK 25
 */
@lombok.extern.slf4j.Slf4j
public final class FileSecurityValidator {

    // Slf4j 日志句柄由 @Slf4j 注解自动生成

    private FileSecurityValidator() {
        // 工具类禁止实例化
    }

    /**
     * 创建不可变的Set，自动去除重复元素
     */
    @SafeVarargs
    private static Set<String> dedupSet(String... elements) {
        return Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList(elements)));
    }

    /**
     * 创建不可变的Map，自动去除重复的key（保留第一个）
     */
    @SafeVarargs
    private static Map<String, String[]> dedupMap(Map.Entry<String, String[]>... entries) {
        Map<String, String[]> map = new LinkedHashMap<>();
        for (Map.Entry<String, String[]> entry : entries) {
            map.putIfAbsent(entry.getKey(), entry.getValue());
        }
        return Collections.unmodifiableMap(map);
    }

    // ==================== 禁止的可执行文件扩展名（完整覆盖） ====================

    /**
     * Windows 可执行文件
     */
    private static final Set<String> WINDOWS_EXECUTABLES = dedupSet(
        // 可执行程序
        "exe", "dll", "sys", "com", "scr", "pif", "msi", "msp", "mst",
        "cpl", "exe1", "ex_", "paf", "gadget",
        // 脚本和配置
        "bat", "cmd", "btm", "nt", "reg", "inf", "isp", "admx", "adml",
        // VBS/JS 脚本
        "vbs", "vbe", "js", "jse", "ws", "wsf", "wsh", "wsc",
        // HTML 应用
        "hta", "htm", "html", "asp", "aspx", "cer", "csp",
        // ASP/JSP
        "asa", "asax", "ascx", "ashx", "asmx", "soap",
        // 其他
        "ops", "adm", "bkm", "ocl"
    );

    /**
     * Linux/Unix 可执行文件
     */
    private static final Set<String> LINUX_EXECUTABLES = dedupSet(
        // Shell 脚本
        "sh", "bash", "dash", "zsh", "csh", "tcsh", "ksh", "fish", "ash",
        "ksh93", "mksh", "posh", "pwsh",
        // 可执行格式
        "elf", "bin", "out", "run", "install", "pkgadd",
        // 包格式
        "deb", "rpm", "pkg", "snap", "flatpakref", "flatpak",
        "apk", "AppImage", "bundle",
        // 其他
        "so", "a", "o", "ko", "mod"
    );

    /**
     * macOS 可执行文件
     */
    private static final Set<String> MACOS_EXECUTABLES = dedupSet(
        // 应用
        "app", "appex", "bundle", "framework", "kext", "plugin", "prefPane",
        "qlgenerator", "saver", "sink", "widget", "xpc",
        // 安装包
        "dmg", "pkg", "mpkg", "xip", "springsource",
        // 脚本
        "command", "workflow", "scpt", "scptd", "applescript",
        // 其他
        "p12", "pfx", "keychain"
    );

    /**
     * 脚本语言扩展名（完整列表）
     */
    private static final Set<String> SCRIPT_FILES = dedupSet(
        // PowerShell
        "ps1", "psm1", "psd1", "ps1xml", "psc1", "psrc",
        // Python（不含编译产物pyc/pyo）
        "py", "pyw", "pyi", "pyx", "pxd", "pxi",
        // Ruby
        "rake", "gemspec", "rbx", "rhtml", "rakefile", "rb",
        // Perl
        "pl", "pm", "pod", "ph", "t", "cgi", "perl",
        // PHP
        "php", "phtml", "php3", "php4", "php5", "php7", "php8", "phar", "phps", "pht",
        // Shell配置
        "bashrc", "zshrc", "profile", "bash_login", "zprofile", "zlogin", "zlogout",
        "cshrc", "tcshrc", "kshrc", "fishrc",
        // TypeScript
        "ts", "tsx", "mts", "cts",
        // AutoIt/AutoHotkey
        "au3", "ahk", "ahk2", "ahk3",
        // Lua
        "lua",
        // Tcl/Tk
        "tcl", "tk", "wish", "tclsh", "wish8.6",
        // R
        "r", "R", "Rhistory", "RData", "Rds", "Rprofile",
        // Dart
        "dart",
        // Groovy
        "groovy", "gvy", "gy", "gradle",
        // OCaml
        "ml", "mli", "cmx", "cmxa",
        // Elixir/Erlang
        "ex", "exs", "eex", "leex",
        "erl", "hrl", "beam", "escript",
        // LISP/Scheme
        "lisp", "lsp", "scm", "ss", "rkt", "rktd",
        // Basic
        "bas", "frm", "cls",
        // Modula
        "mod", "def", "defs",
        // LabVIEW
        "vi", "vit", "vim",
        // Scilab
        "sci", "sce",
        // Stata
        "do", "ado",
        // CGI（已在Perl中定义）
        // React/Vue/Svelte（tsx已在TypeScript中定义）
        "jsx", "vue", "svelte",
        // Blade模板
        "blade.php", "blade",
        // CoffeeScript
        "coffee", "litcoffee",
        // Babel
        "babelrc", "babelignore",
        // Webpack
        "webpack.config",
        // Grunt/Gulp
        "gruntfile.js", "gulpfile.js",
        // Make
        "makefile", "gnumakefile",
        // CMake
        "cmake", "CMakeLists.txt",
        // Gradle
        "gradle.kts",
        // Maven
        "pom.xml", "settings.xml",
        // Ant
        "build.xml",
        // Vagrant
        "Vagrantfile",
        // Docker
        "dockerfile", "dockerignore",
        // Terraform
        "tf", "tfvars", "tfstate",
        // Ansible
        "ansible.cfg", "playbook.yml",
        // Puppet
        "pp", "erb",
        // SaltStack
        "sls",
        // Cron
        "cron", "crontab",
        // Systemd
        "service", "timer", "socket", "target", "mount", "automount",
        // Init
        "init", "inittab",
        // X11
        "xinitrc", "xprofile",
        // Launchd
        "plist",
        // 其他脚本
        "awk", "gawk", "mawk", "nawk",
        "sed", "gprof",
        "xsh", "cxp",
        // GraphQL
        "graphql", "gql",
        // YAML
        "yaml", "yml",
        // TOML
        "toml",
        // INI/CFG（conf/config已在其他Set中定义）
        "ini", "cfg", "properties"
    );

    /**
     * Java 相关文件
     */
    private static final Set<String> JAVA_FILES = dedupSet(
        "jar", "jsp", "jspx", "jspf", "jhtml", "asp", "asa",
        "class", "java", "jav", "jnlp", "ser", "ear", "war", "sar",
        "jpage", "jconfig", "jmod"
    );

    /**
     * .NET 相关文件
     */
    private static final Set<String> DOTNET_FILES = dedupSet(
        "dll", "exe", "msil", "netmodule", "pdb",
        "cs", "fs", "fsharp",
        "aspx", "ashx", "asmx", "soap", "svc",
        "config", "csproj", "vbproj", "fsproj", "sln", "suo", "user",
        "master", "skin", "sitemap", "resx", "settings",
        "xaml", "xoml",
        "addin", "mdf"
    );

    /**
     * 编译型编程语言源码（完整列表）
     */
    private static final Set<String> COMPILED_SOURCE = dedupSet(
        // C/C++
        "c", "cpp", "cxx", "cc", "h", "hpp", "hxx", "hh", "i", "ii",
        // 编译产物
        "o", "obj", "so", "a", "lib", "dylib", "dll", "exe",
        "pdb", "ilk", "exp", "def",
        // Objective-C
        "mm", "M", "HM",
        // Swift
        "swift",
        // Kotlin
        "kt", "kts", "ktx",
        // Java/Scala
        "scala", "sc",
        // Rust
        "rs", "rlib",
        // Go
        "go",
        // Zig
        "zig",
        // Nim
        "nim", "nims",
        // D
        "d", "di",
        // Pascal
        "pas", "pp", "dpr", "dpk",
        // Fortran
        "f", "f77", "f90", "f95", "f03", "f08", "for", "fpp", "f15",
        // Verilog/VHDL
        "vhd", "vhdl",
        // 其他函数式语言
        "purs", "idr", "idris",
        "agda", "lagda",
        "lean",
        "hs", "hsc", "lhs",
        "mo", "ml",
        "sml", "sig", "fun",
        "clj", "cljs", "cljc",
        "chpl",
        "cr",
        "odin",
        // GLSL/HLSL
        "glsl", "vert", "frag", "geom", "tesc", "tese", "comp",
        "hlsl", "fx", "hlsli",
        // Metal
        "metal",
        // CUDA
        "cu", "cuh", "ptx",
        // OpenCL
        "cl",
        // WebAssembly
        "wat", "wast", "wasm",
        // Assembly
        "asm", "s", "S", "a51", "mac",
        // Bytecode
        "pyc", "pyo", "pyd", "luac"
    );

    /**
     * 数据库文件
     */
    private static final Set<String> DATABASE_FILES = dedupSet(
        "sql", "ddl", "dml", "dcl", "tcl",
        "db", "sqlite", "sqlite3", "db3", "dbf",
        "mdb", "accdb", "adt", "adp",
        "cdb", "fdb", "gdb", "idb", "myd", "myi",
        "ndf", "sdf", "sdb", "dacpac", "bacpac"
    );

    /**
     * 配置和凭证文件
     */
    private static final Set<String> CONFIG_CREDENTIAL_FILES = dedupSet(
        // 密钥和证书
        "crt", "cer", "key", "gpg", "pgp", "asc", "p12", "pfx", "jks", "keystore", "truststore",
        "pkcs12", "pkcs8", "x509",
        // SSH
        "ssh", "authorized_keys", "known_hosts",
        // 云凭证
        "credentials", "credentials.json", "service-account.json",
        // Docker
        "dockerconfigjson", "registry-auth.json",
        // Git
        ".gitignore", ".gitattributes",
        // 环境变量
        ".env.local", ".env.production",
        // 配置文件
        "htaccess", "htpasswd", "htgroups",
        "web.config", "application.config"
    );

    /**
     * 虚拟化和容器文件
     */
    private static final Set<String> VIRTUALIZATION_FILES = dedupSet(
        "vmdk", "vhdx", "vdi", "qcow", "qcow2", "qed", "img",
        "iso", "cdr",
        "vagrant", "vagrantfile",
        "docker-compose.yml", "docker-compose.yaml",
        "containerfile",
        "ova", "ovf", "vmtemplate",
        "kube", "kubeconfig", "k8s", "helm",
        "inventory",
        "chef", "cookbook"
    );

    /**
     * 所有禁止上传的扩展名（合并）
     */
    private static final Set<String> FORBIDDEN_EXTENSIONS;

    static {
        Set<String> all = new HashSet<>();
        all.addAll(WINDOWS_EXECUTABLES);
        all.addAll(LINUX_EXECUTABLES);
        all.addAll(MACOS_EXECUTABLES);
        all.addAll(SCRIPT_FILES);
        all.addAll(JAVA_FILES);
        all.addAll(DOTNET_FILES);
        all.addAll(COMPILED_SOURCE);
        all.addAll(DATABASE_FILES);
        all.addAll(CONFIG_CREDENTIAL_FILES);
        all.addAll(VIRTUALIZATION_FILES);
        FORBIDDEN_EXTENSIONS = Collections.unmodifiableSet(all);
    }

    // ==================== 允许的文件扩展名 ====================

    /**
     * 允许上传的文件扩展名白名单
     */
    private static final Set<String> ALLOWED_EXTENSIONS = dedupSet(
        // 图片
        "jpg", "jpeg", "png", "gif", "bmp", "webp", "svg", "ico", "tiff", "tif",
        "psd", "ai", "eps", "raw", "heic", "heif", "avif", "apng", "jfif", "pnm",
        "pgm", "ppm", "pbm", "pam", "pcx", "tga", "exr", "hdr", "dng", "cr2", "nef", "arw",

        // 视频
        "mp4", "avi", "mov", "wmv", "flv", "mkv", "webm", "m4v", "mpg", "mpeg",
        "3gp", "ogv", "ts", "mts", "m2ts", "vob", "mod", "tod", "dvr-ms",
        "rm", "rmvb", "mxf", "divx", "xvid",

        // 音频
        "mp3", "wav", "flac", "aac", "ogg", "wma", "m4a", "opus", "ape", "alac",
        "ac3", "dts", "amr", "aiff", "mid", "midi", "rmi", "spx", "oga", "eac3",

        // 文档
        "pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx",
        "odt", "ods", "rtf", "txt",
        "md", "tex", "pages", "numbers", "key",
        "abw", "awt", "docbook", "epub", "fb2", "ibooks", "lit", "lrf",
        "pdb", "prc", "rb", "snb", "tcr", "xeb", "cbc",

        // 网页
        "html", "htm", "xhtml", "xml", "css", "scss", "sass", "less",
        "webloc", "url",

        // 压缩
        "zip", "rar", "7z", "tar", "gz", "bz2", "xz", "tgz", "tbz2",
        "cab", "arj", "lzh", "lzma", "z", "tz", "cpio", "rpm", "deb",
        "sz", "lz4", "zst", "lzop",

        // 数据
        "json", "yaml", "yml", "toml", "ini", "cfg", "conf", "properties",
        "xaml", "resx", "resw",
        "db", "sqlite", "sqlite3",
        "parquet", "orc", "avro", "feather", "ipc",

        // 字体
        "ttf", "otf", "woff", "woff2", "eot", "bdf", "fon", "fnt", "pfb", "pfm", "suit",

        // CAD/3D
        "dwg", "dxf", "obj", "fbx", "stl", "3ds", "blend", "dae", "collada",
        "gltf", "glb", "usdz", "usd", "3dm", "iges", "igs", "step", "stp",
        "ply", "vrml", "x3d",

        // 其他办公
        "djvu", "chm", "mobi", "azw", "azw3", "azw4", "kf8",
        "oxps", "xps",

        // 科学计算
        "hdf", "hdf4", "hdf5", "netcdf", "nc",
        "fits", "fts",

        // GIS/地图
        "shp", "shx", "dbf", "prj", "geojson", "topojson", "kml", "kmz",
        "gpkg", "mbtiles",

        // 其他
        "ical", "icalendar", "vcf", "vcard",
        "ifb", "cat",
        "vcs",

        // 邮件
        "eml", "msg", "mbox", "pst", "ost",

        // 备份
        "bak", "backup", "old", "orig", "swp", "swo", "~",

        // 固件（谨慎）
        "hex", "bin",
        "rom", "eeprom", "fw"
    );

    // ==================== 文件魔数（文件头）定义 ====================

    /**
     * 常见文件类型的魔数（十六进制）
     */
    private static final Map<String, String[]> FILE_SIGNATURES = dedupMap(
        Map.entry("jpg", new String[]{"FF D8 FF E0", "FF D8 FF E1", "FF D8 FF E2", "FF D8 FF E3", "FF D8 FF E8", "FF D8 FF DB", "FF D8 FF EE"}),
        Map.entry("jpeg", new String[]{"FF D8 FF E0", "FF D8 FF E1", "FF D8 FF E2", "FF D8 FF E3", "FF D8 FF E8"}),
        Map.entry("png", new String[]{"89 50 4E 47 0D 0A 1A 0A"}),
        Map.entry("gif", new String[]{"47 49 46 38 37 61", "47 49 46 38 39 61"}),
        Map.entry("pdf", new String[]{"25 50 44 46"}),
        Map.entry("zip", new String[]{"50 4B 03 04", "50 4B 05 06", "50 4B 07 08"}),
        Map.entry("doc", new String[]{"D0 CF 11 E0 A1 B1 1A E1"}),
        Map.entry("docx", new String[]{"50 4B 03 04"}),
        Map.entry("xls", new String[]{"D0 CF 11 E0 A1 B1 1A E1"}),
        Map.entry("xlsx", new String[]{"50 4B 03 04"}),
        Map.entry("ppt", new String[]{"D0 CF 11 E0 A1 B1 1A E1"}),
        Map.entry("pptx", new String[]{"50 4B 03 04"}),
        Map.entry("mp3", new String[]{"49 44 33", "FF FB", "FF F3", "FF F2", "66 4C 41 43"}),
        Map.entry("mp4", new String[]{"00 00 00 18 66 74 79 70", "00 00 00 20 66 74 79 70", "00 00 00 1C 66 74 79 70", "66 74 79 70 69 73 6F 6D"}),
        Map.entry("avi", new String[]{"52 49 46 46", "41 56 49 20"}),
        Map.entry("wav", new String[]{"52 49 46 46", "57 41 56 45"}),
        Map.entry("flv", new String[]{"46 4C 56 01"}),
        Map.entry("7z", new String[]{"37 7A BC AF 27 1C"}),
        Map.entry("rar", new String[]{"52 61 72 21 1A 07 01 00", "52 61 72 21 1A 07 00"}),
        Map.entry("tar", new String[]{"75 73 74 61 72", "75 73 74 61 72 00", "75 73 74 61 72 20"}),
        Map.entry("gz", new String[]{"1F 8B"}),
        Map.entry("bz2", new String[]{"42 5A 68"}),
        Map.entry("xz", new String[]{"FD 37 7A 58 5A 00"}),
        Map.entry("ttf", new String[]{"00 01 00 00", "4F 54 54 4F"}),
        Map.entry("otf", new String[]{"4F 54 54 4F 00"}),
        Map.entry("woff", new String[]{"77 4F 46 46"}),
        Map.entry("woff2", new String[]{"77 4F 46 46 00 01 00 00"}),
        Map.entry("exe", new String[]{"4D 5A", "5A 4D"}),
        Map.entry("dll", new String[]{"4D 5A", "5A 4D"}),
        Map.entry("elf", new String[]{"7F 45 4C 46"}),
        Map.entry("class", new String[]{"CA FE BA BE"}),
        Map.entry("jar", new String[]{"50 4B 03 04"}),
        Map.entry("wasm", new String[]{"00 61 73 6D"}),
        Map.entry("bmp", new String[]{"42 4D"}),
        Map.entry("webp", new String[]{"52 49 46 46", "57 45 42 50"}),
        Map.entry("ico", new String[]{"00 00 01 00", "00 00 02 00"}),
        Map.entry("tiff", new String[]{"49 49 2A 00", "4D 4D 00 2A"}),
        Map.entry("tif", new String[]{"49 49 2A 00", "4D 4D 00 2A"}),
        Map.entry("psd", new String[]{"38 42 50 53"}),
        Map.entry("svg", new String[]{"3C 73 76 67"}),
        Map.entry("xml", new String[]{"3C 3F 78 6D 6C"}),
        Map.entry("html", new String[]{"3C 21 44 4F 43 54 59 50 45", "3C 68 74 6D 6C", "3C 21 45 4E 54"}),
        Map.entry("json", new String[]{"7B 22 6E", "5B 22 6E", "7B 0A", "5B 0A", "7B 20"}),
        Map.entry("sql", new String[]{"43 52 45 41 54 45", "49 4E 53 45 52 54", "44 52 4F 50", "53 45 4C 45 43 54", "55 50 44 41 54 45", "41 4C 54 45 52", "56 41 43 55 55 4D"}),
        Map.entry("iso", new String[]{"43 44 30 30 31", "43 44 30 30 32"}),
        Map.entry("dmg", new String[]{"78 01 73 0D 62 62 60"}),
        Map.entry("apk", new String[]{"50 4B 03 04"}),
        Map.entry("ipa", new String[]{"50 4B 03 04"}),
        Map.entry("xpi", new String[]{"50 4B 03 04"}),
        Map.entry("mpg", new String[]{"00 00 01 BA", "00 00 01 B3"}),
        Map.entry("mpeg", new String[]{"00 00 01 BA", "00 00 01 B3"}),
        Map.entry("mov", new String[]{"00 00 00 14 66 74 79 70", "00 00 00 1C 66 74 79 70", "6D 6F 6F 76"}),
        Map.entry("flac", new String[]{"66 4C 61 43"}),
        Map.entry("ogg", new String[]{"4F 67 67 53"}),
        Map.entry("opus", new String[]{"4F 70 75 73 53 68 65 65 74"}),
        Map.entry("webm", new String[]{"1A 45 DF A3"}),
        Map.entry("mkv", new String[]{"1A 45 DF A3"}),
        Map.entry("rpm", new String[]{"ED AB EE DB"}),
        Map.entry("deb", new String[]{"21 3C 61 72 63 68 3E"})
    );

    // ==================== 最大文件大小限制 ====================

    /** 默认单个文件最大 100MB */
    public static final long DEFAULT_MAX_FILE_SIZE = 100 * 1024 * 1024;

    /** 默认总上传大小 200MB */
    public static final long DEFAULT_MAX_REQUEST_SIZE = 200 * 1024 * 1024;

    /**
     * 20261017-chenweihua-安全加固：落在匿名可读静态目录时会直接形成存储型 XSS 的扩展名。
     *
     * <p>{@link #isForbiddenExtension} 的黑名单只覆盖可执行/脚本类，
     * html/svg/xml 这类「能跑脚本」的不在其中。而分片上传合并、OSS 直传等
     * 不走 MultipartFile 校验的落盘入口会原样使用客户端提供的扩展名，
     * 必须与 {@link #isForbiddenExtension} 叠加判定。</p>
     */
    public static final Set<String> XSS_CAPABLE_EXTENSIONS = dedupSet(
        "html", "htm", "xhtml", "xht", "shtml", "svg", "xml");

    // ==================== 核心验证方法 ====================

    /**
     * 验证文件安全性（完整检查）
     *
     * @param file 上传的文件
     * @param maxSizeBytes 最大文件大小（字节）
     * @return 验证结果
     */
    public static ValidationResult validate(MultipartFile file, long maxSizeBytes) {
        ValidationResult result = new ValidationResult();

        // 1. 空文件检查
        if (file == null || file.isEmpty()) {
            result.fail("文件不能为空");
            return result;
        }

        String originalFilename = file.getOriginalFilename();
        result.originalName = originalFilename;

        // 2. 文件名安全检查
        if (originalFilename == null || originalFilename.isBlank()) {
            result.fail("文件名不能为空");
            return result;
        }

        // 3. 文件名长度检查
        if (originalFilename.length() > 255) {
            result.fail("文件名过长（最大255字符）");
            return result;
        }

        // 4. 危险字符检查
        if (containsDangerousChars(originalFilename)) {
            result.fail("文件名包含危险字符");
            return result;
        }

        // 5. 扩展名检查
        // 安全加固（Semgrep IMPROPER_UNICODE）：统一按 Locale.ROOT 归一化大小写。
        // 依赖默认 locale 时，tr/az 区域下 i 与 I 的转换结果不同，会导致扩展名与内容模式匹配失效、绕过拦截。
        String extension = getExtension(originalFilename).toLowerCase(Locale.ROOT);
        result.extension = extension;

        if (extension.isEmpty()) {
            result.fail("文件必须包含扩展名");
            return result;
        }

        // 6. 禁止的扩展名检查
        if (isForbiddenExtension(extension)) {
            log.warn("[文件安全] 禁止的可执行文件上传: extension={}, filename={}",
                extension, maskFilename(originalFilename));
            result.fail("禁止上传此类文件: ." + extension);
            return result;
        }

        // 7. 文件大小检查
        long fileSize = file.getSize();
        result.size = fileSize;

        if (fileSize > maxSizeBytes) {
            result.fail("文件大小超过限制（最大 " + formatSize(maxSizeBytes) + "）");
            return result;
        }

        if (fileSize == 0) {
            result.fail("文件内容为空");
            return result;
        }

        // 8. 魔数验证（防止扩展名伪装）
        String[] expectedMagic = FILE_SIGNATURES.get(extension);
        if (expectedMagic != null) {
            try {
                String actualMagic = getFileMagic(file);
                if (actualMagic != null && !matchesMagic(actualMagic, expectedMagic)) {
                    log.warn("[文件安全] 魔数不匹配: extension={}, filename={}", extension, maskFilename(originalFilename));
                    result.fail("文件类型与扩展名不匹配，可能存在安全风险");
                    return result;
                }
            } catch (IOException e) {
                log.error("[文件安全] 读取文件魔数失败: {}", originalFilename, e);
                result.fail("文件验证失败");
                return result;
            }
        }

        // 9. 脚本内容检查（针对文本文件）
        if (isScriptExtension(extension) || extension.equals("svg")) {
            try {
                if (containsScriptContent(file)) {
                    log.warn("[文件安全] 文件包含可疑脚本内容: extension={}, filename={}",
                        extension, maskFilename(originalFilename));
                    result.fail("文件包含可疑脚本内容，已被禁止上传");
                    return result;
                }
            } catch (IOException e) {
                log.error("[文件安全] 检查脚本内容失败: {}", originalFilename, e);
                result.fail("文件验证失败");
                return result;
            }
        }

        // 10. SVG XSS 检查
        if (extension.equals("svg")) {
            try {
                if (containsSvgXss(file)) {
                    log.warn("[文件安全] SVG文件包含XSS风险: filename={}", maskFilename(originalFilename));
                    result.fail("SVG文件包含恶意代码，已被禁止上传");
                    return result;
                }
            } catch (IOException e) {
                log.error("[文件安全] SVG安全检查失败: {}", originalFilename, e);
                result.fail("文件验证失败");
                return result;
            }
        }

        // 验证通过
        result.setValid(true);
        result.setMessage("验证通过");
        return result;
    }

    /**
     * 使用默认大小限制验证
     */
    public static ValidationResult validate(MultipartFile file) {
        return validate(file, DEFAULT_MAX_FILE_SIZE);
    }

    // ==================== 辅助方法 ====================

    /**
     * 检查是否为禁止的扩展名
     */
    public static boolean isForbiddenExtension(String extension) {
        return FORBIDDEN_EXTENSIONS.contains(extension.toLowerCase(Locale.ROOT));
    }

    /**
     * 检查是否为脚本扩展名
     */
    public static boolean isScriptExtension(String extension) {
        return SCRIPT_FILES.contains(extension.toLowerCase(Locale.ROOT));
    }

    /**
     * 检查是否为允许的扩展名
     */
    public static boolean isAllowedExtension(String extension) {
        return ALLOWED_EXTENSIONS.contains(extension.toLowerCase(Locale.ROOT));
    }

    /**
     * 20261018-chenweihua-安全整改（L-4）：统一的后缀提取，全仓只此一份。
     *
     * <p>原先 {@code FeFileManagerController} / {@code ChunkedUploadController} /
     * {@code AdminFileUploadController} 各有一份私有 {@code extractSuffix}，
     * 取最后一个 {@code .} 之后的全部字符且不校验字符集，于是文件名 {@code a.sh/p}
     * 会得到后缀 {@code sh/p} —— 后缀里带上了路径分隔符。
     * 它本身出不了存储根（{@code ..} 由文件名危险字符校验拦死），
     * 但会让「后缀」不再是后缀：{@code XSS_CAPABLE_EXTENSIONS.contains(suffix)}
     * 永远为 false，类型猜测也随之失真，而方法名看不出这里做过任何判定。</p>
     *
     * <p>判定口径：只接受字母、数字与连字符；出现任何其它字符（含 {@code /}、{@code \}）
     * 一律视为无后缀返回空串。无后缀的文件名不会被任何后缀名单命中，各处按无后缀处理。</p>
     *
     * @param filename 原始文件名，可为 null
     * @return 小写后缀；无有效后缀时返回空串
     */
    public static String extractSuffix(String filename) {
        if (filename == null) {
            return "";
        }
        int dot = filename.lastIndexOf('.');
        if (dot < 0 || dot == filename.length() - 1) {
            return "";
        }
        String suffix = filename.substring(dot + 1);
        for (int i = 0; i < suffix.length(); i++) {
            char c = suffix.charAt(i);
            boolean allowed = (c >= 'a' && c <= 'z')
                    || (c >= 'A' && c <= 'Z')
                    || (c >= '0' && c <= '9')
                    || c == '-';
            if (!allowed) {
                return "";
            }
        }
        return suffix.toLowerCase(Locale.ROOT);
    }

    /**
     * 获取所有禁止的扩展名
     */
    public static Set<String> getForbiddenExtensions() {
        return FORBIDDEN_EXTENSIONS;
    }

    /**
     * 获取所有允许的扩展名
     */
    public static Set<String> getAllowedExtensions() {
        return ALLOWED_EXTENSIONS;
    }

    /**
     * 获取禁止扩展名的分类统计
     */
    public static Map<String, Integer> getForbiddenStats() {
        Map<String, Integer> stats = new LinkedHashMap<>();
        stats.put("Windows可执行", WINDOWS_EXECUTABLES.size());
        stats.put("Linux可执行", LINUX_EXECUTABLES.size());
        stats.put("macOS可执行", MACOS_EXECUTABLES.size());
        stats.put("脚本语言", SCRIPT_FILES.size());
        stats.put("Java相关", JAVA_FILES.size());
        stats.put(".NET相关", DOTNET_FILES.size());
        stats.put("编译型源码", COMPILED_SOURCE.size());
        stats.put("数据库文件", DATABASE_FILES.size());
        stats.put("配置凭证", CONFIG_CREDENTIAL_FILES.size());
        stats.put("虚拟化容器", VIRTUALIZATION_FILES.size());
        stats.put("总计", FORBIDDEN_EXTENSIONS.size());
        return stats;
    }

    // ==================== 私有方法 ====================

    private static String getExtension(String filename) {
        if (filename == null || !filename.contains(".")) {
            return "";
        }
        return filename.substring(filename.lastIndexOf(".") + 1);
    }

    private static boolean containsDangerousChars(String filename) {
        // 检查空字节
        if (filename.contains("\0") || filename.contains("%00")) {
            return true;
        }
        // 检查路径穿越尝试
        if (filename.contains("..")) {
            return true;
        }
        // 检查其他危险字符
        String dangerous = "<>:|\"?*";
        for (char c : dangerous.toCharArray()) {
            if (filename.indexOf(c) >= 0) {
                return true;
            }
        }
        // 检查可疑的URL编码
        return filename.contains("%2e%2e") || filename.toLowerCase(Locale.ROOT).contains("%2f");
    }

    private static String getFileMagic(MultipartFile file) throws IOException {
        byte[] header = new byte[32];
        int bytesRead;
        try (InputStream is = file.getInputStream()) {
            bytesRead = is.read(header);
            if (bytesRead <= 0) {
                return null;
            }
        }

        StringBuilder magic = new StringBuilder();
        for (int i = 0; i < Math.min(bytesRead, header.length); i++) {
            if (i > 0) {
                magic.append(" ");
            }
            magic.append(String.format("%02X", header[i]));
        }
        return magic.toString();
    }

    private static boolean matchesMagic(String actualMagic, String[] expectedSignatures) {
        for (String expected : expectedSignatures) {
            if (actualMagic.startsWith(expected)) {
                return true;
            }
        }
        return false;
    }

    private static boolean containsScriptContent(MultipartFile file) throws IOException {
        byte[] bytes = file.getBytes();
        String content = new String(bytes, 0, Math.min(bytes.length, 8192));

        String[] dangerousPatterns = {
            "<?php", "<script", "javascript:", "onerror=", "onclick=",
            "onload=", "onmouseover=", "eval(", "document.cookie",
            "window.location", "<%", "%>", "<jsp:", "<asp:",
            "import java", "System.exit", "Runtime.getRuntime",
            "ProcessBuilder", ".exec(", "ProcessImpl",
            "powershell", "cmd.exe", "/bin/bash", "/bin/sh",
            "#!/bin", "#!/usr/bin", "#!/usr/local/bin",
            "<?=", "<?xml", "<%@", "<%", "%>",
            "require(", "include(", "eval(", "exec(",
            "system(", "passthru(", "shell_exec(",
            "base64_decode", "gzinflate", "str_rot13"
        };

        String lowerContent = content.toLowerCase(Locale.ROOT);
        for (String pattern : dangerousPatterns) {
            if (lowerContent.contains(pattern.toLowerCase(Locale.ROOT))) {
                return true;
            }
        }
        return false;
    }

    private static boolean containsSvgXss(MultipartFile file) throws IOException {
        byte[] bytes = file.getBytes();
        String content = new String(bytes, 0, Math.min(bytes.length, 65536));

        String lowerContent = content.toLowerCase(Locale.ROOT);

        // SVG XSS 风险模式
        String[] xssPatterns = {
            "onerror", "onload", "onclick", "onmouseover", "onfocus", "onblur",
            "onchange", "onsubmit", "onreset", "onselect", "onkeydown", "onkeyup", "onkeypress",
            "javascript:", "data:text/html", "vbscript:",
            "<script", "data:", "importmodule", "uses directive",
            "expression(", "behavior", "xPRESSION"
        };

        for (String pattern : xssPatterns) {
            if (lowerContent.contains(pattern.toLowerCase(Locale.ROOT))) {
                return true;
            }
        }

        return false;
    }

    private static String formatSize(long bytes) {
        if (bytes < 1024) return bytes + "B";
        if (bytes < 1024 * 1024) return String.format("%.2fKB", bytes / 1024.0);
        if (bytes < 1024 * 1024 * 1024) return String.format("%.2fMB", bytes / (1024.0 * 1024));
        return String.format("%.2fGB", bytes / (1024.0 * 1024 * 1024));
    }

    private static String maskFilename(String filename) {
        if (filename == null) return "null";
        if (filename.length() <= 8) return "***";
        return filename.substring(0, 4) + "****" + filename.substring(filename.length() - 4);
    }

    // ==================== 验证结果类 ====================

    public static class ValidationResult {
        private boolean valid = false;
        private String message;
        private String originalName;
        private String extension;
        private long size;

        public void setValid(boolean valid) {
            this.valid = valid;
        }

        public boolean isValid() {
            return valid;
        }

        public void setMessage(String message) {
            this.message = message;
        }

        public String getMessage() {
            return message;
        }

        public String getOriginalName() {
            return originalName;
        }

        public String getExtension() {
            return extension;
        }

        public long getSize() {
            return size;
        }

        public void fail(String message) {
            this.valid = false;
            this.message = message;
        }

        @Override
        public String toString() {
            return "ValidationResult{valid=" + valid + ", message='" + message +
                "', extension='" + extension + "', size=" + size + "}";
        }
    }
}
